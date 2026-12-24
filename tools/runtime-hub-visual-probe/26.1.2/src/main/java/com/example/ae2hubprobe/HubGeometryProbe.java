package com.example.ae2hubprobe;

import java.nio.file.*;
import java.util.*;
import com.google.gson.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import com.example.ae2lightoptimizer.block.ModBlocks;
import com.example.ae2lightoptimizer.hub.*;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Dedicated to fresh disposable QA worlds. Never installed in production. */
public final class HubGeometryProbe {
    private static final BlockPos A=new BlockPos(55,233,8), B=new BlockPos(72,231,8), C=new BlockPos(87,226,8);
    private static final Map<String,Object> result=new LinkedHashMap<>();
    private static final List<int[]> tickets=new ArrayList<>();
    private static volatile boolean done; private static MinecraftServer server; private static Path dir; private static int tick;
    private static DriveBlockEntity drive;
    public static boolean finished(){return done;}
    public static void start(MinecraftServer s,Path evidence) {
        if(server!=null) return;
        if(!s.isSameThread()){s.execute(()->start(s,evidence));return;}
        server=s;dir=evidence;
        NeoForge.EVENT_BUS.addListener(HubGeometryProbe::advance);
        try {
            var l=s.overworld();
            for(int cx=3;cx<=6;cx++) for(int cz=0;cz<=1;cz++) {
                if(l.setChunkForced(cx,cz,true))tickets.add(new int[]{cx,cz});
                l.getChunk(cx,cz);
            }
            // Empty 3^3; 4^3 has real drive and is initially missing one interior block.
            // 13^3 crosses two chunk boundaries deliberately.
            build(l,A,3);build(l,B,4);build(l,C,13); HubFunctionalProbe.setup(l); HubChunkSleepFixture.setup(l); HubPowerCutFixture.setup(l);
            l.setBlockAndUpdate(B.offset(1,1,1),AEBlocks.DRIVE.block().defaultBlockState());
            drive=(DriveBlockEntity)l.getBlockEntity(B.offset(1,1,1));
            drive.getInternalInventory().setItemDirect(0,AEItems.ITEM_CELL_1K.stack());
            l.removeBlock(B.offset(2,2,2),false);
        } catch(Throwable t){finish(s.overworld(),t);}
    }
    private static void build(ServerLevel l,BlockPos a,int n) {
        for(int x=0;x<n;x++) for(int y=0;y<n;y++) for(int z=0;z<n;z++) {
            int f=(x==0||x==n-1?1:0)+(y==0||y==n-1?1:0)+(z==0||z==n-1?1:0);
            var b=f>=2?ModBlocks.HUB_FRAME.get():f==1?ModBlocks.HUB_GLASS.get():ModBlocks.HUB_PLACEHOLDER.get();
            l.setBlockAndUpdate(a.offset(x,y,z),b.defaultBlockState());
        }
    }
    private static void check(String key,boolean b) {result.put(key,b);if(!b)throw new AssertionError(key);}
    private static boolean formed(ServerLevel l,BlockPos a,int n) {var h=HubStructures.find(l,a);
        return h!=null && h.sizeX()==n && h.sizeY()==n && h.sizeZ()==n && h.anchor().equals(a) && l.getBlockState(a).getValue(HubBlock.FORMED);}
    private static boolean preserved(ServerLevel l) {return l.getBlockEntity(B.offset(1,1,1))==drive
        && drive.getInternalInventory().getStackInSlot(0).is(AEItems.ITEM_CELL_1K.asItem());}
    private static void advance(ServerTickEvent.Post event) {
        if(done||event.getServer()!=server)return;var l=server.overworld();tick++;
        try {
            HubChunkSleepFixture.tick(l,tick); HubPowerCutFixture.tick(l,tick);
            if(tick==80) {
                check("3_minimum_forms",formed(l,A,3));
                check("13_maximum_forms_across_chunks",formed(l,C,13));
                check("13_every_one_of_2197_positions_resolves_same_hub",
                    java.util.stream.StreamSupport.stream(BlockPos.betweenClosed(C,C.offset(12,12,12)).spliterator(),false)
                    .allMatch(p->HubStructures.find(l,p)==HubStructures.find(l,C)));
                check("missing_interior_rejected",HubStructures.find(l,B)==null);
                l.setBlockAndUpdate(B.offset(2,2,2),ModBlocks.HUB_PLACEHOLDER.get().defaultBlockState());
            } else if(tick==150) {
                check("4_even_size_forms_with_drive",formed(l,B,4));
                check("real_member_identity",HubStructures.find(l,B).members().equals(List.of(B.offset(1,1,1))));
                check("item_cell_survives_form",preserved(l));
                l.setBlockAndUpdate(B.offset(1,0,0),ModBlocks.HUB_GLASS.get().defaultBlockState());
                l.setBlockAndUpdate(C.offset(0,7,7),ModBlocks.HUB_FRAME.get().defaultBlockState());
                l.setBlockAndUpdate(A.offset(1,1,1),Blocks.STONE.defaultBlockState());
            } else if(tick==220) {
                check("solid_non_ME_member_rejected",HubStructures.find(l,A)==null);
                check("frame_replaced_with_glass_breaks_hub",HubStructures.find(l,B)==null);
                check("glass_replaced_with_frame_breaks_hub",HubStructures.find(l,C)==null);
                check("drive_and_cell_survive_break",preserved(l));
                l.setBlockAndUpdate(B.offset(1,0,0),ModBlocks.HUB_FRAME.get().defaultBlockState());
            } else if(tick==(HubChunkSleepFixture.ON?650:300)) {
                check("same_drive_and_cell_on_reform",formed(l,B,4)&&preserved(l));finish(l,null);
            }
        } catch(Throwable t){finish(l,t);}
    }
    private static void finish(ServerLevel l,Throwable t) {
        try{ HubChunkSleepFixture.finish(l,dir); HubPowerCutFixture.finish(dir); HubFunctionalProbe.sample(l,dir); result.put("ticks",tick);result.put("passed",t==null); if(t!=null)result.put("error",t.toString());
            Files.createDirectories(dir); Files.writeString(dir.resolve("geometry.json"),new GsonBuilder().setPrettyPrinting().create().toJson(result));
        }catch(Exception e){e.printStackTrace();}finally{
            for(var c:tickets)l.setChunkForced(c[0],c[1],false);
            tickets.clear();done=true;
        }
    }
    private HubGeometryProbe(){}
}
