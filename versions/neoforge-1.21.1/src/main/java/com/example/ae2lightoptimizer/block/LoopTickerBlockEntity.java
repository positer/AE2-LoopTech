package com.example.ae2lightoptimizer.block;

import appeng.api.upgrades.IUpgradeInventory;
import appeng.api.upgrades.IUpgradeableObject;
import appeng.api.upgrades.UpgradeInventories;
import appeng.blockentity.grid.AENetworkedBlockEntity;
import com.example.ae2lightoptimizer.integration.LoopTickerPower;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Accelerates the block it faces: every server tick it runs that block's ticker and random ticks
 * {@link #rate()} times. It draws no power of its own, but only runs while the grid is powered and
 * the network has energy left.
 */
public final class LoopTickerBlockEntity extends AENetworkedBlockEntity
        implements IUpgradeableObject, com.example.ae2lightoptimizer.api.LoopTickerHost {
    public static final int MAX_CARDS = 4;
    private static final int BASE_CAP = 4;

    private final IUpgradeInventory upgrades;
    private final LoopTickerPower induction = new LoopTickerPower();
    /** 0 means "follow the maximum"; a stored value is the player's explicit pick. */
    private double selectedBaseRate;

    public LoopTickerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.LOOP_TICKER.get(), pos, state);
        getMainNode().setFlags(appeng.api.networking.GridFlags.REQUIRE_CHANNEL).setIdlePowerUsage(0);
        upgrades = UpgradeInventories.forMachine(ModBlocks.LOOP_TICKER.get(), MAX_CARDS + 1, this::onUpgradesChanged);
    }

    private void onUpgradesChanged() {
        saveChanges();
        if (level instanceof ServerLevel) level.invalidateCapabilities(getBlockPos());
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide()) {
            com.example.ae2lightoptimizer.integration.LoopTickerService.register(this);
        }
    }

    @Override
    public void setRemoved() {
        com.example.ae2lightoptimizer.integration.LoopTickerService.unregister(this);
        super.setRemoved();
    }

    @Override
    public IUpgradeInventory getUpgrades() {
        return upgrades;
    }

    @Override
    public void addAdditionalDrops(net.minecraft.world.level.Level level, BlockPos pos,
                                   java.util.List<net.minecraft.world.item.ItemStack> drops) {
        super.addAdditionalDrops(level, pos, drops);
        for (var stack : upgrades) if (!stack.isEmpty()) drops.add(stack.copy());
    }

    @Override
    public void clearContent() { super.clearContent(); upgrades.clear(); }

    public int cardMultiplier() {
        int cap = com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.loopTicker().maxSpeedCards();
        return 1 << Math.min(Math.min(MAX_CARDS, cap), upgrades.getInstalledUpgrades(appeng.core.definitions.AEItems.SPEED_CARD));
    }

    @Override
    public void saveRate() {
        saveChanges();
    }

    public int maxRate() {
        return com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.loopTicker().baseRateCap() * cardMultiplier();
    }

    public boolean payForAdvance() {
        var cfg = com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.loopTicker();
        if (!cfg.enabled()) return false;
        double energyCost = cfg.energyPerAdvanceAe();
        int entropyCost = cfg.entropyPerAdvanceMb();
        var grid = getMainNode().getGrid();
        if (energyCost > 0) {
            if (grid == null || !getMainNode().isActive()) return false;
            double available = grid.getEnergyService().extractAEPower(
                    energyCost, appeng.api.config.Actionable.SIMULATE, appeng.api.config.PowerMultiplier.ONE);
            if (available + 1e-6 < energyCost) return false;
        }
        if (entropyCost > 0 && com.example.ae2lightoptimizer.entropy.EntropyContent.insert(
                getMainNode(), entropyCost, appeng.api.config.Actionable.SIMULATE) != entropyCost) {
            return false;
        }
        if (entropyCost > 0 && com.example.ae2lightoptimizer.entropy.EntropyContent.insert(
                getMainNode(), entropyCost, appeng.api.config.Actionable.MODULATE) != entropyCost) {
            return false;
        }
        if (energyCost > 0) {
            grid.getEnergyService().extractAEPower(
                    energyCost, appeng.api.config.Actionable.MODULATE, appeng.api.config.PowerMultiplier.ONE);
        }
        return true;
    }

    @Override
    public int rate() {
        return selectedBaseRate <= 0 ? maxRate()
                : Math.max(1, Math.min(maxRate(), (int) Math.round(selectedBaseRate * cardMultiplier())));
    }

    public void setRate(int value) {
        selectedBaseRate = Math.max(1, Math.min(value, maxRate())) / (double) cardMultiplier();
        saveChanges();
    }

    @Override
    public void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putDouble("ae2lfBaseRate", selectedBaseRate);
        upgrades.writeToNBT(tag, "upgrades", registries);
    }

    @Override
    public void loadTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadTag(tag, registries);
        upgrades.readFromNBT(tag, "upgrades", registries);
        selectedBaseRate = tag.contains("ae2lfBaseRate") ? tag.getDouble("ae2lfBaseRate")
                : tag.getInt("ae2lfRate") / (double) cardMultiplier();
    }

    public Direction facing() {
        BlockState state = getBlockState();
        return state.hasProperty(BlockStateProperties.FACING)
                ? state.getValue(BlockStateProperties.FACING) : Direction.NORTH;
    }

    /** Additive ticks preserve the world clock and other accelerators' schedules. */
    public void accelerate() {
        if (!(level instanceof ServerLevel server) || !getMainNode().isActive()) return;
        Direction face = facing();
        induction.push(server, getBlockPos(), face, getMainNode().getGrid(), LoopTickerPower.installed(upgrades));
        BlockPos target = getBlockPos().relative(face);
        com.example.ae2lightoptimizer.integration.LoopTickerTarget.accelerate(this, server, target, rate());
    }
}
