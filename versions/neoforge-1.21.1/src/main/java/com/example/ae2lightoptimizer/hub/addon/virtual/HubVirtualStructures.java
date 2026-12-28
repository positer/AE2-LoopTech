package com.example.ae2lightoptimizer.hub.addon.virtual;

import com.example.ae2lightoptimizer.hub.HubStructure;
import com.example.ae2lightoptimizer.hub.HubStructures;
import com.example.ae2lightoptimizer.hub.addon.virtual.VirtualLayout.Kind;
import com.example.ae2lightoptimizer.hub.addon.virtual.VirtualLayout.Part;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.neoforged.fml.ModList;
import org.slf4j.LoggerFactory;

/** The shell substitutes only for the fixed blueprint. AE2VE still ticks the real entities. */
public final class HubVirtualStructures implements HubStructures.Listener {
    private static HubVirtualStructures instance;
    private final VirtualApi api;
    private final Map<HubStructure, List<Mount>> leases = new IdentityHashMap<>();
    private final Map<BlockEntity, Mount> controls = new IdentityHashMap<>();
    private final Map<BlockEntity, Mount> ports = new IdentityHashMap<>();
    private final Set<Object> builders = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Map<ServerLevel, Map<BlockPos, Mount>> sockets = new IdentityHashMap<>();

    private HubVirtualStructures(VirtualApi api) { this.api = api; }

    public static void register() {
        if (instance != null || !ModList.get().isLoaded("ae2ve")) return;
        try {
            var adapter = new HubVirtualStructures(new VirtualApi());
            instance = adapter;
            HubStructures.acceptAdditional((level, pos, entity) -> {
                if (!com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.hubBypass().allows("ae2ve")) return false;
                Kind kind = kind(level.getBlockState(pos));
                return kind != null && (kind.panel() || entity != null);
            });
            HubStructures.listen(adapter);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException unsupported) {
            LoggerFactory.getLogger(HubVirtualStructures.class)
                    .warn("Unrecognized AE2VE multiblock API. Leaving native structures unchanged.", unsupported);
        }
    }

    private static Kind kind(BlockState state) {
        var id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return id.getNamespace().equals("ae2ve") ? Kind.of(id.getPath()) : null;
    }

    static final class Mount {
        final BlockEntity controller;
        final Kind type;
        final Set<ChunkPos> chunks;
        final Map<Kind, List<BlockEntity>> members = new EnumMap<>(Kind.class);
        final Map<BlockPos, Kind> panels = new LinkedHashMap<>();

        Mount(BlockEntity controller, Kind type, Set<ChunkPos> chunks) {
            this.controller = controller;
            this.type = type;
            this.chunks = chunks;
        }

        List<BlockEntity> get(Kind kind) { return members.getOrDefault(kind, List.of()); }

        void paint(ServerLevel level, boolean value) {
            setPanel(level, controller.getBlockPos(), type, value);
            panels.forEach((pos, role) -> setPanel(level, pos, role, value));
        }

        private static void setPanel(ServerLevel level, BlockPos pos, Kind role, boolean value) {
            if (!level.hasChunkAt(pos)) return;
            var state = level.getBlockState(pos);
            if (kind(state) == role && state.getBlock().getStateDefinition().getProperty("formed") instanceof BooleanProperty formed
                    && state.getValue(formed) != value) level.setBlock(pos, state.setValue(formed, value), 2);
        }
    }

    private static Set<ChunkPos> footprint(HubStructure hub) {
        var first = new ChunkPos(hub.anchor());
        var last = new ChunkPos(hub.max());
        var result = new HashSet<ChunkPos>();
        for (int x = first.x; x <= last.x; x++) for (int z = first.z; z <= last.z; z++) result.add(new ChunkPos(x, z));
        return Set.copyOf(result);
    }

    @Override public void formed(ServerLevel level, HubStructure hub) {
        if (!com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.hubBypass().allows("ae2ve")) return;
        var positions = new LinkedHashMap<Part, BlockPos>();
        for (var pos : hub.members()) {
            var role = kind(level.getBlockState(pos));
            if (role == null) continue;
            var be = level.getBlockEntity(pos);
            if (!role.panel() && (be == null || be.isRemoved() || !api.available(role, be, hub))) continue;
            var owner = api.owner(role, be);
            positions.put(new Part(role, pos.getX(), pos.getY(), pos.getZ(), owner), pos);
        }
        if (positions.isEmpty()) return;
        var chunks = footprint(hub);
        var mounts = new ArrayList<Mount>();
        for (var group : VirtualLayout.assign(List.copyOf(positions.keySet()), api.replacesTierOne())) {
            var entity = level.getBlockEntity(positions.get(group.controller()));
            var mount = new Mount(Objects.requireNonNull(entity), group.controller().kind(), chunks);
            for (Part p : group.parts()) {
                var pos = positions.get(p);
                if (p.kind().panel() || p.kind() == Kind.HATCH) mount.panels.put(pos, p.kind());
                if (!p.kind().panel()) {
                    var piece = Objects.requireNonNull(level.getBlockEntity(pos));
                    mount.members.computeIfAbsent(p.kind(), ignored -> new ArrayList<>()).add(piece);
                }
            }
            mount.members.replaceAll((role, list) -> List.copyOf(list));
            mounts.add(mount);
        }
        if (mounts.isEmpty()) return;
        // Register all reverse lookups before native callbacks can inspect a peer.
        mounts.sort(Comparator.comparing(m -> m.type == Kind.CELESTIAL));
        leases.put(hub, mounts);
        for (var m : mounts) {
            controls.put(m.controller, m);
            m.members.forEach((role, entries) -> {
                if (role != Kind.WEB) for (var part : entries) ports.put(part, m);
            });
            if (!m.panels.isEmpty()) {
                var index = sockets.computeIfAbsent(level, unused -> new HashMap<>());
                for (var pos : m.panels.keySet()) index.put(pos, m);
            }
            if (m.type == Kind.STELLAR) builders.add(api.builder(m.controller));
        }
        for (var m : mounts) api.apply(level, m, true, false);
    }

    @Override public void removed(ServerLevel level, HubStructure hub, boolean unloading) {
        var mounts = leases.remove(hub);
        if (mounts == null) return;
        var index = sockets.get(level);
        for (var m : mounts.reversed()) {
            controls.remove(m.controller);
            if (m.type == Kind.STELLAR) builders.remove(api.builder(m.controller));
            m.members.values().forEach(list -> list.forEach(b -> ports.remove(b, m)));
            if (index != null) m.panels.keySet().forEach(pos -> index.remove(pos, m));
        }
        if (index != null && index.isEmpty()) sockets.remove(level);
        for (var m : mounts.reversed()) api.apply(level, m, false, unloading);
    }

    private static Mount control(Object host) {
        if (instance == null || !(host instanceof BlockEntity be) || !(be.getLevel() instanceof ServerLevel) || be.isRemoved()) return null;
        return instance.controls.get(be);
    }

    public static boolean managed(Object host) { return control(host) != null; }

    public static Set<ChunkPos> chunks(Object host) {
        var m = control(host);
        return m == null ? null : m.chunks;
    }

    public static boolean builderManaged(Object builder) { return instance != null && instance.builders.contains(builder); }

    public static BlockPos innerWeb(Object host) {
        var m = control(host);
        if (m == null || m.type != Kind.CELESTIAL) return null;
        var webs = m.get(Kind.WEB);
        return webs.isEmpty() ? null : webs.getFirst().getBlockPos();
    }

    public static BlockPos center(Object host) {
        var m = control(host);
        return m == null ? null : m.controller.getBlockPos();
    }

    public static BlockEntity portOwner(Object part) {
        if (instance == null || !(part instanceof BlockEntity be) || !(be.getLevel() instanceof ServerLevel) || be.isRemoved()) return null;
        var m = instance.ports.get(be);
        return m != null && !m.controller.isRemoved() ? m.controller : null;
    }

    public static boolean celestial(BlockEntity host) {
        var m = control(host);
        return m != null && m.type == Kind.CELESTIAL;
    }

    public static List<BlockEntity> hatches(Object host) {
        var m = control(host);
        return m == null ? null : m.get(Kind.HATCH);
    }

    public static Boolean module(Object host, Object part) {
        var m = control(host);
        if (m == null) return null;
        if (!(part instanceof Enum<?> key)) return false;
        var level = (ServerLevel)m.controller.getLevel();
        for (var entry : m.panels.entrySet()) {
            if (entry.getValue().name().equals(key.name())) {
                return level.hasChunkAt(entry.getKey()) && kind(level.getBlockState(entry.getKey())) == entry.getValue();
            }
        }
        return false;
    }

    public static BlockEntity socketOwner(Level level, BlockPos pos, Object role) {
        if (instance == null || !(level instanceof ServerLevel server) || !(role instanceof Enum<?> key)) return null;
        var index = instance.sockets.get(server);
        var m = index == null ? null : index.get(pos);
        if (m == null || m.controller.isRemoved() || !server.hasChunkAt(pos)) return null;
        Kind expected = m.panels.get(pos);
        return expected != null && expected.name().equals(key.name()) && kind(level.getBlockState(pos)) == expected ? m.controller : null;
    }
}
