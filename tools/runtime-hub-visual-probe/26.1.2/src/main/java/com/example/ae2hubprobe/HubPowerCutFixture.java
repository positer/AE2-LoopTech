package com.example.ae2hubprobe;
import appeng.api.config.*;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import com.example.ae2lightoptimizer.block.ModBlocks;
import com.example.ae2lightoptimizer.hub.*;
import com.example.ae2lightoptimizer.hub.network.HubNetwork;
import com.google.gson.GsonBuilder;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** A real external power cut, not just an absent controller or artificially writing ONLINE state. */
final class HubPowerCutFixture {
    static final BlockPos A=HubFunctionalProbe.H.above(9),CELL=A.offset(-1,1,1),DRIVE=A.offset(3,1,1);
    static final Map<String,Object> r=new LinkedHashMap<>();static int stage;static double withdrawn;
    static void setup(ServerLevel l){
        for(int x=0;x<3;x++)for(int y=0;y<3;y++)for(int z=0;z<3;z++){int f=(x==1?0:1)+(y==1?0:1)+(z==1?0:1);
            var b=f>=2?ModBlocks.HUB_FRAME.get():f==1?ModBlocks.HUB_GLASS.get():AEBlocks.CONTROLLER.block();
            l.setBlockAndUpdate(A.offset(x,y,z),b.defaultBlockState());}
        l.setBlockAndUpdate(CELL,AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
        l.setBlockAndUpdate(DRIVE,AEBlocks.DRIVE.block().defaultBlockState());
    }
    static void tick(ServerLevel l,int t){
        if(stage>=3||t<45)return;
        var h=HubStructures.find(l,A);if(h==null)return;
        var d=(DriveBlockEntity)l.getBlockEntity(DRIVE);if(d==null||d.getMainNode().getNode()==null)return;
        var g=d.getMainNode().getGrid();if(g==null)return;var e=g.getEnergyService();
        boolean frame=l.getBlockState(A).getValue(HubBlock.CONTROLLER_ONLINE),online=HubNetwork.isControllerOnline(l,h);
        if(stage==0 && frame && online && e.isNetworkPowered()){
            r.put("initial_online",t);l.removeBlock(CELL,false);stage=1;return;
        }
        if(stage==1){
            // The real controller has an AE reserve. Consume that reserve through its public API.
            withdrawn+=e.extractAEPower(1e6,Actionable.MODULATE,PowerMultiplier.ONE);
            if(!e.isNetworkPowered()&&!online&&!frame){r.put("cut_actual_power_off_with_same_inner_controller",t);
                l.setBlockAndUpdate(CELL,AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());stage=2;}
            return;
        }
        if(stage==2 && frame && online && e.isNetworkPowered()){r.put("restored_power_trace_on",t);stage=3;}
    }
    static void finish(Path dir){try{r.put("native_ae_drained",withdrawn);r.put("passed",stage==3);Files.writeString(dir.resolve("power-cut.json"),new GsonBuilder().setPrettyPrinting().create().toJson(r));}catch(Exception e){throw new IllegalStateException(e);}}
    private HubPowerCutFixture(){}
}
