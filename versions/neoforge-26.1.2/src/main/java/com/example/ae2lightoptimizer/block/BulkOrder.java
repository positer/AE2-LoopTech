package com.example.ae2lightoptimizer.block;

import appeng.api.networking.IGrid;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.storage.DriveBlockEntity;
import com.example.ae2lightoptimizer.crafting.BulkQuantity;
import com.example.ae2lightoptimizer.item.ModItems;
import com.example.ae2lightoptimizer.storage.BulkStorage;
import com.example.ae2lightoptimizer.storage.LoopStorageCellInventory;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;

/** Select an idle integrated CPU and delegate the entire order to online rippers on its grid. */
public final class BulkOrder {
    private BulkOrder() {}

    public record Result(String status, BigInteger produced, AEItemKey missingItem, BigInteger missingCount) {
        public Result(String status, BigInteger produced) { this(status, produced, null, BigInteger.ZERO); }
        public boolean success() { return produced.signum() > 0; }
    }

    static Result failed(String status) { return new Result(status, BigInteger.ZERO); }

    public static Result submit(IGrid grid, AEItemKey target, String raw) {
        var requested = BulkQuantity.parse(raw);
        if (requested == null || grid == null || target == null) return failed("invalid");
        for (var cpu : grid.getMachines(LoopIntegratedCpuBlockEntity.class)) {
            if (!ready(cpu, grid)) continue;
            var drives = new ArrayList<Slot>();
            for (var drive : grid.getMachines(DriveBlockEntity.class)) {
                if (drive.getMainNode().getGrid() != grid || !drive.getMainNode().isActive()) continue;
                for (int i = 0; i < drive.getInternalInventory().size(); i++) {
                    if (drive.getOriginalCellInventory(i) instanceof LoopStorageCellInventory cell
                            && cell.supportsBulk()) drives.add(new Slot(drive, i, cell));
                }
            }
            if (drives.isEmpty()) return failed("storage");
            var rippers = new ArrayList<CraftingRipperBlockEntity>();
            boolean busy = false;
            for (var ripper : grid.getMachines(CraftingRipperBlockEntity.class)) {
                if (!online(ripper, grid)) continue;
                if (!ripper.getLogic().isBusy()) rippers.add(ripper);
                else if (ripper.getLogic().getAvailablePatterns().stream().anyMatch(
                        p -> p.getPrimaryOutput().what().equals(target))) busy = true;
            }
            for (var ripper : rippers) {
                if (ripper.getLogic().getAvailablePatterns().stream().anyMatch(
                        p -> p.getPrimaryOutput().what().equals(target))) {
                    return ripper.getLogic().craftBulk(new BulkOrder.Context(grid, cpu, drives, rippers), target, requested);
                }
            }
            return failed(busy ? "busy" : "pattern");
        }
        return failed("cpu");
    }

    static boolean online(CraftingRipperBlockEntity ripper, IGrid grid) {
        return !ripper.isRemoved() && ripper.getMainNode().isActive() && ripper.getMainNode().getGrid() == grid;
    }

    private static boolean ready(LoopIntegratedCpuBlockEntity cpu, IGrid grid) {
        var level = cpu.getLevel();
        if (level == null || level.isClientSide() || !level.getServer().isSameThread()
                || cpu.isRemoved() || !cpu.isActive() || cpu.getMainNode().getGrid() != grid) return false;
        var cluster = cpu.getCluster();
        if (cluster == null || cluster.isBusy() || cluster.getGrid() != grid) return false;
        for (var disk : cpu.cells()) if (disk.is(ModItems.INFINITE_LOOP_STORAGE_CELL.get())) return true;
        return false;
    }

    private record Slot(DriveBlockEntity drive, int index, LoopStorageCellInventory cell) {
        boolean connected(IGrid grid) {
            return !drive.isRemoved() && drive.getMainNode().getGrid() == grid && drive.getMainNode().isActive()
                    && drive.getOriginalCellInventory(index) == cell;
        }
    }

    record Context(IGrid grid, LoopIntegratedCpuBlockEntity cpu, List<Slot> drives,
            List<CraftingRipperBlockEntity> rippers) {
        BulkStorage snapshot() { return new BulkStorage(drives.stream().map(Slot::cell).toList()); }
        boolean connected() { return ready(cpu, grid) && drives.stream().allMatch(drive -> drive.connected(grid)); }
    }
}
