package com.example.ae2lightoptimizer.controller;

import appeng.api.config.Actionable;
import appeng.api.config.PowerUnit;
import appeng.api.networking.security.IActionSource;
import appeng.blockentity.networking.ControllerBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuLocators;
import com.example.ae2lightoptimizer.entropy.EntropyContent;
import com.example.ae2lightoptimizer.omni.OmniConnectorMenu;
import com.example.ae2lightoptimizer.omni.OmniEndpoint;
import com.example.ae2lightoptimizer.omni.OmniNetworks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;

public final class LoopControllerEntity extends ControllerBlockEntity implements OmniEndpoint {
    private static final java.util.Map<LoopControllerEntity, Boolean> ACTIVE =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());
    private boolean refillFromFe;
    private String linkId = "";

    public static void repathAll() {
        java.util.List<LoopControllerEntity> snapshot;
        synchronized (ACTIVE) {
            snapshot = new java.util.ArrayList<>(ACTIVE.keySet());
        }
        for (var controller : snapshot) {
            if (controller == null || controller.isRemoved()) continue;
            var level = controller.getLevel();
            if (level == null || level.isClientSide()) continue;
            var grid = controller.getMainNode().getGrid();
            if (grid != null) grid.getPathingService().repath();
        }
    }

    public LoopControllerEntity(BlockPos pos, BlockState state) {
        super(LoopControllerContent.ENTITY.get(), pos, state);
        setInternalMaxPower(AEBlocks.DENSE_ENERGY_CELL.block().getMaxPower());
    }

    public boolean refillFromFe() {
        return refillFromFe;
    }

    public void toggleFeRefill() {
        if (!com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.channels().allowControllerFeRefill()) return;
        if (EntropyContent.forgeEnergyKey() == null) return;
        refillFromFe = !refillFromFe;
        saveChanges();
    }

    void tickController() {
        if (!refillFromFe || !com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.channels().allowControllerFeRefill()) return;
        var grid = getMainNode().getGrid();
        var key = EntropyContent.forgeEnergyKey();
        if (grid == null || key == null) return;

        double chargePerUnit = PowerUnit.FE.convertTo(PowerUnit.AE, 1);
        if (chargePerUnit <= 0) return;
        long requested = (long) Math.floor((getAEMaxPower() - getAECurrentPower()) / chargePerUnit);
        if (requested <= 0) return;
        var source = IActionSource.ofMachine(this);
        var storage = grid.getStorageService().getInventory();
        long extracted = storage.extract(key, requested, Actionable.MODULATE, source);
        if (extracted > 0) injectAEPower(extracted * chargePerUnit, Actionable.MODULATE);
    }

    @Override public String linkId() {
        return linkId;
    }

    @Override public void selectLink(String id) {
        if (id.equals(linkId)) return;
        OmniNetworks.remove(this);
        linkId = id;
        saveChanges();
        attach();
    }

    public void openLinkMenu(Player player) {
        MenuOpener.open(OmniConnectorMenu.TYPE.get(), player, MenuLocators.forBlockEntity(this));
    }

    private void attach() {
        if (getLevel() != null && getLevel().getServer() != null && getMainNode().getNode() != null) {
            OmniNetworks.get(getLevel().getServer()).attach(this);
        }
    }

    @Override public void onReady() {
        super.onReady();
        if (getLevel() != null && !getLevel().isClientSide()) ACTIVE.put(this, Boolean.TRUE);
        attach();
    }

    @Override public void setRemoved() {
        ACTIVE.remove(this);
        OmniNetworks.remove(this);
        super.setRemoved();
    }

    @Override public void onChunkUnloaded() {
        ACTIVE.remove(this);
        OmniNetworks.remove(this);
        super.onChunkUnloaded();
    }

    @Override public void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean("RefillFromFe", refillFromFe);
        tag.putString("OmniLink", linkId);
    }

    @Override public void loadTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadTag(tag, registries);
        refillFromFe = tag.getBoolean("RefillFromFe");
        linkId = tag.getString("OmniLink");
    }
}
