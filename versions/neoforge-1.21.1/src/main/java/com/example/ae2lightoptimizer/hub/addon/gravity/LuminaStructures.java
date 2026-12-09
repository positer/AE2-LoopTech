package com.example.ae2lightoptimizer.hub.addon.gravity;

import com.example.ae2lightoptimizer.hub.HubStructure;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Optional Lumina 21.0.0.1 API. A temporary engine builds and validates the compact instance. */
final class LuminaStructures {
    private final Class<?> matcher = type("Matcher");
    private final Class<?> world = type("WorldView");
    private final Method match = type("Match").getMethod("of", String.class);
    private final Method role = type("Role").getMethod("of", String.class, matcher);
    private final Method field = type("RoleField").getMethod("builder", int.class, int.class, int.class);
    private final Method cell = type("RoleField$Builder").getMethod("set", int.class, int.class, int.class, type("Role"));
    private final Method anchor = type("RoleField$Builder").getMethod("anchor", int.class, int.class, int.class);
    private final Method buildField = type("RoleField$Builder").getMethod("build");
    private final Method shape = type("Shape").getMethod("fixed", type("RoleField"));
    private final Method definition = type("Definition").getMethod("builder", String.class, type("Shape"));
    private final Method transforms = type("Definition$Builder").getMethod("transforms", List.class);
    private final Method hatchKinds = type("Definition$Builder").getMethod("hatchKinds", String[].class);
    private final Method limit = type("Definition$Builder").getMethod("limit", String.class, int.class, int.class);
    private final Method buildDefinition = type("Definition$Builder").getMethod("build");
    private final Object identity = type("Transform").getField("IDENTITY").get(null);
    private final Constructor<?> engine = type("Engine").getConstructor(world, Map.class, Runnable.class);
    private final Method changed = type("Engine").getMethod("blockChanged", long.class, Object.class);
    private final Method tick = type("Engine").getMethod("tick");
    private final Method at = type("Engine").getMethod("at", long.class);
    private final Method formed = type("Instance").getMethod("isFormed");
    private final Method tryForm = type("Engine").getMethod("tryForm", long.class);

    LuminaStructures() throws ReflectiveOperationException {}

    Object form(ServerLevel level, HubStructure hub, BlockPos origin, String id, Map<BlockPos, String> cells) {
        var min = hub.anchor();
        var layout = call(field, null, hub.sizeX(), hub.sizeY(), hub.sizeZ());
        for (var entry : cells.entrySet()) {
            var pos = entry.getKey();
            var block = level.getBlockState(pos).getBlock();
            String kind = entry.getValue();
            Object accepted = call(match, null, kind);
            Object test = Proxy.newProxyInstance(matcher.getClassLoader(), new Class<?>[]{matcher},
                    (self, method, args) -> switch (method.getName()) {
                        case "test" -> args[0] instanceof net.minecraft.world.level.block.state.BlockState state
                                && state.is(block) ? accepted : null;
                        case "hashCode" -> System.identityHashCode(self);
                        case "equals" -> self == args[0];
                        case "toString" -> kind;
                        default -> throw new UnsupportedOperationException(method.getName());
                    });
            call(cell, layout, pos.getX() - min.getX(), pos.getY() - min.getY(), pos.getZ() - min.getZ(),
                    call(role, null, kind, test));
        }
        call(anchor, layout, origin.getX() - min.getX(), origin.getY() - min.getY(), origin.getZ() - min.getZ());
        var builder = call(definition, null, id, call(shape, null, call(buildField, layout)));
        call(transforms, builder, List.of(identity));
        if (!id.endsWith(":space_elevator")) {
            call(hatchKinds, builder, (Object) new String[]{"ae2_gvt:hub_port", "ae2_gvt:energy_port"});
            call(limit, builder, "ae2_gvt:hub_port", 1, Integer.MAX_VALUE);
        }
        var def = call(buildDefinition, builder);
        var view = Proxy.newProxyInstance(world.getClassLoader(), new Class<?>[]{world}, (self, method, args) ->
                switch (method.getName()) {
                    case "get" -> {
                        var pos = BlockPos.of((long) args[0]);
                        yield hub.contains(pos) && level.hasChunkAt(pos) ? level.getBlockState(pos) : null;
                    }
                    case "isLoaded" -> level.hasChunk((int) args[0], (int) args[1]);
                    case "exclusive" -> true;
                    default -> throw new UnsupportedOperationException(method.getName());
                });
        try {
            var session = engine.newInstance(view, Map.of(id, def), (Runnable) () -> {});
            long pos = origin.asLong();
            call(changed, session, pos, level.getBlockState(origin));
            call(tick, session);
            var instance = call(at, session, pos);
            if (instance != null && !formed(instance)) call(tryForm, session, pos);
            return instance != null && formed(instance) ? instance : null;
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Cannot create Gravity Tech multiblock " + id, failure);
        }
    }

    boolean formed(Object instance) {
        return (boolean) call(formed, instance);
    }

    private static Class<?> type(String name) throws ClassNotFoundException {
        return Class.forName("com.lumina.lmb.core." + name);
    }

    private static Object call(Method method, Object receiver, Object... args) {
        try {
            return method.invoke(receiver, args);
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Lumina multiblock API: " + method.getName(), failure);
        }
    }
}
