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
    public static long units(BlockEntity be){
        if(!(be instanceof ControllerBlockEntity))return -1;
        return switch(id(be)){
            case "ae2:controller" ->
                    com.example.ae2lightoptimizer.controller.LoopControllerChannels.CONTROLLER_CAPACITY;
            case "ae2lpt:loop_me_controller" ->
                    com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.channels().loopControllerBaseChannels();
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