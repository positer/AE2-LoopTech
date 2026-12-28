package com.example.ae2lightoptimizer.block;

import appeng.api.inventories.InternalInventory;
import appeng.api.networking.IGridNodeListener;
import appeng.api.orientation.BlockOrientation;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.grid.AENetworkedBlockEntity;
import appeng.helpers.patternprovider.PatternProviderLogicHost;
import appeng.menu.ISubMenu;
import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuHostLocator;
import com.example.ae2lightoptimizer.block.LoopPatternProviderProviderBlock.VisualState;
import com.example.ae2lightoptimizer.item.ModItems;
import com.example.ae2lightoptimizer.menu.DynamicPatternHost;
import com.example.ae2lightoptimizer.menu.LoopPatternProviderProviderMenu;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Shared pattern broadcast proxy (循环样板供应器供应器). */
public final class LoopPatternProviderProviderBlockEntity extends AENetworkedBlockEntity
        implements PatternProviderLogicHost, DynamicPatternHost {
    private static final long BROADCAST_HOLD_TICKS = 40L;
    private final LoopPatternProviderProviderLogic logic;
    private long broadcastUntilTick;

    public LoopPatternProviderProviderBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.LOOP_PATTERN_PROVIDER_PROVIDER.get(), pos, state);
        getMainNode().setFlags(appeng.api.networking.GridFlags.REQUIRE_CHANNEL).setIdlePowerUsage(0.0);
        this.logic = new LoopPatternProviderProviderLogic(this);
    }

    public VisualState visualState() {
        if (!getMainNode().isActive()) return VisualState.OFFLINE;
        var level = getLevel();
        if (level != null && level.getGameTime() < broadcastUntilTick) {
            return VisualState.BROADCASTING;
        }
        return VisualState.ONLINE;
    }

    void markBroadcasting() {
        var level = getLevel();
        if (level == null || level.isClientSide()) return;
        boolean wasBroadcasting = level.getGameTime() < broadcastUntilTick;
        broadcastUntilTick = level.getGameTime() + BROADCAST_HOLD_TICKS;
        if (!wasBroadcasting) syncBlockState(true);
    }

    void refreshVisualState() {
        syncBlockState(false);
    }

    // AE2 can notify us after the chunk was detached but before isRemoved() becomes true.
    // A world lookup or setBlock then reloads the pre-save chunk and can overwrite newer edits.
    boolean canSyncVisuals() {
        var level = getLevel();
        if (level == null || isRemoved()) return false;
        if (level.isClientSide()) return true;
        var chunk = level.getChunkSource().getChunkNow(worldPosition.getX() >> 4, worldPosition.getZ() >> 4);
        return chunk != null && chunk.getBlockEntities().get(worldPosition) == this;
    }

    private void syncBlockState(boolean notify) {
        if (!canSyncVisuals()) return;
        if (notify) markForUpdate();
        var level = getLevel();
        if (level == null || level.isClientSide()) return;
        var state = getBlockState();
        if (state.getBlock() instanceof LoopPatternProviderProviderBlock) {
            var desired = visualState();
            if (state.getValue(LoopPatternProviderProviderBlock.STATE) != desired) {
                level.setBlock(worldPosition, state.setValue(LoopPatternProviderProviderBlock.STATE, desired),
                        Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
    }

    @Override public LoopPatternProviderProviderLogic getLogic() { return logic; }
    @Override public InternalInventory getDynamicPatternInv() { return logic.getPatternInv(); }
    @Override public boolean acceptsDynamicPattern(ItemStack stack) { return logic.acceptsPattern(stack); }
    @Override public boolean isDynamicClientSide() { return logic.isClientSide(); }
    @Override public EnumSet<Direction> getTargets() { return EnumSet.noneOf(Direction.class); }
    @Override public Set<Direction> getGridConnectableSides(BlockOrientation orientation) {
        return EnumSet.allOf(Direction.class);
    }
    @Override public AEItemKey getTerminalIcon() {
        return AEItemKey.of(ModItems.LOOP_PATTERN_PROVIDER_PROVIDER.get());
    }
    @Override public ItemStack getMainMenuIcon() {
        return ModItems.LOOP_PATTERN_PROVIDER_PROVIDER.get().getDefaultInstance();
    }
    @Override public void openMenu(Player player, MenuHostLocator locator) {
        MenuOpener.open(LoopPatternProviderProviderMenu.TYPE.get(), player, locator);
    }
    @Override public void returnToMainMenu(Player player, ISubMenu subMenu) {
        MenuOpener.returnTo(LoopPatternProviderProviderMenu.TYPE.get(), player, subMenu.getLocator());
    }

    @Override public void onReady() {
        super.onReady();
        logic.updatePatterns();
        syncBlockState(false);
    }

    @Override public void onMainNodeStateChanged(IGridNodeListener.State reason) {
        if (logic != null) {
            logic.onMainNodeStateChanged();
            if (logic.hidesMembers()) logic.refreshVisibility();
        }
        syncBlockState(true);
    }

    @Override public void addAdditionalDrops(Level level, BlockPos pos, List<ItemStack> drops) {
        super.addAdditionalDrops(level, pos, drops);
        logic.addDrops(drops);
    }

    @Override public void clearContent() {
        super.clearContent();
        logic.clearContent();
    }

    @Override public void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        logic.writeToNBT(tag, registries);
    }

    @Override public void loadTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadTag(tag, registries);
        logic.readFromNBT(tag, registries);
    }
}
