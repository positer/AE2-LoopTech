package com.example.ae2lightoptimizer.block;

import appeng.api.implementations.blockentities.PatternContainerGroup;
import appeng.api.inventories.InternalInventory;
import appeng.api.networking.IGrid;
import appeng.helpers.patternprovider.PatternContainer;
import com.example.ae2lightoptimizer.menu.DynamicPatternHost;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** One stable AE2 tracker per physical broadcaster and channel, with no second copy of its slots. */
public final class BroadcastTerminalChannel implements PatternContainer, DynamicPatternHost {
    private final LoopPatternProviderProviderBlockEntity owner;
    private final LoopPatternProviderProviderLogic.ChannelEntry channel;

    BroadcastTerminalChannel(LoopPatternProviderProviderBlockEntity owner,
            LoopPatternProviderProviderLogic.ChannelEntry channel) {
        this.owner = owner;
        this.channel = channel;
    }

    public static java.util.Set<?> visible(IGrid grid, java.util.Set<?> machines) {
        if (machines.isEmpty()) return machines;
        var hidden = LoopPatternProviderProviderLogic.hiddenKeys(grid, null);
        if (hidden.isEmpty()) return machines;
        var result = new java.util.LinkedHashSet<Object>();
        for (var machine : machines) {
            var address = ExternalProviderBridge.address(machine);
            if ((address == null || !hidden.contains(address))
                    && !Ae2mmBroadcastBridge.isHiddenAssembly(grid, machine, hidden)) result.add(machine);
        }
        return result;
    }

    public static java.util.Set<?> expand(IGrid grid, Class<?> type) {
        var machines = grid.getActiveMachines(type);
        if (type != LoopPatternProviderProviderBlockEntity.class) return visible(grid, machines);
        var result = new java.util.LinkedHashSet<BroadcastTerminalChannel>();
        for (var machine : machines) {
            var broadcaster = (LoopPatternProviderProviderBlockEntity) machine;
            for (var channel : broadcaster.getLogic().channels()) result.add(channel.terminal());
        }
        return result;
    }

    @Override public IGrid getGrid() {
        return owner.isRemoved() || owner.getLogic().channelById(channel.id) != channel ? null : owner.getGrid();
    }

    @Override public boolean isVisibleInTerminal() { return owner.isVisibleInTerminal(); }
    @Override public long getTerminalSortOrder() {
        var pos = owner.getBlockPos();
        long hostHash = ((long) pos.getX() * 73856093L ^ (long) pos.getY() * 19349663L ^ (long) pos.getZ() * 83492791L) & 0xFFFFFFFFL;
        return (hostHash << 16) | (channel.id & 0xFFFFL);
    }
    @Override public InternalInventory getTerminalPatternInventory() { return channel.inventory; }
    @Override public InternalInventory getDynamicPatternInv() { return channel.inventory; }
    @Override public boolean acceptsDynamicPattern(ItemStack stack) { return channel.inventory.isItemValid(0, stack); }
    @Override public boolean isDynamicClientSide() { return owner.isDynamicClientSide(); }

    @Override public PatternContainerGroup getTerminalGroup() {
        var machine = owner.getLogic().uniformMachine(channel);
        if (machine != null) return machine;
        var level = owner.getLevel();
        String dimension = level == null ? "" : level.dimension().location().toString();
        var blockName = owner.getBlockState().getBlock().getName();
        var posText = owner.getBlockPos().toShortString();
        var name = channel.name.isEmpty()
                ? Component.translatable("gui.ae2lpt.broadcaster.terminal", blockName, channel.id, posText)
                : Component.translatable("gui.ae2lpt.broadcaster.terminal_named", blockName, channel.name, posText);
        return new PatternContainerGroup(owner.getTerminalIcon(), name, List.of(Component.literal(dimension)));
    }
}
