package com.example.ae2lightoptimizer.hub.cpu;

import appeng.me.cluster.implementations.CraftingCPUCluster;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.neoforged.fml.ModList;
import org.slf4j.LoggerFactory;

/** Preserve the authoritative native checkpoint through unload and verify every restored child. */
public final class HubSplitGuard {
    private static final String CHILDREN = "ae2split_children";
    private static final ThreadLocal<Boolean> checkpointing=ThreadLocal.withInitial(()->false);
    private static final ThreadLocal<Boolean> restoring=ThreadLocal.withInitial(()->false);
    private static Api api;
    private static boolean disabled;
    private record Api(Method bytes, Method threads) {}
    // A completed/cancelled child can remain native until its own inventory is
    // returned to storage. Such a drain has no job UUID, but still owns real items.
    private record Reservation(UUID jobId, long bytes, int threads, Map<CompoundTag,Integer> inventory) {}
    private HubSplitGuard() {}
    public static boolean checkpointing(){return checkpointing.get();}
    public static boolean restoring(){return restoring.get();}
    public static void destroyCheckpointed(CraftingCPUCluster cluster){
        boolean previous=checkpointing();
        checkpointing.set(true);
        try{cluster.destroy();}
        finally{if(previous)checkpointing.set(true);else checkpointing.remove();}
    }
    private static Api api() throws ReflectiveOperationException {
        if(api==null){
            var c=Class.forName("cn.furina.ae2split.split.SplitCpuManager");
            api=new Api(c.getMethod("reservedBytes",CraftingCPUCluster.class),
                    c.getMethod("reservedThreads",CraftingCPUCluster.class));
        }
        return api;
    }
    public static boolean active(CraftingCPUCluster cluster){
        if(!available())return ModList.get().isLoaded("ae2_split_cpu");
        try{
            var a=api();
            return (long)a.bytes.invoke(null,cluster)>0 || (int)a.threads.invoke(null,cluster)>0;
        }catch(ReflectiveOperationException|LinkageError e){
            disabled=true;
            LoggerFactory.getLogger("AE2LpT/HubCpu").warn(
                    "Split CPU found but guard API not available; existing CPU masters will not be taken over.",e);
            return true;
        }
    }
    public static boolean available(){ return ModList.get().isLoaded("ae2_split_cpu")&&!disabled; }
    public static boolean isSplitCheckpoint(CompoundTag tag){
        Tag saved=tag==null?null:tag.get(CHILDREN);
        // A malformed declaration is still someone else's authoritative
        // checkpoint, never permission to open an empty ordinary master.
        return saved!=null && (!(saved instanceof ListTag list) || !list.isEmpty());
    }
    private static Map<Reservation,Integer> entries(CompoundTag tag){
        var children=tag.getList(CHILDREN,Tag.TAG_COMPOUND);
        if(children.size()>64)return Map.of();
        var out=new HashMap<Reservation,Integer>();
        var ids=new HashSet<UUID>();
        for(int i=0;i<children.size();i++){
            var child=children.getCompound(i);
            if(!child.contains("Logic",Tag.TAG_COMPOUND) || !child.contains("Bytes",Tag.TAG_LONG)
                    || !child.contains("Threads",Tag.TAG_INT))return Map.of();
            var logic=child.getCompound("Logic");
            UUID jobId=null;
            if(logic.contains("job")){
                if(!logic.contains("job",Tag.TAG_COMPOUND))return Map.of();
                var link=logic.getCompound("job").getCompound("link");
                if(!link.hasUUID("craftId"))return Map.of();
                jobId=link.getUUID("craftId");
                if(!ids.add(jobId))return Map.of();
            }
            long bytes=child.getLong("Bytes");
            int threads=child.getInt("Threads");
            if(bytes<=0 || threads<0)return Map.of();
            if(!(logic.get("inventory") instanceof ListTag stock)
                    || (!stock.isEmpty() && stock.getElementType()!=Tag.TAG_COMPOUND))return Map.of();
            var inventory=new HashMap<CompoundTag,Integer>();
            // Equality deliberately ignores inventory serialization order, not quantities.
            for(int k=0;k<stock.size();k++)inventory.merge(stock.getCompound(k),1,Integer::sum);
            out.merge(new Reservation(jobId,bytes,threads,Map.copyOf(inventory)),1,Integer::sum);
        }
        return out;
    }
    private static Map<Reservation,Integer> live(CraftingCPUCluster cluster,HolderLookup.Provider registry){
        var check=new CompoundTag();
        cluster.writeToNBT(check,registry);
        return entries(check);
    }
    private static int count(Map<Reservation,Integer> entries){
        return entries.values().stream().mapToInt(Integer::intValue).sum();
    }

    /** The complete original native NBT is consumed exactly once, on a connected real master.
     * A failed round-trip must not re-run upstream's destructive replacement of children. */
    public static boolean restore(CraftingCPUCluster cluster, CompoundTag checkpoint, HolderLookup.Provider registry){
        if(!available() || cluster.getGrid()==null)return false;
        var expected=entries(checkpoint);
        if(expected.isEmpty())return false;
        boolean previous=restoring();
        restoring.set(true);
        try{
            cluster.readFromNBT(checkpoint.copy(),registry);
            var actual=live(cluster,registry);
            boolean matched=expected.equals(actual);
            if(!matched)LoggerFactory.getLogger("AE2LpT/HubCpu").warn(
                    "Split CPU checkpoint verification failed: expected {} native children and read {} (IDs, budgets and inventories must agree).",
                    count(expected),count(actual));
            return matched;
        }catch(RuntimeException|LinkageError e){
            LoggerFactory.getLogger("AE2LpT/HubCpu").warn("Could not restore the original Split CPU checkpoint.",e);
            return false;
        }finally{
            if(previous)restoring.set(true);else restoring.remove();
        }
    }
}



