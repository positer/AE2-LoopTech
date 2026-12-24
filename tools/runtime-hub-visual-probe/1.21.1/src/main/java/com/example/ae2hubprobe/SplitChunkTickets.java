package com.example.ae2hubprobe;

import com.google.gson.Gson;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.level.ChunkPos;

/** Does not call Level#getBlockState/Entity or getChunk(), which themselves can refresh UNKNOWN tickets. */
final class SplitChunkTickets {
    private static final Gson JSON = new Gson();
    private static final Field TICKETS = ticketsField();
    private static final Method TOP = debugMethod();
    private static Method debugMethod() {
        try {
            var method=DistanceManager.class.getDeclaredMethod("getTicketDebugString",long.class);
            return method.trySetAccessible()?method:null;
        }catch(ReflectiveOperationException|RuntimeException e){return null;}
    }
    private static Field ticketsField() {
        try {
            var f=DistanceManager.class.getDeclaredField("tickets");
            return f.trySetAccessible()?f:null;
        } catch (ReflectiveOperationException|RuntimeException e) { return null; }
    }
    static void record(ServerLevel level, BlockPos pos, Path out, int tick, String phase) {
        var row=new LinkedHashMap<String,Object>();
        var at = new ChunkPos(pos);
        var src = level.getChunkSource();
        row.put("tick",tick);row.put("phase",phase);
        row.put("target",at.toString());
        row.put("spawn_chunk",new ChunkPos(level.getSharedSpawnPos()).toString());
        row.put("player_chunks",level.players().stream().map(p->p.chunkPosition().toString()).toList());
        row.put("forced",level.getForcedChunks().contains(at.toLong()));
        var loaded=src.getChunkNow(at.x,at.z);
        row.put("full",loaded==null?null:loaded.getFullStatus().name());
        row.put("block_ticking",src.isPositionTicking(at.toLong()));
        if(TICKETS==null)row.put("ticket_details_unavailable","native reflection unavailable on this runtime");
        if(TICKETS!=null)try{
            var dm=src.chunkMap.getDistanceManager();
            if(TOP!=null)row.put("highest_priority_ticket",TOP.invoke(dm,at.toLong()));
            var map=(Long2ObjectMap<?>)TICKETS.get(dm);
            var sites=new LinkedHashMap<String,String>();
            for(int x=at.x-2;x<=at.x+2;x++)for(int z=at.z-2;z<=at.z+2;z++){
                Object set=map.get(ChunkPos.asLong(x,z));
                if(set!=null)sites.put(x+","+z,set.toString());
            }
            row.put("tickets",sites);
        }catch(ReflectiveOperationException e){row.put("ticket_inspection_unavailable",e.toString());}
        try {Files.writeString(out,JSON.toJson(row)+"\n",StandardOpenOption.CREATE,StandardOpenOption.APPEND);}
        catch(IOException e){throw new IllegalStateException("write ticket evidence",e);}
    }
    private SplitChunkTickets(){}
}