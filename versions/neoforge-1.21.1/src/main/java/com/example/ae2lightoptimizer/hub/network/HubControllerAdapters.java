package com.example.ae2lightoptimizer.hub.network;
import appeng.api.networking.*;
import appeng.api.networking.pathing.ChannelMode;
import appeng.blockentity.networking.ControllerBlockEntity;
import java.lang.reflect.Method;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Narrow optional ABI. Read the addon's live configuration; never equate wireless throughput to generated channels. */
public final class HubControllerAdapters {
    private HubControllerAdapters(){}

    private static final java.util.concurrent.ConcurrentHashMap<net.minecraft.world.level.block.Block, String> BLOCK_IDS =
            new java.util.concurrent.ConcurrentHashMap<>();

    private static String id(Object o){
        if(!(o instanceof BlockEntity be)) return "";
        return BLOCK_IDS.computeIfAbsent(be.getBlockState().getBlock(),
                block -> BuiltInRegistries.BLOCK.getKey(block).toString());
    }
    private record Api(Method config,Method wireless){}
    private static final ClassValue<Api> API=new ClassValue<>(){
        protected Api computeValue(Class<?> t){
            Method c=null,w=null;
            try{c=Class.forName("com.moakiee.ae2lt.config.AE2LTCommonConfig",false,t.getClassLoader())
                    .getMethod("overloadedControllerChannelsPerController");}catch(ReflectiveOperationException|LinkageError absent){}
            for(String name:new String[]{"getConnectionChannelCapacity","getWirelessChannelCap"}) {
                try{w=t.getMethod(name,ChannelMode.class);break;}catch(ReflectiveOperationException|LinkageError absent){}
            }
            return new Api(c,w);
        }
    };
    private static final String GRAVITY_CONTROLLER = "ae2_gvt:quantum_controller";
    private static final ClassValue<java.util.Optional<Method>> GRAVITY_SLAVE = new ClassValue<>() {
        @Override
        protected java.util.Optional<Method> computeValue(Class<?> type) {
            try {
                return java.util.Optional.of(type.getMethod("isSlave"));
            } catch (ReflectiveOperationException | LinkageError unavailable) {
                return java.util.Optional.empty();
            }
        }
    };

    private static Boolean gravitySlave(Object owner) {
        if (!(owner instanceof ControllerBlockEntity) || !id(owner).equals(GRAVITY_CONTROLLER)) return null;
        try {
            var method = GRAVITY_SLAVE.get(owner.getClass()).orElse(null);
            return method == null ? null : (Boolean) method.invoke(owner);
        } catch (ReflectiveOperationException | LinkageError unavailable) {
            return null;
        }
    }

    // A linked remote slave carries the pool's channels but never creates another source.
    static boolean linkedGravitySlave(ControllerBlockEntity controller, HubNetwork.Pool pool) {
        if (!Boolean.TRUE.equals(gravitySlave(controller))) return false;
        var node = controller.getMainNode().getNode();
        if (node == null) return false;
        for (var edge : node.getConnections()) {
            if (edge.isInWorld()) continue;
            var other = edge.getOtherSide(node);
            if (HubNetwork.memberPool(other) == pool && Boolean.FALSE.equals(gravitySlave(other.getOwner()))) {
                return true;
            }
        }
        return false;
    }

    public static int gravityRelayCapacity(IGrid grid, IGridNode node) {
        if (grid == null || !(node.getOwner() instanceof ControllerBlockEntity controller)
                || gravitySlave(controller) == null) return -1;
        var pool = HubNetwork.source(grid);
        if (pool == null) return -1;
        if (HubNetwork.memberPool(node) == pool) return pool.capacity(grid);
        if (!linkedGravitySlave(controller, pool)) return -1;
        var mode = grid.getPathingService().getChannelMode();
        return mode == ChannelMode.INFINITE ? Integer.MAX_VALUE : 32 * mode.getCableCapacityFactor();
    }

    public static long units(BlockEntity be){
        if(!(be instanceof ControllerBlockEntity))return -1;
        return switch(id(be)){
            case "ae2:controller" ->
                    com.example.ae2lightoptimizer.controller.LoopControllerChannels.CONTROLLER_CAPACITY;
            case "ae2lpt:loop_me_controller" ->
                    com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.channels().loopControllerBaseChannels();
            case GRAVITY_CONTROLLER -> Boolean.FALSE.equals(gravitySlave(be)) ? 192L : -1L;
            case "ae2lt:overloaded_controller","ae2lt:wireless_overloaded_controller","ae2lt:advanced_wireless_overloaded_controller"->{
                try{var m=API.get(be.getClass()).config;var value=m==null?null:m.invoke(null);
                    yield value instanceof Number n ? Math.max(0,n.intValue()) : -1;}
                catch(ReflectiveOperationException|LinkageError unavailable){yield -1;}// unknown ABI is not a controller source, even in INFINITE mode
            }
            default->-1;
        };
    }
    static boolean wireless(Object o){
        return o instanceof ControllerBlockEntity && switch(id(o)){
            case "ae2lt:wireless_overloaded_controller","ae2lt:advanced_wireless_overloaded_controller"->true;
            default->false;
        };
    }
    /** -1 means not a wireless-controller to receiver link (never count the internal trunk as wireless). */
    public static int edgeLimit(IGridConnection connection,ChannelMode mode){
        if(connection.isInWorld() || mode==ChannelMode.INFINITE)return -1;
        var a=connection.a().getOwner();var b=connection.b().getOwner();
        var w=wireless(a)?a:wireless(b)?b:null;
        if(w==null || !id(w==a?b:a).equals("ae2lt:wireless_receiver"))return -1;
        try{var m=API.get(w.getClass()).wireless;var value=m==null?null:m.invoke(w,mode);
            return value instanceof Number n ? Math.max(0,n.intValue()) : 0;}
        catch(ReflectiveOperationException|LinkageError unavailable){return 0;}
    }
}