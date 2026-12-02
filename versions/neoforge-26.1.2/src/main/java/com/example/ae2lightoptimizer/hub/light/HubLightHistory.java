package com.example.ae2lightoptimizer.hub.light;
import com.mojang.serialization.Codec;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.*;
/** Small, chunk-local recovery journal. One 64-bit historical AABB per affected 16^3
 * section; no machine inventories or active-state authority. Repairs stale serialized
 * light, even when the original shell anchor was broken in a different loaded chunk. */
public final class HubLightHistory {
    private static final DeferredRegister<AttachmentType<?>> TYPES=DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES,"ae2lpt");
    private static final java.util.function.Supplier<AttachmentType<List<Long>>> HISTORY=TYPES.register("hub_light_recheck",()->
        AttachmentType.<List<Long>>builder(()->List.of()).serialize(Codec.LONG.listOf().fieldOf("sections")).build());
    private record Repair(int x,int z,List<Long> encoded,long expires){}
    private static final Map<ServerLevel,ArrayList<Repair>> pending=new WeakHashMap<>();
    public static void register(IEventBus bus){TYPES.register(bus);NeoForge.EVENT_BUS.addListener(HubLightHistory::load);
        NeoForge.EVENT_BUS.addListener(HubLightHistory::unload);NeoForge.EVENT_BUS.addListener(HubLightHistory::tick);}
    private static long pack(int section,int x,int y,int z,int i,int j,int k){
        return ((long)section<<24)|(x&15)|((y&15)<<4)|((z&15)<<8)|((i&15)<<12)|((j&15)<<16)|((k&15)<<20);
    }
    static void remember(LevelChunk c,HubLighting.Box b){
        var old=c.getData(HISTORY.get());var data=new TreeMap<Integer,Long>();
        for(long n:old)data.put((int)(n>>24),n);
        for(int sy=b.y0()>>4;sy<=b.y1()>>4;sy++){
            int x=b.x0()&15,y=Math.max(b.y0(),sy<<4)&15,z=b.z0()&15,i=b.x1()&15,j=Math.min(b.y1(),(sy<<4)+15)&15,k=b.z1()&15;
            Long prior=data.get(sy);
            if(prior!=null){long n=prior;x=Math.min(x,(int)n&15);y=Math.min(y,(int)(n>>4)&15);z=Math.min(z,(int)(n>>8)&15);
                i=Math.max(i,(int)(n>>12)&15);j=Math.max(j,(int)(n>>16)&15);k=Math.max(k,(int)(n>>20)&15);}
            data.put(sy,pack(sy,x,y,z,i,j,k));
        }
        var fresh=List.copyOf(data.values());if(!fresh.equals(old)){c.setData(HISTORY.get(),fresh);c.markUnsaved();}
    }
    private static void load(ChunkEvent.Load e){
        if(!(e.getLevel() instanceof ServerLevel l)||!(e.getChunk() instanceof LevelChunk c)||!c.hasData(HISTORY.get()))return;
        var encoded=List.copyOf(c.getData(HISTORY.get()));if(encoded.isEmpty())return;
        var p=c.getPos();int x=p.x(),z=p.z();
        l.getServer().execute(()->pending.computeIfAbsent(l,k->new ArrayList<>()).add(new Repair(x,z,encoded,l.getGameTime()+240)));
    }
    private static void tick(ServerTickEvent.Post event){
        for(var it=pending.entrySet().iterator();it.hasNext();){var entry=it.next();var l=entry.getKey();
            entry.getValue().removeIf(r->{
                if(l.getChunkSource().getChunkNow(r.x,r.z)==null)return l.getGameTime()>r.expires;
                for(long n:r.encoded){
                    int bx=r.x<<4,by=(int)(n>>24)<<4,bz=r.z<<4;
                    var b=new HubLighting.Box(bx+((int)n&15),by+((int)(n>>4)&15),bz+((int)(n>>8)&15),
                        bx+((int)(n>>12)&15),by+((int)(n>>16)&15),bz+((int)(n>>20)&15));
                    if(b.valid())HubLighting.invalidate(l,b);
                }
                return true;
            });
            if(entry.getValue().isEmpty())it.remove();
        }
    }
    private static void unload(LevelEvent.Unload e){if(e.getLevel() instanceof Level l){HubLighting.forget(l);if(l instanceof ServerLevel sl)pending.remove(sl);}}
    private HubLightHistory(){}
}
