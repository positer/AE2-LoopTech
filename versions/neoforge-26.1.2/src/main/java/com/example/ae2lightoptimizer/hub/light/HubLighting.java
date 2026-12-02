package com.example.ae2lightoptimizer.hub.light;

import com.example.ae2lightoptimizer.hub.*;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.lang.ref.WeakReference;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.*;
import net.minecraft.world.level.chunk.LevelChunk;

/** Native BLOCK emission only. No blockstate rewrite, custom lightmap, affected sky light,
 * replaced inventory, polling of every interior, or ticket addition. A shard is published
 * by one physical bottom shell BE per horizontal chunk, so clients need not see the anchor. */
public final class HubLighting {
    public record Box(int x0,int y0,int z0,int x1,int y1,int z1){
        public boolean valid(){return x0<=x1 && y0<=y1 && z0<=z1;}
        public void each(java.util.function.Consumer<BlockPos> c){if(valid())for(var p:BlockPos.betweenClosed(x0,y0,z0,x1,y1,z1))c.accept(p.immutable());}
    }
    private static final class State {
        final Map<Long,Box> shards=new HashMap<>();
        volatile Long2ObjectOpenHashMap<long[]> bits=new Long2ObjectOpenHashMap<>();
    }
    private record View(WeakReference<Level> level,State state){}
    private static volatile List<View> views=List.of();
    private static State state(Level l,boolean create){
        for(var v:views)if(v.level.get()==l)return v.state;
        if(!create)return null;
        synchronized(HubLighting.class){
            for(var v:views)if(v.level.get()==l)return v.state;
            var s=new State();var a=new ArrayList<View>();a.add(new View(new WeakReference<>(l),s));
            for(var v:views)if(v.level.get()!=null)a.add(v);views=List.copyOf(a);return s;
        }
    }
    public static synchronized void forget(Level l){
        views=views.stream().filter(v->v.level.get()!=null&&v.level.get()!=l).toList();
    }
    private static int bit(int x,int y,int z){return (x&15)|((z&15)<<4)|((y&15)<<8);}
    public static boolean source(BlockGetter getter,long pos){
        if(!(getter instanceof Level l))return false;
        var s=state(l,false);if(s==null)return false;
        long[] section=s.bits.get(SectionPos.blockToSection(pos));if(section==null)return false;
        int i=bit(BlockPos.getX(pos),BlockPos.getY(pos),BlockPos.getZ(pos));return (section[i>>>6]&(1L<<(i&63)))!=0;
    }
    /** Re-enter the vanilla light queue after native source discovery, which normally scans
     * vanilla emissive palettes only. This method is on the lighting thread: read immutable
     * snapshots, never read world blocks here or enqueue new chunk loading. */
    public static void seedChunk(BlockGetter g,int cx,int cz,java.util.function.Consumer<BlockPos> check){
        if(!(g instanceof Level l))return;var s=state(l,false);if(s==null)return;
        var snapshot=s.bits;
        for(var e:snapshot.long2ObjectEntrySet()){long k=e.getLongKey();
            if(SectionPos.x(k)!=cx||SectionPos.z(k)!=cz)continue;
            int baseY=SectionPos.y(k)<<4;var a=e.getValue();
            for(int w=0;w<64;w++){long bits=a[w];while(bits!=0){
                int j=(w<<6)+Long.numberOfTrailingZeros(bits);bits&=bits-1;
                check.accept(new BlockPos((cx<<4)+(j&15),baseY+(j>>>8),(cz<<4)+((j>>>4)&15)));
            }}
        }
    }
    public static Box shard(BlockPos a,int size,int cx,int cz){
        return new Box(Math.max(a.getX()+1,cx<<4),a.getY()+1,Math.max(a.getZ()+1,cz<<4),
          Math.min(a.getX()+size-2,(cx<<4)+15),a.getY()+size-2,Math.min(a.getZ()+size-2,(cz<<4)+15));
    }
    /** Only dirty bounded boxes; snapshot replacement is atomic to native light workers. */
    static void replace(Level l,BlockPos key,Box next){
        var s=state(l,next!=null);if(s==null)return;Box old;
        synchronized(s){
            old=s.shards.get(key.asLong());if(Objects.equals(old,next))return;
            if(next==null)s.shards.remove(key.asLong());else s.shards.put(key.asLong(),next);
            var dirty=new HashSet<Long>();
            for(Box b:new Box[]{old,next})if(b!=null)for(int y=b.y0>>4;y<=b.y1>>4;y++)
                dirty.add(SectionPos.asLong(key.getX()>>4,y,key.getZ()>>4));
            var map=s.bits.clone();
            for(long sec:dirty){
                int cx=SectionPos.x(sec),sy=SectionPos.y(sec),cz=SectionPos.z(sec);
                long[] mask=new long[64];boolean nonempty=false;
                for(var b:s.shards.values()){
                    if((b.x0>>4)!=cx||(b.z0>>4)!=cz||b.y0>((sy<<4)+15)||b.y1<(sy<<4))continue;
                    for(int x=b.x0;x<=b.x1;x++)for(int z=b.z0;z<=b.z1;z++)for(int y=Math.max(b.y0,sy<<4);y<=Math.min(b.y1,(sy<<4)+15);y++){
                        int i=bit(x,y,z);mask[i>>>6]|=1L<<(i&63);nonempty=true;
                    }
                }
                if(nonempty)map.put(sec,mask);else map.remove(sec);
            }
            s.bits=map;
        }
        // The level light engine batches native checkBlock calls by section/chunk. Runs
        // only on transitions. No current-state probing, relight-all, or repeated tick scan.
        if(old!=null)invalidate(l,old);if(next!=null)invalidate(l,next);
    }
    public static void invalidate(Level l,Box b){
        if(!l.hasChunk(b.x0>>4,b.z0>>4))return;
        var engine=l.getChunkSource().getLightEngine();b.each(engine::checkBlock);
    }
    public static void client(Level l,BlockPos representative,BlockPos a,int size){
        if(l==null||!l.isClientSide())return;
        var b=size>=3&&size<=13?shard(a,size,representative.getX()>>4,representative.getZ()>>4):null;
        replace(l,representative,b!=null&&b.valid()?b:null);
    }
    public static void change(ServerLevel l,HubStructure h,boolean enabled){
        var a=h.anchor();int size=h.size();
        for(int cx=(a.getX()+1)>>4;cx<=(a.getX()+size-2)>>4;cx++)
            for(int cz=(a.getZ()+1)>>4;cz<=(a.getZ()+size-2)>>4;cz++){
                var b=shard(a,size,cx,cz);var rep=new BlockPos(b.x0,a.getY(),b.z0);
                replace(l,rep,enabled?b:null);
                // getChunkNow is non-creating: never materialize an unloading neighboring chunk.
                var chunk=l.getChunkSource().getChunkNow(cx,cz);
                if(chunk!=null){
                    if(enabled)HubLightHistory.remember(chunk,b);
                    if(chunk.getBlockEntity(rep) instanceof HubBlockEntity be)be.setLightShard(a,enabled?size:0);
                }
            }
    }
    private HubLighting(){}
}
