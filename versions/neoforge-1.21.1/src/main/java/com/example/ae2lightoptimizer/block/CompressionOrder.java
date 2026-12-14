package com.example.ae2lightoptimizer.block;

import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.crafting.pattern.AECraftingPattern;
import com.example.ae2lightoptimizer.integration.CraftingRipperPatterns;
import com.example.ae2lightoptimizer.item.ModItems;
import com.example.ae2lightoptimizer.storage.LoopStorageCellInventory;
import java.math.BigInteger;
import java.util.HashSet;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;

/** A fixed nine-recipe transaction. No intermediate stock, work queues or long-sized chunk loops. */
public final class CompressionOrder {
    private static final BigInteger NINE = BigInteger.valueOf(9);
    private static final BigInteger SCALE = NINE.pow(9);
    private static final BigInteger RUNS = SCALE.subtract(BigInteger.ONE).divide(BigInteger.valueOf(8));

    private CompressionOrder() {}

    public static boolean use(LoopIntegratedCpuBlockEntity cpu, Player player) {
        var paper = player.getMainHandItem();
        if (!paper.is(Items.PAPER) || !player.mayBuild() || player.isSpectator()) return false;
        var name = paper.getHoverName().getString().trim();
        if (!name.matches("(pack|unpack) [1-9][0-9]{0,35}E?")) return false;
        var amount = new BigInteger(name.substring(name.indexOf(' ') + 1).replace("E", "000000000000000000"));
        boolean pack = name.startsWith("pack ");
        var output = execute(cpu, pack, amount);
        player.sendSystemMessage(Component.literal(output == null
                ? "AE2LPT: check CPU, drive, patterns and stock"
                : "AE2LPT: +" + (pack ? amount : amount.multiply(SCALE)) + " " + output.getDisplayName().getString()));
        return true;
    }

    public static AEKey execute(LoopIntegratedCpuBlockEntity cpu, boolean pack, BigInteger units) {
        var level = cpu.getLevel();
        if (level == null || level.isClientSide() || !level.getServer().isSameThread()
                || units.signum() <= 0 || units.bitLength() > 180 || !cpu.isActive()) return null;
        var cluster = cpu.getCluster();
        if (cluster == null || cluster.isBusy() || cluster.getGrid() == null) return null;
        boolean infinite = false;
        for (var disk : cpu.cells()) infinite |= disk.is(ModItems.INFINITE_LOOP_STORAGE_CELL.get());
        if (!infinite) return null;
        CraftingRipperBlockEntity ripper = null;
        LoopStorageCellInventory cell = null;
        for (var side : Direction.values()) {
            var pos = cpu.getBlockPos().relative(side);
            if (!level.hasChunkAt(pos)) continue;
            var adjacent = level.getBlockEntity(pos);
            if (adjacent instanceof DriveBlockEntity drive && drive.getMainNode().isActive()
                    && drive.getMainNode().getGrid() == cluster.getGrid()
                    && drive.getOriginalCellInventory(0) instanceof LoopStorageCellInventory disk
                    && disk.tier().infinite()) {
                if (cell != null) return null;
                cell = disk;
            }
            if (adjacent instanceof CraftingRipperBlockEntity host && host.getMainNode().isActive()
                    && host.getMainNode().getGrid() == cluster.getGrid()) {
                if (ripper != null) return null;
                ripper = host;
            }
        }
        if (cell == null || ripper == null || ripper.getLogic().isBusy()) return null;
        var patterns = ripper.getLogic().getPatternInv();
        AEKey start = null, end = null;
        var seen = new HashSet<AEKey>();
        AECraftingPattern last = null;
        for (int i = 0; i < 9; i++) {
            int slot = (pack ? 0 : 9) + i;
            if (slot >= patterns.size()) return null;
            var details = PatternDetailsHelper.decodePattern(patterns.getStackInSlot(slot), level);
            if (!(details instanceof AECraftingPattern pattern) || pattern.getInputs().length != 1) return null;
            var input = pattern.getInputs()[0];
            var choices = input.getPossibleInputs();
            if (choices.length != 1 || choices[0].amount() != 1 || input.getMultiplier() != (pack ? 9 : 1)
                    || !(choices[0].what() instanceof AEItemKey key) || input.getRemainingKey(key) != null
                    || pattern.getPrimaryOutput().amount() != (pack ? 1 : 9)) return null;
            if (i == 0) start = key;
            else if (!key.equals(end)) return null;
            if (!seen.add(key)) return null;
            end = pattern.getPrimaryOutput().what();
            var counter = new KeyCounter();
            counter.add(key, input.getMultiplier());
            if (!CraftingRipperPatterns.validateInputs(pattern, new KeyCounter[]{counter}, level)) return null;
            last = pattern;
        }
        if (seen.contains(end)) return null;
        var root = units.multiply(SCALE);
        if (!cell.exchange(start, pack ? root : units, end, pack ? units : root, units.multiply(RUNS))) return null;
        // Entropy was already credited in the same cell transaction.
        ripper.getLogic().onRipperCrafted(last, 0);
        return end;
    }
}
