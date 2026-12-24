package com.example.ae2hubprobe;

import appeng.api.networking.IGridNode;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.blockentity.crafting.CraftingBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.api.networking.pathing.ControllerState;
import com.example.ae2lightoptimizer.block.ModBlocks;
import com.example.ae2lightoptimizer.hub.*;
import com.example.ae2lightoptimizer.hub.network.HubNetwork;
import com.example.ae2lightoptimizer.hub.crafting.HubCrafting;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import com.google.gson.*;

/** Observes actual ME grid objects, pathing, providers, CPU clusters and slots
 * from an isolated runtime client. A counter calculation alone is NOT a pass. */
public final class HubFunctionalProbe {
    static final BlockPos H=new BlockPos(56,207,8);
    private static final Map<String,Object> observations=new LinkedHashMap<>();
    static void setup(ServerLevel l){
        HubExternalControllerProbe.setup(l);
        var a=H;int n=5;
        for(int x=0;x<n;x++)for(int y=0;y<n;y++)for(int z=0;z<n;z++){
            int f=(x==0||x==n-1?1:0)+(y==0||y==n-1?1:0)+(z==0||z==n-1?1:0);
            var b=f>=2?ModBlocks.HUB_FRAME.get():f==1?ModBlocks.HUB_GLASS.get():ModBlocks.HUB_PLACEHOLDER.get();
            l.setBlockAndUpdate(a.offset(x,y,z),b.defaultBlockState());
        }
        l.setBlockAndUpdate(a.offset(1,1,1),AEBlocks.CONTROLLER.block().defaultBlockState());
        l.setBlockAndUpdate(a.offset(1,2,1),AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
        l.setBlockAndUpdate(a.offset(1,1,3),AEBlocks.CRAFTING_STORAGE_1K.block().defaultBlockState());
        l.setBlockAndUpdate(a.offset(3,2,3),AEBlocks.CRAFTING_ACCELERATOR.block().defaultBlockState());
        l.setBlockAndUpdate(a.offset(3,1,1),AEBlocks.PATTERN_PROVIDER.block().defaultBlockState());
        l.setBlockAndUpdate(a.offset(1,3,3),AEBlocks.PATTERN_PROVIDER.block().defaultBlockState());
        l.setBlockAndUpdate(a.offset(2,2,2),AEBlocks.MOLECULAR_ASSEMBLER.block().defaultBlockState());
        l.setBlockAndUpdate(a.offset(-1,2,2),AEBlocks.DRIVE.block().defaultBlockState());
        l.setBlockAndUpdate(a.offset(5,2,2),AEBlocks.DRIVE.block().defaultBlockState());
    }
    static void sample(ServerLevel l,Path dir){
        HubExternalControllerProbe.sample(l,dir);
        try{
            var a=H;var h=HubStructures.find(l,a);observations.put("formed",h!=null);
            var west=((DriveBlockEntity)l.getBlockEntity(a.offset(-1,2,2))).getMainNode().getNode();
            var east=((DriveBlockEntity)l.getBlockEntity(a.offset(5,2,2))).getMainNode().getNode();
            var service=west.getGrid().getPathingService(); var pool=HubNetwork.source(west.getGrid());
            observations.put("opposite_external_sockets_same_grid",west.getGrid()==east.getGrid());
            observations.put("opposite_external_drives_online",west.isActive()&&east.isActive());
            observations.put("controller_online",service.getControllerState()==ControllerState.CONTROLLER_ONLINE);
            observations.put("native_service_used_channels",service.getUsedChannels());
            observations.put("shared_pool_capacity",pool==null?-1:pool.capacity(west.getGrid()));
            observations.put("trunk_carried_channels_including_downstream",pool==null?-1:pool.demand().getUsedChannels());
            var shell=l.getBlockEntity(a); int slots=HubCrafting.patternPort(shell).size();observations.put("aggregate_pattern_slots",slots);
            var cpus=west.getGrid().getCraftingService().getCpus();observations.put("native_cpu_count",cpus.size());
            var src=(CraftingBlockEntity)l.getBlockEntity(a.offset(1,1,3));
            var cop=(CraftingBlockEntity)l.getBlockEntity(a.offset(3,2,3));
            observations.put("nonadjacent_members_same_native_cluster",src.getCluster()!=null && src.getCluster()==cop.getCluster());
            boolean cpu=cpus.size()==1 && cpus.iterator().next().getAvailableStorage()>=1024 && cpus.iterator().next().getCoProcessors()>=1;
            observations.put("cpu_counts_storage_and_accelerator",cpu);
            boolean passed=h!=null && west.getGrid()==east.getGrid() && west.isActive() && east.isActive() && pool!=null
                && pool.capacity(west.getGrid())==192 && service.getUsedChannels()==3 && service.getControllerState()==ControllerState.CONTROLLER_ONLINE
                && src.getCluster()!=null && src.getCluster()==cop.getCluster() && cpu && slots==18;
            observations.put("passed",passed);
        }catch(Throwable t){observations.put("error",t.toString());observations.put("passed",false);}
        try{Files.createDirectories(dir);Files.writeString(dir.resolve("native-grid-cpu-pattern.json"),new GsonBuilder().setPrettyPrinting().create().toJson(observations));}
        catch(Exception e){e.printStackTrace();}
    }
    private HubFunctionalProbe(){}
}
