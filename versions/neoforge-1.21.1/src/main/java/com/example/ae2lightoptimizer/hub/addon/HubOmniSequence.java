package com.example.ae2lightoptimizer.hub.addon;

import com.example.ae2lightoptimizer.hub.HubStructure;
import com.example.ae2lightoptimizer.hub.HubStructures;
import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.IdentityHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.ModList;
import org.slf4j.LoggerFactory;

/** Resolves functional components in one simulated hub through the addon's native services. */
public final class HubOmniSequence {
    private static final String MOD = "molecularmanipulator";
    private static final String WELL = "matter_fabrication_";
    private static final Set<String> REQUIRED = Set.of(WELL + "core", WELL + "stabilizer", WELL + "coil");
    private static final Set<String> SERVICES = Set.of(WELL + "item_input", WELL + "item_output",
            WELL + "fluid_input", WELL + "fluid_output", WELL + "pattern_assembly");
    private static final Set<String> SINGLETON_SERVICES = Set.of(WELL + "item_input", WELL + "item_output",
            WELL + "fluid_input", WELL + "fluid_output");
    private static final Set<String> COMPONENTS = Set.of(
            "infinite_crafting_storage", "infinite_parallel_matrix", "universal_pattern_matrix",
            "computation_data_entangler", "computation_energy_stabilizer", "computation_output_node",
            "computation_crystal_pylon", "molecular_center_core", "star_computation_observation_port",
            "reference_star_position_anchor", "event_horizon_flux_pillar", "event_horizon_stabilizer",
            "event_horizon_lens");

    private static final String COMPUTATION = "omni_computation_controller";
    private static final Set<String> COMPUTATION_CORES = Set.of("infinite_crafting_storage", "infinite_parallel_matrix",
            "universal_pattern_matrix", "computation_data_entangler", "computation_energy_stabilizer",
            "computation_output_node", "computation_crystal_pylon");

    private static final String MOLECULAR = "molecular_center_controller";
    private static final String MOLECULAR_CRYSTAL = "molecular_center_coil";
    private static final Set<String> MOLECULAR_COMPONENTS = Set.of(MOLECULAR_CRYSTAL,
            "molecular_center_core", "molecular_center_stabilizer");
    private static final Comparator<BlockPos> SHARD_ORDER = Comparator.<BlockPos>comparingInt(BlockPos::getY)
            .thenComparingInt(BlockPos::getX).thenComparingInt(BlockPos::getZ);

    private static Api api;
    private static MolecularApi molecularApi;
    private static ComputationApi computationApi;
    private static final IdentityHashMap<HubStructure, Well> wells = new IdentityHashMap<>();

    public static void register() {
        if (!ModList.get().isLoaded(MOD)) return;
        HubOmniExtras.register();
        try {
            api = Api.load();
            HubStructures.acceptAdditional((level, pos, entity) -> {
                if (!com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.hubBypass().allows(MOD)) return false;
                String role = role(level, pos);
                return COMPONENTS.contains(role) || REQUIRED.contains(role)
                        || SERVICES.contains(role) && entity != null;
            });
            HubStructures.listen(new HubStructures.Listener() {
                @Override
                public void removed(ServerLevel level, HubStructure hub, boolean unloading) {
                    wells.remove(hub);
                }
            });
        } catch (ReflectiveOperationException | LinkageError incompatible) {
            LoggerFactory.getLogger(HubOmniSequence.class).warn("OmniSequence fabrication API unavailable", incompatible);
        }
        try {
            computationApi = ComputationApi.load();
        } catch (ReflectiveOperationException | LinkageError incompatible) {
            LoggerFactory.getLogger(HubOmniSequence.class).warn("OmniSequence computation API unavailable", incompatible);
        }
        try {
            molecularApi = MolecularApi.load();
            HubStructures.acceptAdditional((level, pos, entity) ->
                    com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.hubBypass().allows(MOD)
                            && MOLECULAR_COMPONENTS.contains(role(level, pos)));
        } catch (ReflectiveOperationException | LinkageError incompatible) {
            LoggerFactory.getLogger(HubOmniSequence.class).warn("OmniSequence molecular crystal API unavailable", incompatible);
        }
    }

    static String role(Level level, BlockPos pos) {
        var id = BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock());
        return MOD.equals(id.getNamespace()) ? id.getPath() : "";
    }

    public static boolean inHub(BlockEntity block) {
        if (!com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.hubBypass().allows(MOD)) return false;
        if (!(block.getLevel() instanceof ServerLevel level) || block.isRemoved()) return false;
        var pos = block.getBlockPos();
        var hub = HubStructures.find(level, pos);
        return hub != null && hub.contains(pos)
                && !(level.getBlockState(pos).getBlock() instanceof com.example.ae2lightoptimizer.hub.HubBlock)
                && level.getBlockEntity(pos) == block;
    }

    public static boolean ownsBlueprint(BlockEntity controller) {
        if (!inHub(controller)) return false;
        var role = role(controller.getLevel(), controller.getBlockPos());
        return api != null && role.equals(WELL + "controller") || computationApi != null && role.equals(COMPUTATION)
                || molecularApi != null && role.equals(MOLECULAR) || HubOmniExtras.ownsBlueprint(controller);
    }

    public static boolean hasComputationController(Level world, BlockPos pos) {
        if (computationApi == null || !(world instanceof ServerLevel level)) return false;
        var owner = level.hasChunkAt(pos) ? level.getBlockEntity(pos) : null;
        return owner != null && ownsBlueprint(owner) && role(level, pos).equals(COMPUTATION);
    }

    public static Object inspectComputation(Level world, BlockPos pos) {
        if (!hasComputationController(world, pos)) return null;
        var level = (ServerLevel) world;
        var hub = HubStructures.find(level, pos);
        int owners = HubOmniExtras.positions(level, hub, COMPUTATION).size();
        int found = 0;
        for (String coreRole : COMPUTATION_CORES) {
            if (!HubOmniExtras.positions(level, hub, coreRole).isEmpty()) found++;
        }
        int missing = COMPUTATION_CORES.size() - found;
        int conflicts = Math.max(0, owners - 1);
        int total = COMPUTATION_CORES.size() + 1;
        boolean formed = missing == 0 && conflicts == 0;
        return create(computationApi.inspection, total, total - Math.min(total, missing + conflicts),
                missing, conflicts, formed, formed ? computationApi.current : computationApi.incomplete);
    }

    public static boolean molecularMounted(BlockEntity owner) {
        return molecularApi != null && inHub(owner) && role(owner.getLevel(), owner.getBlockPos()).equals(MOLECULAR);
    }

    public static Object molecularLayout(Level world, BlockPos pos) {
        if (!com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.hubBypass().allows(MOD)) return null;
        if (molecularApi == null || !(world instanceof ServerLevel level)) return null;
        var hub = HubStructures.find(level, pos);
        if (hub == null || !role(level, pos).equals(MOLECULAR)) return null;
        var owner = level.getBlockEntity(pos);
        return owner != null && molecularPositions(owner) != null ? molecularApi.current : molecularApi.incomplete;
    }

    public static BlockPos[] molecularPositions(BlockEntity owner) {
        if (!molecularMounted(owner)) return null;
        var level = (ServerLevel) owner.getLevel();
        var hub = HubStructures.find(level, owner.getBlockPos());
        if (HubOmniExtras.positions(level, hub, MOLECULAR).size() != 1) return null;
        for (var role : MOLECULAR_COMPONENTS) {
            if (HubOmniExtras.positions(level, hub, role).isEmpty()) return null;
        }
        var crystals = HubOmniExtras.positions(level, hub, MOLECULAR_CRYSTAL);
        if (crystals.size() != molecularApi.nativeParts.size()) return null;
        var positions = new ArrayList<BlockPos>();
        for (var pos : crystals) {
            if (!molecularApi.crystal.isInstance(level.getBlockEntity(pos))) return null;
            positions.add(pos);
        }
        positions.sort(SHARD_ORDER);
        return positions.toArray(BlockPos[]::new);
    }

    public static BlockEntity molecularCrystal(BlockEntity owner, Object nativePart) {
        var positions = molecularPositions(owner);
        if (positions == null) return null;
        int index = molecularApi.nativeParts.indexOf(nativePart);
        return index >= 0 ? owner.getLevel().getBlockEntity(positions[index]) : null;
    }

    private static Well stations(ServerLevel level, HubStructure hub) {
        return wells.computeIfAbsent(hub, ignored -> {
            var owners = new ArrayList<BlockPos>();
            var services = new ArrayList<BlockPos>();
            var found = new HashSet<String>();
            var usedPorts = new HashSet<String>();
            int conflicts = 0;
            for (var pos : hub.members()) {
                String role = role(level, pos);
                if (role.equals(WELL + "controller")) owners.add(pos);
                if (REQUIRED.contains(role)) found.add(role);
                if (!SERVICES.contains(role) || level.getBlockEntity(pos) == null) continue;
                services.add(pos);
                if (SINGLETON_SERVICES.contains(role) && !usedPorts.add(role)) conflicts++;
            }
            return new Well(owners.size() == 1 ? owners.getFirst() : null, List.copyOf(services),
                    REQUIRED.size() - found.size(), conflicts + Math.max(0, owners.size() - 1));
        });
    }

    public static Object inspect(Level world, List<BlockPos> nativePositions) {
        if (!com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.hubBypass().allows(MOD)) return null;
        if (api == null || !(world instanceof ServerLevel level) || nativePositions.size() <= api.controllerIndex) return null;
        var pos = nativePositions.get(api.controllerIndex);
        var hub = HubStructures.find(level, pos);
        if (hub == null || !hub.contains(pos)
                || level.getBlockState(pos).getBlock() instanceof com.example.ae2lightoptimizer.hub.HubBlock
                || !role(level, pos).equals(WELL + "controller")) return null;
        var well = stations(level, hub);
        int total = REQUIRED.size() + 1;
        int defeated = Math.min(total, well.missing + well.conflicts);
        return create(api.inspection, total, total - defeated, well.missing, well.conflicts);
    }

    public static BlockEntity controller(BlockEntity service) {
        if (api == null || !inHub(service)) return null;
        var level = (ServerLevel) service.getLevel();
        var well = stations(level, HubStructures.find(level, service.getBlockPos()));
        if (well.owner == null || well.missing != 0 || well.conflicts != 0
                || !well.services.contains(service.getBlockPos()) || !SERVICES.contains(role(level, service.getBlockPos()))) return null;
        var owner = level.getBlockEntity(well.owner);
        if (owner == null || owner.isRemoved() || !role(level, well.owner).equals(WELL + "controller")) return null;
        try {
            return Boolean.TRUE.equals(api.formed.invoke(owner)) ? owner : null;
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("OmniSequence controller status unavailable", error);
        }
    }

    public static List<?> serviceBays(BlockEntity owner) {
        var level = (ServerLevel) owner.getLevel();
        var well = stations(level, HubStructures.find(level, owner.getBlockPos()));
        if (!owner.getBlockPos().equals(well.owner) || well.missing != 0 || well.conflicts != 0) return List.of();
        var facing = owner.getBlockState().getValue(HorizontalDirectionalBlock.FACING);
        var right = facing.getClockWise();
        var back = facing.getOpposite();
        return well.services.stream().map(pos -> {
            var delta = pos.subtract(owner.getBlockPos());
            return create(api.part, project(delta, right), delta.getY() + api.controllerY,
                    project(delta, back) + api.controllerZ, api.casing);
        }).toList();
    }

    private static int project(BlockPos delta, Direction axis) {
        return delta.getX() * axis.getStepX() + delta.getZ() * axis.getStepZ();
    }

    private static Object create(Constructor<?> factory, Object... args) {
        try {
            return factory.newInstance(args);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("OmniSequence native structure record unavailable", error);
        }
    }

    private record Well(BlockPos owner, List<BlockPos> services, int missing, int conflicts) {}

    private record MolecularApi(Object current, Object incomplete, Class<?> crystal, List<?> nativeParts) {
        static MolecularApi load() throws ReflectiveOperationException {
            var layout = Api.type("MolecularCenterStructure$StructureLayout");
            var shards = Api.type("MolecularCenterPatternShards");
            var parts = List.copyOf((List<?>) shards.getMethod("crystals").invoke(null));
            if (parts.isEmpty() || parts.size() != shards.getField("CRYSTAL_COUNT").getInt(null)) {
                throw new NoSuchMethodException("Unknown molecular crystal slot contract");
            }
            return new MolecularApi(layout.getField("CURRENT").get(null), layout.getField("INCOMPLETE").get(null),
                    Api.type("MolecularCenterCrystalBlockEntity"), parts);
        }
    }

    private record ComputationApi(Constructor<?> inspection, Object current, Object incomplete) {
        static ComputationApi load() throws ReflectiveOperationException {
            var layout = Api.type("OmniComputationStructure$StructureLayout");
            var inspection = Api.type("OmniComputationStructure$Inspection");
            return new ComputationApi(inspection.getConstructor(int.class, int.class, int.class, int.class, boolean.class, layout),
                    layout.getField("CURRENT").get(null), layout.getField("INCOMPLETE").get(null));
        }
    }

    private record Api(Constructor<?> inspection, Constructor<?> part, Object casing,
                       int controllerIndex, int controllerY, int controllerZ, java.lang.reflect.Method formed) {
        static Api load() throws ReflectiveOperationException {
            var structure = type("MatterFabricationStructure");
            var part = type("MatterFabricationStructure$Part");
            var partType = type("MatterFabricationStructure$PartType");
            var inspection = type("MatterFabricationStructure$Inspection");
            var parts = (List<?>) structure.getMethod("parts").invoke(null);
            var isController = structure.getMethod("isController", part);
            int controllerIndex = -1;
            for (int i = 0; i < parts.size(); i++) {
                if (Boolean.TRUE.equals(isController.invoke(null, parts.get(i)))) {
                    if (controllerIndex >= 0) throw new NoSuchMethodException("Non-unique fabrication controller");
                    controllerIndex = i;
                }
            }
            if (controllerIndex < 0) throw new NoSuchMethodException("No fabrication controller");
            return new Api(inspection.getConstructor(int.class, int.class, int.class, int.class),
                    part.getConstructor(int.class, int.class, int.class, partType), partType.getField("CASING").get(null),
                    controllerIndex, structure.getField("CONTROLLER_Y").getInt(null), structure.getField("CONTROLLER_Z").getInt(null),
                    type("MatterFabricationBlockEntity").getMethod("isStructureFormed"));
        }

        private static Class<?> type(String name) throws ClassNotFoundException {
            return Class.forName("com.atir.molecularmanipulator.blockentity." + name, false, HubOmniSequence.class.getClassLoader());
        }
    }
}
