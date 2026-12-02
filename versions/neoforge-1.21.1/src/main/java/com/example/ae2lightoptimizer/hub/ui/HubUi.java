package com.example.ae2lightoptimizer.hub.ui;

import appeng.api.upgrades.IUpgradeableObject;
import appeng.api.upgrades.Upgrades;
import appeng.api.util.DimensionalBlockPos;
import appeng.blockentity.crafting.CraftingBlockEntity;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuLocators;
import appeng.util.Platform;
import com.example.ae2lightoptimizer.hub.*;
import com.example.ae2lightoptimizer.hub.cpu.HubCpu;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;

/** All inventory ownership remains with the member BE. There is no shell inventory to drop or duplicate. */
public final class HubUi {
    private HubUi() {}
    public static void register(IEventBus bus) { HubMenu.MENUS.register(bus); net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(HubMemberLease::tick); }
    static boolean permitted(ServerPlayer actor, ServerLevel level, BlockPos pos) {
        return !actor.isSpectator() && actor.level() == level && level.hasChunkAt(pos)
                && Platform.hasPermissions(new DimensionalBlockPos(level, pos), actor);
    }
    static HubStructure accessible(ServerPlayer player, HubBlockEntity shell) {
        if (!(shell.getLevel() instanceof ServerLevel level) || shell.isRemoved()
                || !permitted(player, level, shell.getBlockPos())
                || player.distanceToSqr(Vec3.atCenterOf(shell.getBlockPos())) > 64
                || level.getBlockEntity(shell.getBlockPos()) != shell) return null;
        return HubStructures.find(level, shell.getBlockPos());
    }
    static HubStructure validated(ServerPlayer player, HubBlockEntity shell) {
        return accessible(player, shell) == null ? null : HubStructures.validateForAction((ServerLevel)shell.getLevel(),shell.getBlockPos());
    }
    static BlockEntity findSoleOpenableMember(ServerPlayer player, ServerLevel level, HubStructure structure) {
        BlockEntity sole = null;
        Set<CraftingCPUCluster> seenCpuClusters = null;
        for (var pos : structure.members()) {
            if (!permitted(player, level, pos)) continue;
            var member = level.getBlockEntity(pos);
            if (member == null || member.isRemoved() || !HubMemberMenus.hasMenu(member)) continue;
            if (member instanceof CraftingBlockEntity cpu && HubCpu.isVanillaPathCpuMember(cpu) && cpu.getCluster() != null) {
                var cluster = cpu.getCluster();
                if (seenCpuClusters == null) {
                    seenCpuClusters = Collections.newSetFromMap(new IdentityHashMap<>());
                }
                if (!seenCpuClusters.add(cluster)) {
                    continue;
                }
            }
            if (sole != null) return null;
            sole = member;
        }
        return sole;
    }

    public static void open(ServerPlayer player, HubBlockEntity shell) {
        var structure = validated(player, shell);
        if (structure == null) return;
        if (shell.getLevel() instanceof ServerLevel level) {
            var sole = findSoleOpenableMember(player, level, structure);
            if (sole != null && HubMemberMenus.open(player, shell, sole)) {
                HubMemberLease.begin(player, shell, sole);
                return;
            }
        }
        MenuOpener.open(HubMenu.TYPE.get(), player, MenuLocators.forBlockEntity(shell));
    }
    public static boolean insertUpgrades(ServerPlayer player, HubBlockEntity shell, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (!player.isShiftKeyDown() || !Upgrades.isUpgradeCardItem(held)) return false;
        var structure = validated(player, shell);
        if (structure == null) return true;
        var level = (ServerLevel)shell.getLevel();
        for (var pos : structure.members()) {
            if (held.isEmpty()) break;
            if (!permitted(player, level, pos)) continue;
            var member = level.getBlockEntity(pos);
            IUpgradeableObject upgradeHost = member instanceof IUpgradeableObject u ? u : null;
            if (upgradeHost == null && member instanceof appeng.helpers.patternprovider.PatternProviderLogicHost h
                    && h.getLogic() instanceof IUpgradeableObject u) upgradeHost = u;
            if (upgradeHost == null) continue;
            var inv = upgradeHost.getUpgrades();
            int allowed = Math.max(0, inv.getMaxInstalled(held.getItem()) - inv.getInstalledUpgrades(held.getItem()));
            int offered = Math.min(held.getCount(), allowed);
            if (offered == 0) continue;
            var remaining = inv.addItems(held.copyWithCount(offered));
            int inserted = offered - remaining.getCount();
            if (inserted > 0) {
                held.shrink(inserted);
                member.setChanged();
            }
        }
        return true;
    }
}