package com.example.ae2hubprobe;

import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.api.networking.pathing.ControllerState;
import com.example.ae2lightoptimizer.block.ModBlocks;
import com.example.ae2lightoptimizer.hub.*;
import com.example.ae2lightoptimizer.hub.network.HubNetwork;
import com.google.gson.GsonBuilder;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Baselines with no internal controller: do not invent a main controller or free extra channels. */
final class HubExternalControllerProbe {
    static final BlockPos A=HubFunctionalProbe.H.below(8), B=A.below(8);
    static void setup(ServerLevel l){
        for(var a:new BlockPos[]{A,B}){
            for(int x=0;x<3;x++)for(int y=0;y<3;y++)for(int z=0;z<3;z++){
                int n=(x!=1?1:0)+(y!=1?1:0)+(z!=1?1:0);
                var b=n>=2?ModBlocks.HUB_FRAME.get():n==1?ModBlocks.HUB_GLASS.get():AEBlocks.DRIVE.block();
                l.setBlockAndUpdate(a.offset(x,y,z),b.defaultBlockState());
            }
            l.setBlockAndUpdate(a.offset(-1,1,1),AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
            l.setBlockAndUpdate(a.offset(3,1,1),AEBlocks.DRIVE.block().defaultBlockState());
            if(a.equals(B))l.setBlockAndUpdate(a.offset(1,3,1),AEBlocks.CONTROLLER.block().defaultBlockState());
        }
    }
    static void sample(ServerLevel l,Path dir){
        var data=new LinkedHashMap<String,Object>();boolean passed=true;
        try{
            for(var a:new BlockPos[]{A,B}){
                var h=Objects.requireNonNull(HubStructures.find(l,a));
                var d=((DriveBlockEntity)l.getBlockEntity(a.offset(1,1,1))).getMainNode().getNode();
                var out=((DriveBlockEntity)l.getBlockEntity(a.offset(3,1,1))).getMainNode().getNode();
                var g=out.getGrid();var path=g.getPathingService();
                boolean own=HubNetwork.isControllerOnline(l,h);
                var expected=a.equals(B)?ControllerState.CONTROLLER_ONLINE:ControllerState.NO_CONTROLLER;
                var rec=new LinkedHashMap<String,Object>();
                rec.put("grid_controller",path.getControllerState().name());rec.put("both_real_drives_active",d.isActive()&&out.isActive());
                rec.put("both_on_same_grid",d.getGrid()==g);rec.put("native_used",path.getUsedChannels());rec.put("hub_is_main",own);
                boolean local=!own && !path.isNetworkBooting() && g==d.getGrid() && d.isActive() && out.isActive() && path.getControllerState()==expected && path.getUsedChannels()==2;
                rec.put("passed",local);data.put(a.equals(B)?"external_native_controller":"ad_hoc_no_controller",rec);passed&=local;
            }
        }catch(Throwable t){passed=false;data.put("error",t.toString());}
        data.put("passed",passed);
        try{Files.writeString(dir.resolve("no-internal-controller.json"),new GsonBuilder().setPrettyPrinting().create().toJson(data));}
        catch(Exception e){throw new IllegalStateException("Cannot record controllerless baseline",e);}
    }
    private HubExternalControllerProbe(){}
}
