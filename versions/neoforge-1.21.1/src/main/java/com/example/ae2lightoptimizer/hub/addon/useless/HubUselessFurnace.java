package com.example.ae2lightoptimizer.hub.addon.useless;

import com.example.ae2lightoptimizer.hub.HubStructure;
import com.example.ae2lightoptimizer.hub.HubStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.*;

/**
 * Hub multiblock compatibility for Some Useless Things' Omniversal Alloy Furnace without block whitelists
 * in core hub code. Enforces one furnace core per hub, addresses internal assembly/mold hub/optional
 * passive hatch/same-tier coils anywhere inside the hub, and forcibly validates the furnace core.
 */
public final class HubUselessFurnace implements HubStructures.Listener {
    private static final Logger LOG = LoggerFactory.getLogger("AE2LpT/HubUselessFurnace");
    private static final int REQUIRED_COILS = 16;
    private static HubUselessFurnace instance;

    private final Abi abi;
    private final Map<HubStructure, Lease> byHub = new IdentityHashMap<>();
    private final Map<GlobalPos, Lease> byCore = new HashMap<>();
    private static final ThreadLocal<Boolean> IN_NATIVE_CHECK = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private record Lease(
            ServerLevel level,
            HubStructure hub,
            BlockPos corePos,
            int coilTier,
            BlockPos assemblyPos,
            BlockPos moldHubPos,
            @Nullable BlockPos passiveHatchPos,
            List<BlockPos> coils
    ) {}

    private HubUselessFurnace(Abi abi) {
        this.abi = abi;
    }

    public static void register() {
        if (instance != null || !ModList.get().isLoaded("useless_mod")) return;
        try {
            var adapter = new HubUselessFurnace(new Abi());
            instance = adapter;
            HubStructures.acceptAdditional((level, pos, be) ->
                    com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.hubBypass().allows("useless_mod")
                            && adapter.acceptsMember(level, pos, be));
            HubStructures.listen(adapter);
        } catch (ReflectiveOperationException | LinkageError ex) {
            LOG.warn("UselessMod omniversal furnace ABI unavailable; hub furnace adapter disabled.", ex);
        }
    }

    private boolean acceptsMember(ServerLevel level, BlockPos pos, @Nullable BlockEntity be) {
        if (abi.coreBe.isInstance(be) || abi.moldBe.isInstance(be) || abi.hatchBe.isInstance(be)
                || abi.assemblyBe.isInstance(be)) {
            return true;
        }
        return level.hasChunkAt(pos) && abi.coilBlock.isInstance(level.getBlockState(pos).getBlock());
    }

    @Override
    public void formed(ServerLevel level, HubStructure hub) {
        if (!com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.hubBypass().allows("useless_mod")) return;
        evaluateAndBind(level, hub);
    }

    @Override
    public void tick(ServerLevel level, HubStructure hub) {
        if (!com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.hubBypass().allows("useless_mod")) return;
        if (Math.floorMod(level.getGameTime() + hub.anchor().asLong(), 20) != 0) return;
        var existing = byHub.get(hub);
        if (existing != null) {
            if (!isLeaseIntact(existing)) {
                releaseLease(level, hub, false);
                evaluateAndBind(level, hub);
            }
            return;
        }
        evaluateAndBind(level, hub);
    }

    @Override
    public void removed(ServerLevel level, HubStructure hub, boolean unloading) {
        releaseLease(level, hub, unloading);
    }

    private void evaluateAndBind(ServerLevel level, HubStructure hub) {
        BlockEntity core = null;
        BlockEntity assembly = null;
        BlockEntity moldHub = null;
        BlockEntity passiveHatch = null;
        int coilTier = 0;
        var coils = new ArrayList<BlockPos>();

        for (var pos : hub.members()) {
            if (!level.hasChunkAt(pos)) return;
            var be = level.getBlockEntity(pos);
            if (abi.coreBe.isInstance(be)) {
                if (core != null) {
                    releaseLease(level, hub, false);
                    return; // More than one furnace core inside one hub is rejected to avoid conflicts.
                }
                core = be;
                continue;
            }
            if (abi.assemblyBe.isInstance(be)) {
                if (assembly != null) return;
                assembly = be;
                continue;
            }
            if (abi.moldBe.isInstance(be)) {
                if (moldHub != null) return;
                moldHub = be;
                continue;
            }
            if (abi.hatchBe.isInstance(be)) {
                if (passiveHatch != null) return;
                passiveHatch = be;
                continue;
            }
            Block block = level.getBlockState(pos).getBlock();
            if (abi.coilBlock.isInstance(block)) {
                int tier = abi.coilTier(block);
                if (tier <= 0) return;
                if (coilTier == 0) coilTier = tier;
                else if (coilTier != tier) return; // Mixed coil tiers are invalid.
                coils.add(pos.immutable());
            }
        }

        if (core == null || assembly == null || moldHub == null || coilTier <= 0 || coils.size() < REQUIRED_COILS) {
            return;
        }
        BlockPos corePos = core.getBlockPos().immutable();
        if (abi.isClaimedByOther(abi.assemblyClaimedByOther, assembly, corePos)) return;
        if (passiveHatch != null && abi.isClaimedByOther(abi.hatchClaimedByOther, passiveHatch, corePos)) return;

        var lease = new Lease(
                level, hub, corePos, coilTier,
                assembly.getBlockPos().immutable(),
                moldHub.getBlockPos().immutable(),
                passiveHatch == null ? null : passiveHatch.getBlockPos().immutable(),
                List.copyOf(coils)
        );
        byHub.put(hub, lease);
        byCore.put(GlobalPos.of(level.dimension(), corePos), lease);
        abi.requestValidation(core);
    }

    private void releaseLease(ServerLevel level, HubStructure hub, boolean unloading) {
        var lease = byHub.remove(hub);
        if (lease == null) return;
        byCore.remove(GlobalPos.of(lease.level.dimension(), lease.corePos), lease);
        if (!unloading && level.hasChunkAt(lease.corePos)) {
            var core = level.getBlockEntity(lease.corePos);
            if (abi.coreBe.isInstance(core)) {
                long gen = abi.structureGeneration(core);
                unlinkParts(level, lease, gen);
                abi.requestValidation(core);
            }
        }
    }

    private void unlinkParts(ServerLevel level, Lease lease, long generation) {
        if (level.hasChunkAt(lease.assemblyPos)) {
            var assembly = level.getBlockEntity(lease.assemblyPos);
            if (abi.assemblyBe.isInstance(assembly)) {
                abi.link(abi.assemblyLink, assembly, null, generation);
            }
        }
        if (level.hasChunkAt(lease.moldHubPos)) {
            var moldHub = level.getBlockEntity(lease.moldHubPos);
            if (abi.moldBe.isInstance(moldHub)) {
                abi.link(abi.moldLink, moldHub, null, generation);
            }
        }
        if (lease.passiveHatchPos != null && level.hasChunkAt(lease.passiveHatchPos)) {
            var hatch = level.getBlockEntity(lease.passiveHatchPos);
            if (abi.hatchBe.isInstance(hatch)) {
                abi.link(abi.hatchLink, hatch, null, generation);
            }
        }
    }

    private boolean isLeaseIntact(Lease lease) {
        ServerLevel l = lease.level;
        if (HubStructures.find(l, lease.corePos) != lease.hub) return false;
        if (!l.hasChunkAt(lease.corePos) || !abi.coreBe.isInstance(l.getBlockEntity(lease.corePos))) return false;
        if (!l.hasChunkAt(lease.assemblyPos)) return false;
        var assembly = l.getBlockEntity(lease.assemblyPos);
        if (!abi.assemblyBe.isInstance(assembly) || abi.isClaimedByOther(abi.assemblyClaimedByOther, assembly, lease.corePos)) return false;
        if (!l.hasChunkAt(lease.moldHubPos) || !abi.moldBe.isInstance(l.getBlockEntity(lease.moldHubPos))) return false;
        if (lease.passiveHatchPos != null) {
            if (!l.hasChunkAt(lease.passiveHatchPos)) return false;
            var hatch = l.getBlockEntity(lease.passiveHatchPos);
            if (!abi.hatchBe.isInstance(hatch) || abi.isClaimedByOther(abi.hatchClaimedByOther, hatch, lease.corePos)) return false;
        }
        int matchedCoils = 0;
        for (var cPos : lease.coils) {
            if (!l.hasChunkAt(cPos)) return false;
            Block block = l.getBlockState(cPos).getBlock();
            if (!abi.coilBlock.isInstance(block) || abi.coilTier(block) != lease.coilTier) return false;
            matchedCoils++;
        }
        return matchedCoils >= REQUIRED_COILS;
    }

    /** Native linkFunctionalParts only scans the 3x4x3 template; link hub-addressed functional blocks too. */
    public static void syncLeaseLinks(BlockEntity core) {
        var s = instance;
        if (s == null || !(core.getLevel() instanceof ServerLevel l)) return;
        var lease = s.byCore.get(GlobalPos.of(l.dimension(), core.getBlockPos()));
        if (lease == null || lease.level != l) return;
        boolean formed = s.abi.coreFormed(core);
        long gen = s.abi.structureGeneration(core);
        BlockPos linkTarget = formed ? lease.corePos : null;
        if (l.hasChunkAt(lease.assemblyPos)) {
            var assembly = l.getBlockEntity(lease.assemblyPos);
            if (s.abi.assemblyBe.isInstance(assembly)) {
                s.abi.link(s.abi.assemblyLink, assembly, linkTarget, gen);
            }
        }
        if (l.hasChunkAt(lease.moldHubPos)) {
            var moldHub = l.getBlockEntity(lease.moldHubPos);
            if (s.abi.moldBe.isInstance(moldHub)) {
                s.abi.link(s.abi.moldLink, moldHub, linkTarget, gen);
            }
        }
        if (lease.passiveHatchPos != null && l.hasChunkAt(lease.passiveHatchPos)) {
            var hatch = l.getBlockEntity(lease.passiveHatchPos);
            if (s.abi.hatchBe.isInstance(hatch)) {
                s.abi.link(s.abi.hatchLink, hatch, formed ? lease.corePos : null, gen);
            }
        }
    }

    public static void onCoreRemoval(BlockEntity core) {
        var s = instance;
        if (s == null || !(core.getLevel() instanceof ServerLevel l)) return;
        var lease = s.byCore.get(GlobalPos.of(l.dimension(), core.getBlockPos()));
        if (lease == null || lease.level != l || lease.passiveHatchPos == null) return;
        if (l.hasChunkAt(lease.passiveHatchPos)) {
            var hatch = l.getBlockEntity(lease.passiveHatchPos);
            if (s.abi.hatchBe.isInstance(hatch)) {
                s.abi.prepareHatchRemoval(hatch, core);
            }
        }
    }

    @Nullable
    public static Object overrideValidate(LevelReader level, BlockPos corePos, Direction facing) {
        var s = instance;
        if (s == null || Boolean.TRUE.equals(IN_NATIVE_CHECK.get()) || !(level instanceof ServerLevel sl)) return null;
        var lease = s.byCore.get(GlobalPos.of(sl.dimension(), corePos));
        if (lease == null || sl != lease.level) return null;

        // Native complete 3x4x3 structure always takes priority.
        IN_NATIVE_CHECK.set(Boolean.TRUE);
        try {
            Object nativeResult = s.abi.nativeValidate.invoke(null, level, corePos, facing);
            if (nativeResult != null && Boolean.TRUE.equals(s.abi.resultValid.invoke(nativeResult))) {
                return nativeResult;
            }
        } catch (ReflectiveOperationException ex) {
            LOG.error("Native furnace validation delegate failed at {}", corePos, ex);
            return null;
        } finally {
            IN_NATIVE_CHECK.remove();
        }

        if (!s.isLeaseIntact(lease)) {
            s.releaseLease(lease.level, lease.hub, false);
            return null;
        }
        try {
            return s.abi.resultCtor.newInstance(
                    true, lease.coilTier, lease.assemblyPos, lease.moldHubPos, lease.passiveHatchPos, List.of());
        } catch (ReflectiveOperationException ex) {
            LOG.error("Failed building hub furnace ValidationResult at {}", corePos, ex);
            return null;
        }
    }

    private static final class Abi {
        final Class<?> coreBe;
        final Class<?> assemblyBe;
        final Class<?> moldBe;
        final Class<?> hatchBe;
        final Class<?> coilBlock;
        final Method coilTier;
        final Method requestValidation;
        final Method assemblyClaimedByOther;
        final Method hatchClaimedByOther;
        final Method assemblyLink;
        final Method moldLink;
        final Method hatchLink;
        final Method prepareHatchRemoval;
        final Method nativeValidate;
        final Method resultValid;
        final Constructor<?> resultCtor;
        final Field coreFormedField;
        final Field coreGenerationField;

        Abi() throws ReflectiveOperationException {
            var loader = HubUselessFurnace.class.getClassLoader();
            String be = "com.sorrowmist.useless.content.blockentities.multiblock.";
            String blk = "com.sorrowmist.useless.content.blocks.multiblock.";
            coreBe = Class.forName(be + "MultiblockAlloyFurnaceCoreBlockEntity", false, loader);
            assemblyBe = Class.forName(be + "MePatternAssemblyBlockEntity", false, loader);
            moldBe = Class.forName(be + "OmniversalMoldHubBlockEntity", false, loader);
            hatchBe = Class.forName(be + "PassiveCraftingHatchBlockEntity", false, loader);
            coilBlock = Class.forName(blk + "UselessCoilBlock", false, loader);
            coilTier = coilBlock.getMethod("tier");
            requestValidation = coreBe.getMethod("requestStructureValidation");
            assemblyClaimedByOther = assemblyBe.getMethod("isClaimedByOtherController", BlockPos.class);
            hatchClaimedByOther = hatchBe.getMethod("isClaimedByOtherController", BlockPos.class);
            assemblyLink = assemblyBe.getMethod("linkController", BlockPos.class, long.class);
            moldLink = moldBe.getMethod("linkController", BlockPos.class, long.class);
            hatchLink = hatchBe.getMethod("linkController", BlockPos.class, long.class);
            prepareHatchRemoval = hatchBe.getMethod("prepareForControllerRemoval", coreBe);
            coreFormedField = coreBe.getDeclaredField("formed");
            coreFormedField.setAccessible(true);
            coreGenerationField = coreBe.getDeclaredField("structureGeneration");
            coreGenerationField.setAccessible(true);
            Class<?> structure = Class.forName(blk + "OmniversalAlloyFurnaceStructure", false, loader);
            Class<?> result = Class.forName(blk + "OmniversalAlloyFurnaceStructure$ValidationResult", false, loader);
            nativeValidate = structure.getMethod("validate", LevelReader.class, BlockPos.class, Direction.class);
            resultValid = result.getMethod("valid");
            resultCtor = result.getConstructor(boolean.class, int.class, BlockPos.class, BlockPos.class, BlockPos.class, List.class);
        }

        int coilTier(Block block) {
            try {
                return (Integer) coilTier.invoke(block);
            } catch (ReflectiveOperationException ex) {
                return 0;
            }
        }

        void requestValidation(BlockEntity core) {
            try {
                requestValidation.invoke(core);
            } catch (ReflectiveOperationException ignored) {
            }
        }

        boolean coreFormed(BlockEntity core) {
            try {
                return coreFormedField.getBoolean(core);
            } catch (IllegalAccessException ex) {
                return false;
            }
        }

        long structureGeneration(BlockEntity core) {
            try {
                return coreGenerationField.getLong(core);
            } catch (IllegalAccessException ex) {
                return 0L;
            }
        }

        void link(Method method, BlockEntity part, @Nullable BlockPos controllerPos, long generation) {
            try {
                method.invoke(part, controllerPos, generation);
            } catch (ReflectiveOperationException ignored) {
            }
        }

        void prepareHatchRemoval(BlockEntity hatch, BlockEntity core) {
            try {
                prepareHatchRemoval.invoke(hatch, core);
            } catch (ReflectiveOperationException ignored) {
            }
        }

        boolean isClaimedByOther(Method method, BlockEntity target, BlockPos corePos) {
            try {
                return Boolean.TRUE.equals(method.invoke(target, corePos));
            } catch (ReflectiveOperationException ex) {
                return true;
            }
        }
    }
}
