package com.example.ae2hubprobe;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.*;
import com.example.ae2lightoptimizer.block.ModBlocks;
import com.example.ae2lightoptimizer.hub.HubStructures;
import com.google.gson.GsonBuilder;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Isolated, intact 3^3 in a distant chunk. During the release window never call a method
 * that asks for a chunk or reads a block. Detect departure from simulation versus true eviction. */
final class HubChunkSleepFixture {
    static final boolean ON="1".equals(System.getenv("AE2LPT_QA_NO_SELFLOAD"));
    static final BlockPos A=new BlockPos(482,209,482),D=A.offset(1,1,1);
    static final Map<String,Object> result=new LinkedHashMap<>();
    static boolean forced,hadCharge,formed,paused,evicted,recovered;static int release=-1,reacquire=-1;
    static DriveBlockEntity first;
    static volatile boolean nativeUnload;
    static int distantAt=-1;
    static ServerLevel targetLevel;
    static void actualUnload(net.neoforged.neoforge.event.level.ChunkEvent.Unload event){
        if(event.getLevel()==targetLevel && event.getChunk().getPos().x()==30 && event.getChunk().getPos().z()==30)nativeUnload=true;
    }
    static void setup(ServerLevel l){if(!ON)return;
        targetLevel=l;net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(HubChunkSleepFixture::actualUnload);
        forced=l.setChunkForced(30,30,true);
        if(!forced)throw new IllegalStateException("Remote QA chunk already had a force ticket");
        l.getChunk(30,30);
        for(int x=0;x<3;x++)for(int y=0;y<3;y++)for(int z=0;z<3;z++){
            int f=(x==1?0:1)+(y==1?0:1)+(z==1?0:1);var b=f>=2?ModBlocks.HUB_FRAME.get():f==1?ModBlocks.HUB_GLASS.get():AEBlocks.DRIVE.block();
            l.setBlockAndUpdate(A.offset(x,y,z),b.defaultBlockState());
        }
        l.setBlockAndUpdate(A.offset(1,-1,1),AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
        first=(DriveBlockEntity)l.getBlockEntity(D);first.getInternalInventory().setItemDirect(0,AEItems.ITEM_CELL_1K.stack());
    }
    static void tick(ServerLevel l,int t){if(!ON)return;
        if(release<0){
            if(t<65||HubStructures.find(l,A)==null||!first.getMainNode().isActive())return;
            formed=true;hadCharge=true;release=t;forced=false;result.put("force_release_changed",l.setChunkForced(30,30,false));return;
        }
        if(reacquire<0){
            boolean ticking=l.getChunkSource().isPositionTicking(30L|(30L<<32));
            if(!ticking&&HubStructures.find(l,A)==null)paused=true;
            if(paused&&!l.hasChunkAt(A)){
                if(distantAt<0){distantAt=t;result.put("full_unavailable_at",t);}
                if(!nativeUnload || t<distantAt+150)return;
                if(!evicted){evicted=true;result.put("evicted_at",t);result.put("old_be_removed_after_unload",first.isRemoved());return;}
                reacquire=t;forced=l.setChunkForced(30,30,true);result.put("force_reacquired",forced);
                result.put("reacquired_at",t);l.getChunk(30,30);
            }
            return;
        }
        if(!recovered && t>reacquire+5){
            result.put("actual_native_unload_event",nativeUnload);
            boolean indexed=HubStructures.find(l,A)!=null;
            result.put("restored_structure_index",indexed);
            if(!(l.getBlockEntity(D) instanceof DriveBlockEntity d))return;
            result.put("different_physical_drive",d!=first);result.put("reloaded_drive_node_active",d.getMainNode().isActive());
            result.put("drive_slot_contains_original_cell",d.getInternalInventory().getStackInSlot(0).is(AEItems.ITEM_CELL_1K.asItem()));
            if(!indexed)return;
            recovered=d!=first && d.getMainNode().isActive() && d.getInternalInventory().getStackInSlot(0).is(AEItems.ITEM_CELL_1K.asItem());
            if(recovered)result.put("recovered_at",t);
        }
    }
    static void finish(ServerLevel l,Path dir){if(!ON)return;
        try{
            result.put("remote_hub_active_before_last_external_ticket_release",formed&&hadCharge);result.put("release_at",release);
            result.put("actual_native_unload_event",nativeUnload);result.put("stopped_outside_block_simulation",paused);result.put("really_evicted_with_no_test_world_reads",evicted);
            result.put("readmitted_new_drive_instance_same_disk",recovered);
            result.put("passed",formed&&paused&&evicted&&recovered&&Boolean.TRUE.equals(result.get("force_release_changed")));
            Files.writeString(dir.resolve("idle-chunk.json"),new GsonBuilder().setPrettyPrinting().create().toJson(result));
        }catch(Exception ex){throw new RuntimeException(ex);}finally{if(forced)l.setChunkForced(30,30,false);}
    }
    private HubChunkSleepFixture(){}
}
