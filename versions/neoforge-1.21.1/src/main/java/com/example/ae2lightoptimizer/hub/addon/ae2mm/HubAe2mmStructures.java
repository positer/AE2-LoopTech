package com.example.ae2lightoptimizer.hub.addon.ae2mm;

import com.example.ae2lightoptimizer.hub.HubStructure;
import com.example.ae2lightoptimizer.hub.HubStructures;
import com.example.ae2lightoptimizer.hub.addon.ae2mm.Ae2mmLayout.DisplayHint;
import com.example.ae2lightoptimizer.hub.addon.ae2mm.Ae2mmLayout.Group;
import com.example.ae2lightoptimizer.hub.addon.ae2mm.Ae2mmLayout.Kind;
import com.example.ae2lightoptimizer.hub.addon.ae2mm.Ae2mmLayout.Part;
import com.example.ae2lightoptimizer.hub.addon.ae2mm.Ae2mmLayout.StructureType;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;
import org.slf4j.LoggerFactory;

/**
 * Forces AE2MM multiblocks to form inside a Loop Integration Hub without requiring their
 * external blueprints or loading any chunk outside the hub shell.
 */
public final class HubAe2mmStructures implements HubStructures.Listener {
    private static final String MOD_ID = "ae2mm";
    private static HubAe2mmStructures instance;

    private final Ae2mmApi api;
    private final Map<HubStructure, List<Mount>> byHub = new IdentityHashMap<>();
    private final Map<HubStructure, ServerLevel> hubLevels = new IdentityHashMap<>();
    private final Map<BlockEntity, Mount> byEntity = new IdentityHashMap<>();
    private final Map<Object, Mount> byFormation = new IdentityHashMap<>();
    private final Map<BlockEntity, HubStructure> displaysToHub = new IdentityHashMap<>();

    private HubAe2mmStructures(Ae2mmApi api) {
        this.api = api;
    }

    public static void register() {
        if (instance != null || !ModList.get().isLoaded(MOD_ID)) return;
        try {
            var adapter = new HubAe2mmStructures(new Ae2mmApi());
            instance = adapter;
            HubStructures.acceptAdditional((level, pos, entity) -> {
                if (!com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.hubBypass().allows(MOD_ID)) return false;
                var id = BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock());
                String key = id.toString();
                if (Ae2mmLayout.UPGRADE_BLOCKS.containsKey(key)) return true;
                return MOD_ID.equals(id.getNamespace()) && switch (id.getPath()) {
                    case "ae_factory_controller", "ae_factory_pattern",
                         "ae_reactors_controller", "ae_reactors_pattern",
                         "ae_multiblock_display" -> entity != null;
                    default -> false;
                };
            });
            HubStructures.listen(adapter);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException unsupported) {
            LoggerFactory.getLogger(HubAe2mmStructures.class)
                    .warn("Unrecognized AE2MM multiblock API. Leaving native structures unchanged.", unsupported);
        }
    }

    static final class Mount {
        final HubStructure hub;
        final StructureType type;
        final Set<ChunkPos> chunks;
        final BlockEntity primaryController;
        final BlockEntity secondaryController;
        final List<BlockEntity> controllers;
        final BlockEntity specialSlot;
        final List<BlockEntity> patterns;
        final Set<String> upgrades;
        Object formation;

        Mount(HubStructure hub, StructureType type, Set<ChunkPos> chunks,
                BlockEntity primaryController, BlockEntity secondaryController,
                BlockEntity specialSlot, List<BlockEntity> patterns, Set<String> upgrades) {
            this.hub = hub;
            this.type = type;
            this.chunks = chunks;
            this.primaryController = primaryController;
            this.secondaryController = secondaryController;
            this.controllers = secondaryController == null
                    ? List.of(primaryController)
                    : List.of(primaryController, secondaryController);
            this.specialSlot = specialSlot;
            this.patterns = List.copyOf(patterns);
            this.upgrades = Set.copyOf(upgrades);
        }

        boolean isDisplayType() {
            return type == StructureType.ENERGY_HUB
                    || type == StructureType.IMMERSIVE_TOWER
                    || type == StructureType.MYSTIC_PROJECTION;
        }
    }

    private static Set<ChunkPos> footprint(HubStructure hub) {
        var first = new ChunkPos(hub.anchor());
        var last = new ChunkPos(hub.max());
        var result = new HashSet<ChunkPos>();
        for (int x = first.x; x <= last.x; x++) {
            for (int z = first.z; z <= last.z; z++) {
                result.add(new ChunkPos(x, z));
            }
        }
        return Set.copyOf(result);
    }

    @Override
    public void formed(ServerLevel level, HubStructure hub) {
        if (!com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.hubBypass().allows(MOD_ID)) return;
        var parts = new ArrayList<Part>();
        var partEntities = new LinkedHashMap<Part, BlockEntity>();
        for (BlockPos pos : hub.members()) {
            BlockState state = level.getBlockState(pos);
            ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
            String fullId = id.toString();
            BlockEntity be = level.getBlockEntity(pos);

            String upgradeName = Ae2mmLayout.UPGRADE_BLOCKS.get(fullId);
            if (upgradeName != null) {
                parts.add(Part.upgrade(upgradeName, pos.getX(), pos.getY(), pos.getZ()));
                continue;
            }
            if (!MOD_ID.equals(id.getNamespace()) || be == null || be.isRemoved()) continue;

            switch (id.getPath()) {
                case "ae_factory_controller" -> {
                    if (!api.factoryEnabled() || !api.availableFactory(level, be, hub)) continue;
                    var p = Part.of(Kind.FACTORY_CONTROLLER, pos.getX(), pos.getY(), pos.getZ());
                    parts.add(p);
                    partEntities.put(p, be);
                }
                case "ae_factory_pattern" -> {
                    if (!api.factoryEnabled()) continue;
                    var p = Part.of(Kind.FACTORY_PATTERN, pos.getX(), pos.getY(), pos.getZ());
                    parts.add(p);
                    partEntities.put(p, be);
                }
                case "ae_reactors_controller" -> {
                    if (!api.reactorEnabled() || !api.availableReactor(level, be, hub)) continue;
                    var p = Part.of(Kind.REACTOR_CONTROLLER, pos.getX(), pos.getY(), pos.getZ());
                    parts.add(p);
                    partEntities.put(p, be);
                }
                case "ae_reactors_pattern" -> {
                    if (!api.reactorEnabled()) continue;
                    var p = Part.of(Kind.REACTOR_PATTERN, pos.getX(), pos.getY(), pos.getZ());
                    parts.add(p);
                    partEntities.put(p, be);
                }
                case "ae_multiblock_display" -> {
                    displaysToHub.put(be, hub);
                    if (!api.availableDisplay(level, be, hub)) continue;
                    DisplayHint hint = api.displayHint(be);
                    UUID owner = api.displayOwner(be);
                    var p = Part.display(
                            pos.getX(), pos.getY(), pos.getZ(), hint, owner,
                            api.energyAllowed(level, be, owner),
                            api.towerAllowed(level, owner),
                            api.mysticAllowed(level, owner));
                    parts.add(p);
                    partEntities.put(p, be);
                }
                default -> { }
            }
        }
        hubLevels.put(hub, level);
        if (parts.isEmpty()) return;

        var chunks = footprint(hub);
        var groups = Ae2mmLayout.assign(parts, api.reactorEnabled(), api.isOccultismLoaded());
        var mounts = new ArrayList<Mount>();
        for (Group g : groups) {
            Mount m = createMount(hub, g, chunks, partEntities);
            registerMount(m);
            mounts.add(m);
        }
        if (mounts.isEmpty()) return;
        var applied = new ArrayList<Mount>(mounts.size());
        for (Mount m : mounts) {
            if (applyMount(level, m, true, false)) {
                applied.add(m);
            } else {
                unregisterMount(m);
            }
        }
        if (!applied.isEmpty()) byHub.put(hub, applied);
    }

    @Override
    public void removed(ServerLevel level, HubStructure hub, boolean unloading) {
        hubLevels.remove(hub);
        displaysToHub.values().removeIf(h -> h == hub);
        var mounts = byHub.remove(hub);
        if (mounts == null) return;
        for (Mount m : mounts.reversed()) {
            unregisterMount(m);
        }
        for (Mount m : mounts.reversed()) {
            applyMount(level, m, false, unloading);
        }
    }

    private Mount createMount(HubStructure hub, Group g, Set<ChunkPos> chunks, Map<Part, BlockEntity> entities) {
        BlockEntity primary = Objects.requireNonNull(entities.get(g.primaryController()));
        BlockEntity secondary = g.secondaryController() == null ? null : entities.get(g.secondaryController());
        BlockEntity special = g.specialSlot() == null ? null : entities.get(g.specialSlot());
        List<BlockEntity> patterns = new ArrayList<>(g.patternParts().size());
        for (Part p : g.patternParts()) {
            BlockEntity be = entities.get(p);
            if (be != null) patterns.add(be);
        }
        return new Mount(hub, g.type(), chunks, primary, secondary, special, patterns, g.upgrades());
    }

    private void registerMount(Mount m) {
        for (BlockEntity c : m.controllers) byEntity.put(c, m);
        if (m.specialSlot != null) byEntity.put(m.specialSlot, m);
        for (BlockEntity p : m.patterns) byEntity.put(p, m);
    }

    private void unregisterMount(Mount m) {
        for (BlockEntity c : m.controllers) byEntity.remove(c, m);
        if (m.specialSlot != null) byEntity.remove(m.specialSlot, m);
        for (BlockEntity p : m.patterns) byEntity.remove(p, m);
        if (m.formation != null) byFormation.remove(m.formation, m);
    }

    private boolean applyMount(ServerLevel level, Mount m, boolean active, boolean unloading) {
        long gameTime = level.getGameTime();
        try {
            switch (m.type) {
                case FACTORY -> {
                    if (active) {
                        Object formation = api.factoryFormationCtor.newInstance(m.primaryController.getBlockPos(), 0);
                        m.formation = formation;
                        byFormation.put(formation, m);
                        for (BlockEntity c : m.controllers) {
                            api.factorySetFormation.invoke(c, formation);
                            api.clockChecked.invoke(api.factoryGetCheck.invoke(c), gameTime);
                        }
                        for (BlockEntity p : m.patterns) {
                            api.factoryPatternSetFormed.invoke(p, true);
                        }
                        api.chunksFactory.invoke(null, level, null, formation);
                        Object processor = api.factoryGetProcessor.invoke(m.primaryController);
                        if (processor != null) {
                            api.fpRefreshed.setLong(processor, Long.MIN_VALUE);
                            api.factoryRefresh.invoke(processor, m.primaryController);
                        }
                    } else if (!unloading) {
                        Object old = m.formation;
                        for (BlockEntity c : m.controllers) {
                            if (!c.isRemoved()) api.factorySetFormation.invoke(c, new Object[]{null});
                        }
                        for (BlockEntity p : m.patterns) {
                            if (!p.isRemoved()) api.factoryPatternSetFormed.invoke(p, false);
                        }
                        api.chunksRemoveFactory.invoke(null, level, m.primaryController.getBlockPos(), old);
                    }
                }
                case REACTOR -> {
                    if (active) {
                        Object formation = api.reactorFormationCtor.newInstance(m.primaryController.getBlockPos(), 0);
                        m.formation = formation;
                        byFormation.put(formation, m);
                        for (BlockEntity c : m.controllers) {
                            api.reactorSetFormation.invoke(c, formation);
                            api.clockChecked.invoke(api.reactorGetCheck.invoke(c), gameTime);
                        }
                        api.chunksReactor.invoke(null, level, null, formation);
                        Object processor = api.reactorGetProcessor.invoke(m.primaryController);
                        if (processor != null) {
                            api.rpRefreshed.setLong(processor, Long.MIN_VALUE);
                            api.reactorRefresh.invoke(processor, m.primaryController);
                        }
                    } else if (!unloading) {
                        Object old = m.formation;
                        for (BlockEntity c : m.controllers) {
                            if (!c.isRemoved()) api.reactorSetFormation.invoke(c, new Object[]{null});
                        }
                        api.chunksRemoveReactor.invoke(null, level, m.primaryController.getBlockPos(), old);
                    }
                }
                case ENERGY_HUB -> {
                    if (active) {
                        Direction facing = m.primaryController.getBlockState().getValue(api.displayFacing);
                        Object formation = api.energyAt.invoke(null, m.primaryController.getBlockPos(), facing);
                        UUID owner = api.displayOwner(m.primaryController);
                        if (owner == null) return false;
                        Object wallet = api.energyDataGet.invoke(null, level, owner);
                        if (!Boolean.TRUE.equals(api.energyDataClaim.invoke(wallet, level, m.primaryController.getBlockPos()))) {
                            return false;
                        }
                        m.formation = formation;
                        byFormation.put(formation, m);
                        api.displayUpdateEnergy.invoke(m.primaryController, formation, api.energyAnchorOffset, true, gameTime);
                        if (m.specialSlot != null) {
                            api.displayUpdateEnergy.invoke(m.specialSlot, formation, api.energyUpgradeOffset, true, gameTime);
                        }
                        api.chunksEnergyHub.invoke(null, level, formation);
                    } else if (!unloading) {
                        // Preserve wallet ownership and balance across shell teardown.
                        Object old = m.formation;
                        if (!m.primaryController.isRemoved() && old != null) {
                            api.displayUpdateEnergy.invoke(m.primaryController, old, api.energyAnchorOffset, false, gameTime);
                        }
                        if (m.specialSlot != null && !m.specialSlot.isRemoved() && old != null) {
                            api.displayUpdateEnergy.invoke(m.specialSlot, old, api.energyUpgradeOffset, false, gameTime);
                        }
                        api.chunksRemoveEnergy.invoke(null, level, m.primaryController.getBlockPos());
                    }
                }
                case IMMERSIVE_TOWER -> {
                    if (active) {
                        Direction facing = m.primaryController.getBlockState().getValue(api.displayFacing);
                        Object formation = api.towerAt.invoke(null, m.primaryController.getBlockPos(), facing);
                        m.formation = formation;
                        byFormation.put(formation, m);
                        api.displayUpdateTower.invoke(m.primaryController, formation, 1, true, gameTime);
                        for (BlockEntity p : m.patterns) {
                            api.displayUpdateTower.invoke(p, formation, 0, true, gameTime);
                        }
                        api.chunksTower.invoke(null, level, formation);
                    } else if (!unloading) {
                        Object old = m.formation;
                        if (!m.primaryController.isRemoved() && old != null) {
                            api.displayUpdateTower.invoke(m.primaryController, old, 1, false, gameTime);
                        }
                        for (BlockEntity p : m.patterns) {
                            if (!p.isRemoved() && old != null) {
                                api.displayUpdateTower.invoke(p, old, 0, false, gameTime);
                            }
                        }
                        api.chunksRemoveTower.invoke(null, level, m.primaryController.getBlockPos());
                    }
                }
                case MYSTIC_PROJECTION -> {
                    if (active) {
                        Direction facing = m.primaryController.getBlockState().getValue(api.displayFacing);
                        Object formation = api.mysticAt.invoke(null, m.primaryController.getBlockPos(), facing, 1);
                        m.formation = formation;
                        byFormation.put(formation, m);
                        api.displayUpdateMystic.invoke(m.primaryController, formation, 1, true, gameTime);
                        if (m.specialSlot != null) {
                            api.displayUpdateMystic.invoke(m.specialSlot, formation, 3, true, gameTime);
                        }
                        for (BlockEntity p : m.patterns) {
                            api.displayUpdateMystic.invoke(p, formation, 2, true, gameTime);
                        }
                    } else if (!unloading) {
                        Object old = m.formation;
                        if (!m.primaryController.isRemoved() && old != null) {
                            api.displayUpdateMystic.invoke(m.primaryController, old, 1, false, gameTime);
                        }
                        if (m.specialSlot != null && !m.specialSlot.isRemoved() && old != null) {
                            api.displayUpdateMystic.invoke(m.specialSlot, old, 3, false, gameTime);
                        }
                        for (BlockEntity p : m.patterns) {
                            if (!p.isRemoved() && old != null) {
                                api.displayUpdateMystic.invoke(p, old, 2, false, gameTime);
                            }
                        }
                    }
                }
            }
            return true;
        } catch (ReflectiveOperationException e) {
            LoggerFactory.getLogger(HubAe2mmStructures.class)
                    .warn("Failed to apply AE2MM hub mount {} at {}", m.type, m.primaryController.getBlockPos(), e);
            return false;
        }
    }

    /** Re-evaluates only unmounted display screens inside the same hub after a player chooses a structure tab. */
    public static void onDisplaySelectionChanged(Object displayObj) {
        if (instance == null || !(displayObj instanceof BlockEntity display) || display.isRemoved()) return;
        if (instance.byEntity.containsKey(display)) return;
        HubStructure hub = instance.displaysToHub.get(display);
        if (hub == null) return;
        ServerLevel level = instance.hubLevels.get(hub);
        if (level == null) return;

        var parts = new ArrayList<Part>();
        var partEntities = new LinkedHashMap<Part, BlockEntity>();
        for (BlockPos pos : hub.members()) {
            if (!level.hasChunkAt(pos)) continue;
            BlockEntity be = level.getBlockEntity(pos);
            if (be == null || be.isRemoved() || !instance.api.displayClass.isInstance(be)) continue;
            if (instance.byEntity.containsKey(be)) continue;
            if (!instance.api.availableDisplay(level, be, hub)) continue;
            DisplayHint hint = instance.api.displayHint(be);
            UUID owner = instance.api.displayOwner(be);
            var p = Part.display(
                    pos.getX(), pos.getY(), pos.getZ(), hint, owner,
                    instance.api.energyAllowed(level, be, owner),
                    instance.api.towerAllowed(level, owner),
                    instance.api.mysticAllowed(level, owner));
            parts.add(p);
            partEntities.put(p, be);
        }
        if (parts.isEmpty()) return;
        var groups = Ae2mmLayout.assignDisplaysOnly(parts, instance.api.isOccultismLoaded());
        if (groups.isEmpty()) return;
        var chunks = footprint(hub);
        var hubMounts = instance.byHub.computeIfAbsent(hub, unused -> new ArrayList<>());
        for (Group g : groups) {
            Mount m = instance.createMount(hub, g, chunks, partEntities);
            instance.registerMount(m);
            if (instance.applyMount(level, m, true, false)) {
                hubMounts.add(m);
            } else {
                instance.unregisterMount(m);
            }
        }
        if (hubMounts.isEmpty()) instance.byHub.remove(hub);
    }

    private static Mount mountOf(Object entity) {
        if (instance == null || !(entity instanceof BlockEntity be)) return null;
        return instance.byEntity.get(be);
    }

    private static Mount mountOfFormation(Object formation) {
        if (instance == null || formation == null) return null;
        return instance.byFormation.get(formation);
    }

    public static boolean isManagedFactory(Object controller) {
        Mount m = mountOf(controller);
        return m != null && m.type == StructureType.FACTORY;
    }

    public static boolean isManagedReactor(Object controller) {
        Mount m = mountOf(controller);
        return m != null && m.type == StructureType.REACTOR;
    }

    public static boolean isManagedDisplay(Object display) {
        Mount m = mountOf(display);
        return m != null && m.isDisplayType();
    }

    public static Boolean isFactoryUpgradeController(Object controller) {
        Mount m = mountOf(controller);
        if (m == null || m.type != StructureType.FACTORY) return null;
        return m.secondaryController == controller;
    }

    public static Boolean factoryParallelSquared(Object controller) {
        Mount m = mountOf(controller);
        if (m == null || m.type != StructureType.FACTORY) return null;
        if (m.secondaryController == null) return false;
        return instance.api.isCreativeCard(instance.api.getFactoryUpgrade(m.secondaryController, 2));
    }

    public static List<?> factoryControllers(Object controller) {
        Mount m = mountOf(controller);
        return (m != null && m.type == StructureType.FACTORY) ? m.controllers : null;
    }

    public static List<?> reactorControllers(Object controller) {
        Mount m = mountOf(controller);
        return (m != null && m.type == StructureType.REACTOR) ? m.controllers : null;
    }

    public static Object factoryHost(Object controller) {
        Mount m = mountOf(controller);
        if (m == null || m.type != StructureType.FACTORY) return null;
        Object host = instance.api.resolveActiveHost(m.controllers, instance.api.factoryGetMainNode, instance.api.factoryControllerClass);
        return host == null ? NO_HOST : host;
    }

    public static Object reactorHost(Object controller) {
        Mount m = mountOf(controller);
        if (m == null || m.type != StructureType.REACTOR) return null;
        Object host = instance.api.resolveActiveHost(m.controllers, instance.api.reactorGetMainNode, instance.api.reactorControllerClass);
        return host == null ? NO_HOST : host;
    }

    /** Sentinel distinguishing "hub-managed with no active external host" from "not hub-managed". */
    public static final Object NO_HOST = new Object();

    public static boolean refreshFactoryProcessor(Object processor, Object controller) {
        Mount m = mountOf(controller);
        if (m == null || m.type != StructureType.FACTORY) return false;
        BlockEntity host = (BlockEntity) instance.api.resolveActiveHost(
                m.controllers, instance.api.factoryGetMainNode, instance.api.factoryControllerClass);
        instance.api.refreshFactoryProcessor(processor, (BlockEntity) controller, m.patterns, m.upgrades, host);
        return true;
    }

    public static boolean refreshReactorProcessor(Object processor, Object controller) {
        Mount m = mountOf(controller);
        if (m == null || m.type != StructureType.REACTOR) return false;
        BlockEntity host = (BlockEntity) instance.api.resolveActiveHost(
                m.controllers, instance.api.reactorGetMainNode, instance.api.reactorControllerClass);
        instance.api.refreshReactorProcessor(processor, (BlockEntity) controller, m.patterns, host);
        return true;
    }

    public static Object effectiveFactoryTier(Object formation, int paidTiers) {
        Mount m = mountOfFormation(formation);
        if (m == null || m.type != StructureType.FACTORY) return null;
        return instance.api.effectiveTier(paidTiers);
    }

    public static Set<ChunkPos> managedChunks(Object formation) {
        Mount m = mountOfFormation(formation);
        return m == null ? null : m.chunks;
    }

    public static Object energyUpgradeScreen(Object display) {
        Mount m = mountOf(display);
        return (m != null && m.type == StructureType.ENERGY_HUB) ? m.specialSlot : null;
    }

    public static Object energyController(Object display) {
        Mount m = mountOf(display);
        return (m != null && m.type == StructureType.ENERGY_HUB) ? m.primaryController : null;
    }

    public static List<?> towerAssemblies(Object display) {
        Mount m = mountOf(display);
        return (m != null && m.type == StructureType.IMMERSIVE_TOWER) ? m.patterns : null;
    }

    public static Object mysticLeftController(Object display) {
        Mount m = mountOf(display);
        return (m != null && m.type == StructureType.MYSTIC_PROJECTION) ? m.primaryController : null;
    }

    public static Container mysticSupplies(Object display) {
        Mount m = mountOf(display);
        if (m == null || m.type != StructureType.MYSTIC_PROJECTION || m.specialSlot == null) return null;
        return instance.api.projectionContainer(m.specialSlot);
    }

    public static List<?> mysticAssemblies(Object display) {
        Mount m = mountOf(display);
        return (m != null && m.type == StructureType.MYSTIC_PROJECTION) ? m.patterns : null;
    }

    public static Object mysticProjectionMetrics(Object display) {
        Mount m = mountOf(display);
        if (m == null || m.type != StructureType.MYSTIC_PROJECTION) return null;
        return instance.api.computeProjectionMetrics(m.specialSlot);
    }

    public static BlockEntity managedControllerForAssembly(Object assembly) {
        Mount m = mountOf(assembly);
        if (m == null) return null;
        Object host = switch (m.type) {
            case FACTORY -> instance.api.resolveActiveHost(m.controllers, instance.api.factoryGetMainNode, instance.api.factoryControllerClass);
            case REACTOR -> instance.api.resolveActiveHost(m.controllers, instance.api.reactorGetMainNode, instance.api.reactorControllerClass);
            default -> m.primaryController;
        };
        return host instanceof BlockEntity be ? be : m.primaryController;
    }
}
