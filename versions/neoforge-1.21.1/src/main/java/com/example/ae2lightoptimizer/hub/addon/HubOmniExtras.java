package com.example.ae2lightoptimizer.hub.addon;

import com.example.ae2lightoptimizer.hub.HubStructure;
import com.example.ae2lightoptimizer.hub.HubStructures;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import org.slf4j.LoggerFactory;

/** Adapts fixed native geometry checks to verified functional members of the loaded hub. */
public final class HubOmniExtras {
    private static final String PKG = "com.atir.molecularmanipulator.";
    private static final String STAR = "star_computation_engine_core";
    private static final String PORT = "star_computation_observation_port";
    private static final String PLINTH = "star_orrery_engraved_plinth";
    private static final String TRIM = "star_orrery_gilded_plinth";
    private static final List<String> ANCHORS = List.of("reference_star_position_anchor",
            "quantum_star_position_anchor", "terminal_star_position_anchor");
    private static final String SINGULARITY = "event_horizon_singularity_hub";
    private static final Map<String, String> SINGULARITY_PARTS = Map.of(
            "white_hole_resource_core", "CORE", "black_hole_capture_node", "COLLECTION_NODE",
            "event_horizon_flux_pillar", "CONDUIT", "event_horizon_stabilizer", "STABILIZER",
            "event_horizon_lens", "GLASS", "singularity_crystal_tower", "SPIRE");
    private static final Map<HubStructure, Map<String, List<BlockPos>>> MEMBERS = new IdentityHashMap<>();
    private static StarApi star;
    private static SingularityApi singularity;

    static void register() {
        try {
            star = StarApi.load();
        } catch (ReflectiveOperationException | LinkageError error) {
            LoggerFactory.getLogger(HubOmniExtras.class).warn("OmniSequence star structure API unavailable", error);
        }
        try {
            singularity = SingularityApi.load();
        } catch (ReflectiveOperationException | LinkageError error) {
            LoggerFactory.getLogger(HubOmniExtras.class).warn("OmniSequence stationary singularity API unavailable", error);
        }
        HubStructures.acceptAdditional((level, pos, block) -> {
            if (!com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.hubBypass().allows("molecularmanipulator")) return false;
            var role = HubOmniSequence.role(level, pos);
            return star != null && (role.equals(PORT) || role.equals(PLINTH) || role.equals(TRIM) || ANCHORS.contains(role))
                    || singularity != null && SINGULARITY_PARTS.containsKey(role);
        });
        HubStructures.listen(new HubStructures.Listener() {
            @Override
            public void removed(ServerLevel level, HubStructure hub, boolean unloading) {
                var snapshot = MEMBERS.remove(hub);
                if (snapshot == null || unloading) return;
                for (var port : snapshot.getOrDefault(PORT, List.of())) {
                    if (level.hasChunkAt(port) && HubOmniSequence.role(level, port).equals(PORT)) setFormed(level, port, false);
                }
            }
        });
    }

    static List<BlockPos> positions(ServerLevel level, HubStructure hub, String role) {
        return MEMBERS.computeIfAbsent(hub, ignored -> {
            var groups = new HashMap<String, List<BlockPos>>();
            for (var pos : hub.members()) {
                var id = HubOmniSequence.role(level, pos);
                if (!id.isEmpty()) groups.computeIfAbsent(id, key -> new ArrayList<>()).add(pos);
            }
            return groups;
        }).getOrDefault(role, List.of());
    }

    private static HubStructure hub(BlockEntity owner, String role) {
        if (!HubOmniSequence.inHub(owner) || !HubOmniSequence.role(owner.getLevel(), owner.getBlockPos()).equals(role)) return null;
        return HubStructures.find((ServerLevel) owner.getLevel(), owner.getBlockPos());
    }

    public static boolean ownsBlueprint(BlockEntity owner) {
        return starMounted(owner) || stationary(owner);
    }

    public static boolean starMounted(BlockEntity owner) {
        return star != null && hub(owner, STAR) != null;
    }

    public static BiFunction<BlockPos, Object, Object> starBody(BlockEntity owner, boolean foundation,
            BiFunction<BlockPos, Object, Object> reader) {
        if (!starMounted(owner)) return reader;
        var level = (ServerLevel) owner.getLevel();
        var hub = hub(owner, STAR);
        boolean unique = positions(level, hub, STAR).size() == 1;
        boolean ready = unique && (foundation
                ? !positions(level, hub, PLINTH).isEmpty() && !positions(level, hub, TRIM).isEmpty()
                : positions(level, hub, PORT).size() >= 4);
        var probe = foundation ? star.foundationProbe : star.bodyProbe;
        return (pos, material) -> ready ? probe.match : probe.other;
    }

    public static BlockPos ringSlot(BlockEntity owner, int ring, int slot) {
        if (!starMounted(owner)) return null;
        var level = (ServerLevel) owner.getLevel();
        var hub = hub(owner, STAR);
        var blocks = positions(level, hub, ANCHORS.get(star.tiers[ring]));
        int index = slot + star.tierOffsets[ring];
        if (index >= blocks.size()) return null;
        var pos = blocks.get(index);
        return HubOmniSequence.role(level, pos).equals(ANCHORS.get(star.tiers[ring])) ? pos : null;
    }

    public static BiFunction<BlockPos, Integer, Object> starRingReader(BlockEntity owner,
            BiFunction<BlockPos, Integer, Object> reader) {
        if (!starMounted(owner)) return reader;
        var slots = new int[star.tiers.length];
        return (ignored, ring) -> {
            var pos = ringSlot(owner, ring, slots[ring]++);
            return pos == null ? star.ringProbe.other : reader.apply(pos, ring);
        };
    }

    public static void syncStar(BlockEntity owner) {
        var level = (ServerLevel) owner.getLevel();
        var hub = hub(owner, STAR);
        if (hub == null) return;
        boolean formed;
        try {
            formed = star.formation.getBoolean(owner);
        } catch (IllegalAccessException error) {
            throw new IllegalStateException(error);
        }
        setFormed(level, owner.getBlockPos(), formed);
        for (var port : positions(level, hub, PORT)) {
            if (HubOmniSequence.role(level, port).equals(PORT)) setFormed(level, port, formed);
        }
    }

    private static void setFormed(ServerLevel level, BlockPos pos, boolean value) {
        var state = level.getBlockState(pos);
        if (state.getBlock().getStateDefinition().getProperty("formed") instanceof BooleanProperty property
                && state.getValue(property) != value) {
            level.setBlock(pos, state.setValue(property, value), 2);
            level.invalidateCapabilities(pos);
        }
    }

    public static boolean isStarMember(Level level, BlockPos pos) {
        if (!com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.hubBypass().allows("molecularmanipulator")) return false;
        if (star == null || !(level instanceof ServerLevel world) || HubStructures.find(world, pos) == null) return false;
        var role = HubOmniSequence.role(level, pos);
        return role.equals(PORT) || ANCHORS.contains(role);
    }

    public static BlockEntity starOwner(Level level, BlockPos pos) {
        if (!com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.hubBypass().allows("molecularmanipulator")) return null;
        var server = (ServerLevel) level;
        var hub = HubStructures.find(server, pos);
        var owners = positions(server, hub, STAR);
        if (owners.size() != 1) return null;
        var owner = server.getBlockEntity(owners.getFirst());
        if (owner == null || !starMounted(owner) || !Boolean.TRUE.equals(invoke(star.formed, owner))) return null;
        return HubOmniSequence.role(level, pos).equals(PORT) || Boolean.TRUE.equals(invoke(star.owns, owner, pos)) ? owner : null;
    }

    public static boolean stationary(BlockEntity owner) {
        if (singularity == null || hub(owner, SINGULARITY) == null) return false;
        var motion = invoke(singularity.motionAccessor, owner);
        return "IDLE".equals(((Enum<?>) invoke(singularity.operation, owner)).name())
                && !Boolean.TRUE.equals(invoke(singularity.embedding, owner))
                && !Boolean.TRUE.equals(invoke(singularity.hasBodies, motion))
                && !Boolean.TRUE.equals(invoke(singularity.hasPortable, motion));
    }

    public static boolean stationaryMotion(Object motion) {
        if (singularity == null) return false;
        try {
            return singularity.motionOwner.get(motion) instanceof BlockEntity owner && stationary(owner);
        } catch (IllegalAccessException error) {
            throw new IllegalStateException(error);
        }
    }

    public static Object singularityInspection(Level world, BlockPos pos, int version) {
        if (!com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.hubBypass().allows("molecularmanipulator")) return null;
        if (singularity == null || !(world instanceof ServerLevel level)) return null;
        var hub = HubStructures.find(level, pos);
        if (hub == null || version != singularity.version || !HubOmniSequence.role(world, pos).equals(SINGULARITY)) return null;
        var owner = level.getBlockEntity(pos);
        if (owner == null || !stationary(owner)) return null;
        int conflicts = positions(level, hub, SINGULARITY).size() - 1;
        int correct = 1;
        int missing = 0;
        var needed = new HashMap<Object, Integer>();
        for (var entry : SINGULARITY_PARTS.entrySet()) {
            int required = entry.getValue().equals("COLLECTION_NODE") ? 8 : 1;
            int available = Math.min(required, positions(level, hub, entry.getKey()).size());
            int lack = required - available;
            correct += available;
            missing += lack;
            if (lack > 0) needed.put(singularity.parts.get(entry.getValue()), lack);
        }
        return create(singularity.inspection, correct, missing, conflicts, 0, Map.copyOf(needed),
                missing + conflicts == 0 ? null : pos);
    }

    private static Class<?> type(String name) throws ClassNotFoundException {
        return Class.forName(PKG + name, false, HubOmniExtras.class.getClassLoader());
    }

    private static Object invoke(Method method, Object target, Object... args) {
        try {
            return method.invoke(target, args);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException(error);
        }
    }

    private static Object create(Constructor<?> constructor, Object... args) {
        try {
            return constructor.newInstance(args);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException(error);
        }
    }

    private record Probes(Object match, Object other) {
        static Probes load(String path) throws ReflectiveOperationException {
            var reader = type(path + "$Probe");
            return new Probes(reader.getField("MATCH").get(null), reader.getField("OTHER").get(null));
        }
    }

    private record StarApi(Probes bodyProbe, Probes foundationProbe, Probes ringProbe,
                           int[] tiers, int[] tierOffsets, Method formed, Method owns, Field formation) {
        static StarApi load() throws ReflectiveOperationException {
            var rings = type("blockentity.StarOrreryRings");
            var engine = type("blockentity.StarComputationEngineCoreBlockEntity");
            int count = rings.getField("RINGS").getInt(null);
            var tiers = new int[count];
            var offsets = new int[count];
            var used = new int[ANCHORS.size()];
            var tierOf = rings.getMethod("tierOf", int.class);
            var slotCount = rings.getMethod("slotCount", int.class);
            for (int i = 0; i < count; i++) {
                var tier = (int) tierOf.invoke(null, i);
                if (tier < 0 || tier >= used.length) throw new NoSuchMethodException("Unknown star anchor tier");
                tiers[i] = tier;
                offsets[i] = used[tier];
                used[tier] += (int) slotCount.invoke(null, i);
            }
            var formed = engine.getDeclaredField("formed");
            formed.setAccessible(true);
            return new StarApi(Probes.load("starcomputation.StarOrreryCoreStructure"),
                    Probes.load("starcomputation.StarOrreryFoundation"), Probes.load("blockentity.StarOrreryRings"),
                    tiers, offsets, engine.getMethod("isFormed"), engine.getMethod("isStarOrreryMember", BlockPos.class), formed);
        }
    }

    private record SingularityApi(Constructor<?> inspection, Map<String, Object> parts, int version,
                                  Method motionAccessor, Method operation, Method embedding, Method hasBodies,
                                  Method hasPortable, Field motionOwner) {
        static SingularityApi load() throws ReflectiveOperationException {
            var structure = type("blockentity.SingularityStructure");
            var inspection = type("blockentity.SingularityStructure$Inspection");
            var part = type("blockentity.SingularityStructure$Type");
            var machine = type("blockentity.SingularityBlockEntity");
            var motion = type("blockentity.SingularityMotionState");
            var types = new HashMap<String, Object>();
            for (String name : SINGULARITY_PARTS.values()) types.put(name, part.getField(name).get(null));
            var owner = motion.getDeclaredField("machine");
            owner.setAccessible(true);
            return new SingularityApi(inspection.getConstructor(int.class, int.class, int.class, int.class, Map.class, BlockPos.class),
                    Map.copyOf(types), structure.getField("VERSION").getInt(null), machine.getMethod("motion"),
                    machine.getMethod("operation"), machine.getMethod("embedRequested"), motion.getMethod("hasBodies"),
                    motion.getMethod("hasPortable"), owner);
        }
    }

    private HubOmniExtras() {}
}
