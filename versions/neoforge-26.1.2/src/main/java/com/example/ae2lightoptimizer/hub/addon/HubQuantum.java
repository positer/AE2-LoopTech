package com.example.ae2lightoptimizer.hub.addon;

import appeng.api.networking.IGridNode;
import appeng.api.networking.events.GridCraftingCpuChange;
import appeng.api.networking.security.IActionHost;
import appeng.crafting.inv.ListCraftingInventory;
import appeng.blockentity.crafting.CraftingBlockEntity;
import com.example.ae2lightoptimizer.block.LoopIntegratedCpuBlockEntity;
import appeng.me.cluster.IAECluster;
import appeng.me.cluster.MBCalculator;
import com.example.ae2lightoptimizer.hub.HubSharedPartArbitration;
import com.example.ae2lightoptimizer.hub.HubStructure;
import com.example.ae2lightoptimizer.hub.HubStructures;
import com.example.ae2lightoptimizer.hub.cpu.HubCpu;
import com.example.ae2lightoptimizer.hub.network.HubNetwork;
import java.lang.reflect.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.ModList;
import org.slf4j.LoggerFactory;

/** AdvancedAE owns the actual job queue, per-order CPU instances and UUIDs. This class substitutes
 * only the physical enclosure and uses HubCpu's exclusive owner lease.
 */
public final class HubQuantum implements HubStructures.Listener {
    public static final String CHECKPOINT="ae2lpt_hub_quantum";
    private static final String OWNER="advanced_ae:quantum_computer";
    private static final org.slf4j.Logger LOG=LoggerFactory.getLogger("AE2LpT/HubQuantum");
    private static HubQuantum instance;
    private final Map<HubStructure,List<BlockPos>> candidates=new IdentityHashMap<>();
    private final Map<HubStructure,Mounted> hubs=new IdentityHashMap<>();
    private final Map<BlockEntity,Mounted> members=new IdentityHashMap<>();
    private final Map<Object,Mounted> clusters=new IdentityHashMap<>();
    private final Set<HubStructure> failed=Collections.newSetFromMap(new IdentityHashMap<>());
    private final Set<Object> retired=Collections.newSetFromMap(new WeakHashMap<>());
    private final Set<BlockEntity> detaching=Collections.newSetFromMap(new IdentityHashMap<>());
    private final Abi a;
    private record Mounted(Object cluster, BlockEntity core, List<BlockEntity> parts, List<CraftingBlockEntity> plain, Limits limits) {}
    private record CandidateState(List<BlockEntity> pieces, BlockEntity core, Set<IAECluster> old, boolean hasPendingJobs) {}
    private static final class Limits {long staticBytes,lastBytes=-1;}

    private HubQuantum(Abi abi){a=abi;}
    public static void register(){
        if(instance!=null||!ModList.get().isLoaded("advanced_ae"))return;
        try{
            var s=new HubQuantum(new Abi());
            instance=s;
            HubCpu.registerExternalCandidate(new HubCpu.ExternalCandidate() {
                @Override public String owner() { return OWNER; }
                @Override public int priority() { return 10; }
                @Override public HubSharedPartArbitration.CpuEligibility assess(ServerLevel level, HubStructure hub) {
                    return s.assess(level, hub);
                }
            });
            HubStructures.listen(s);
        }
        catch(ReflectiveOperationException|LinkageError e){LOG.error("AdvancedAE native CPU ABI unsupported; hub adapter disabled.",e);}
    }
    public static boolean managed(BlockEntity b){return instance!=null&&instance.members.containsKey(b);}
    public static boolean skipGeometry(BlockEntity b){return b.getLevel() instanceof ServerLevel&&(managed(b)||b.getPersistentData().contains(CHECKPOINT));}
    public static boolean detaching(BlockEntity b){return instance!=null&&instance.detaching.contains(b);}
    public static boolean retired(Object cluster){return instance!=null&&instance.retired.contains(cluster);}
    public static boolean matchesOnlinePool(Object cluster){
        if(instance==null)return true;
        if(instance.retired.contains(cluster))return false;
        var m=instance.clusters.get(cluster);
        if(m==null)return true;
        var node=node(m.core);var pool=pool(node);
        if(pool==null||!pool.demand().isActive())return false;
        for(var p:m.parts)if(p.isRemoved()||pool(node(p))!=pool)return false;
        for(var p:m.plain)if(p.isRemoved()||pool(node(p))!=pool)return false;
        return true;
    }
    private static IGridNode node(BlockEntity b){return ((IActionHost)b).getActionableNode();}
    private static HubNetwork.Pool pool(IGridNode n){
        var p=n==null?null:HubNetwork.memberPool(n);
        return p!=null&&p.demand()!=null&&p.demand().getGrid()==n.getGrid()?p:null;
    }
    private static void announce(IGridNode n){if(n!=null)n.getGrid().postEvent(new GridCraftingCpuChange(n));}

    @Override public void formed(ServerLevel l,HubStructure h){
        if(!com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.hubBypass().allows("advanced_ae"))return;
        var spots=h.members().stream().filter(b->a.tile.isInstance(l.getBlockEntity(b))).toList();
        if(!spots.isEmpty())candidates.put(h,spots);
    }
    private static boolean hasPendingCheckpoint(BlockEntity core){
        var raw=core.getPersistentData().get(CHECKPOINT);
        if(!(raw instanceof CompoundTag cp))return false;
        return (cp.get("cpuList") instanceof ListTag list && !list.isEmpty())
                || (cp.get("cpus") instanceof ListTag legacyList && !legacyList.isEmpty());
    }
    private CandidateState inspectCandidate(ServerLevel l,List<BlockPos> spots) throws IllegalAccessException {
        var pieces=new ArrayList<BlockEntity>();
        var old=Collections.newSetFromMap(new IdentityHashMap<IAECluster,Boolean>());
        BlockEntity core=null;
        int entanglers=0,threaders=0;
        for(var pos:spots){
            if(!l.hasChunkAt(pos))return null;
            var b=l.getBlockEntity(pos);
            if(!a.tile.isInstance(b))return null;
            var t=((Enum<?>)a.unitType.get(call(a.unit,b))).name();
            switch(t){
                case "QUANTUM_CORE" -> {if(core!=null)return null;core=b;}
                case "STORAGE_MULTIPLIER","DATA_ENTANGLER" -> entanglers++;
                case "MULTI_THREADER","QUANTUM_MULTI_THREADER" -> threaders++;
                default -> {}
            }
            var prev=(IAECluster)call(a.current,b);if(prev!=null)old.add(prev);
            if(b.getPersistentData().contains(CHECKPOINT)&&!t.equals("QUANTUM_CORE"))return null;
            pieces.add(b);
        }
        if(core==null)return null;
        var config=call(a.config,null);
        if(entanglers>(Integer)call(a.entanglerLimit,config)||threaders>(Integer)call(a.threaderLimit,config))return null;
        for(var prior:old){
            for(var iter=prior.getBlockEntities();iter.hasNext();)if(!pieces.contains(iter.next()))return null;
            if(!((Collection<?>)call(a.jobs,prior)).isEmpty())return null;
            for(var i:(Collection<?>)call(a.inventories,prior))
                if(!((ListCraftingInventory)i).list.isEmpty())return null;
        }
        return new CandidateState(pieces,core,old,hasPendingCheckpoint(core));
    }
    private HubSharedPartArbitration.CpuEligibility assess(ServerLevel l,HubStructure h){
        if(!com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.hubBypass().allows("advanced_ae"))return HubSharedPartArbitration.CpuEligibility.ineligible();
        if(failed.contains(h))return HubSharedPartArbitration.CpuEligibility.ineligible();
        var priorMount=hubs.get(h);
        if(priorMount!=null && !((IAECluster)priorMount.cluster).isDestroyed()){
            return HubSharedPartArbitration.CpuEligibility.eligible(!((Collection<?>)call(a.jobs,priorMount.cluster)).isEmpty());
        }
        var spots=candidates.get(h);
        if(spots==null){
            spots=h.members().stream().filter(b->a.tile.isInstance(l.getBlockEntity(b))).toList();
            if(spots.isEmpty())return HubSharedPartArbitration.CpuEligibility.ineligible();
        }
        try{
            var state=inspectCandidate(l,spots);
            return state!=null ? HubSharedPartArbitration.CpuEligibility.eligible(state.hasPendingJobs())
                    : HubSharedPartArbitration.CpuEligibility.ineligible();
        }catch(RuntimeException|IllegalAccessException ex){
            return HubSharedPartArbitration.CpuEligibility.ineligible();
        }
    }
    @Override public void tick(ServerLevel l,HubStructure h){
        var spots=candidates.get(h);if(spots==null||failed.contains(h)||MBCalculator.isModificationInProgress())return;
        var priorMount=hubs.get(h);
        if(priorMount!=null){
            if(!((IAECluster)priorMount.cluster).isDestroyed()){
                if(l.getGameTime()%5==0)try{
                    if(priorMount.plain.isEmpty() && ((Collection<?>)call(a.jobs,priorMount.cluster)).isEmpty()){
                        var shared=pool(node(priorMount.core));
                        if(shared!=null){
                            var upgraded=HubCpu.tryUpgradeExternal(l,h,OWNER,plain->
                                    (plain.getClass()==CraftingBlockEntity.class || plain instanceof LoopIntegratedCpuBlockEntity) &&
                                    pool(node(plain))==shared &&
                                    plain.getStorageBytes()>=0 && plain.getAcceleratorThreads()>=0);
                            if(upgraded!=null && !upgraded.members().isEmpty()){
                                var updated=new Mounted(priorMount.cluster,priorMount.core,priorMount.parts,upgraded.members(),new Limits());
                                track(h,updated);
                                contributeNativeUnits(updated);
                                announce(node(updated.core));
                                return;
                            }
                        }
                    }
                    refreshDiskBytes(priorMount);
                }catch(IllegalAccessException ex){throw new IllegalStateException("Quantum capacity refresh failed",ex);}
                return;
            }
            boolean unloading=!l.hasChunkAt(priorMount.core.getBlockPos());
            untrack(h,priorMount);HubCpu.releaseExternal(l,h,OWNER,unloading);
        }
        if(Math.floorMod(l.getServer().getTickCount(),5)!=0)return;
        try{
            HubNetwork.Pool network=null;
            for(var pos:spots){
                if(!l.hasChunkAt(pos))return;
                var b=l.getBlockEntity(pos);
                if(!a.tile.isInstance(b))return;
                var p=pool(node(b));if(p==null)return;
                if(network==null)network=p;else if(network!=p)return;
            }
            var state=inspectCandidate(l,spots);
            if(state==null)return;
            var pieces=state.pieces();
            var core=state.core();
            var old=state.old();
            var shared=network;
            var lease=HubCpu.tryExternal(l,h,OWNER,plain->
                    (plain.getClass()==CraftingBlockEntity.class || plain instanceof LoopIntegratedCpuBlockEntity) &&
                    pool(node(plain))==shared &&
                    plain.getStorageBytes()>=0 && plain.getAcceleratorThreads()>=0);
            if(lease==null)return;
            Mounted mounted=null;
            try{
                detaching.addAll(pieces);
                try{for(var prior:old)prior.destroy();}finally{detaching.removeAll(pieces);}
                var positions = pieces.stream().map(BlockEntity::getBlockPos).toList();
                var cluster = (IAECluster) a.construct.newInstance(h.memberBound(positions, false),
                        h.memberBound(positions, true));
                mounted=new Mounted(cluster,core,List.copyOf(pieces),lease.members(),new Limits());track(h,mounted);
                MBCalculator.setModificationInProgress(cluster);
                try{
                    for(var b:pieces){
                        call(a.setCore,b,b==core);
                        call(a.attach,b,cluster);
                        call(a.add,cluster,b);
                    }
                    contributeNativeUnits(mounted);
                    call(a.finish,cluster);
                    cluster.updateStatus(true);
                    var data=core.getPersistentData().get(CHECKPOINT);
                    if(data instanceof CompoundTag cp){
                        restore(a,cluster,l,cp);
                        core.getPersistentData().remove(CHECKPOINT);
                        core.setChanged();
                    }
                }finally{MBCalculator.setModificationInProgress(null);}
                announce(node(core));
            }catch(RuntimeException|ReflectiveOperationException e){
                if(mounted!=null){detach(mounted);untrack(h,mounted);}
                HubCpu.releaseExternal(l,h,OWNER,false);
                throw e;
            }
        }catch(RuntimeException|ReflectiveOperationException e){
            failed.add(h);LOG.error("Hub at {} could not mount its native quantum computer; no local alternate scheduler started.",h.anchor(),e);
        }
    }

    /** Called from native save too; this uses exactly one authority, the original quantum core. */
    public static CompoundTag activeCheckpoint(BlockEntity b){
        if(instance==null||!(b.getLevel() instanceof ServerLevel l))return null;
        var m=instance.members.get(b);
        if(m==null||m.core!=b||((IAECluster)m.cluster).isDestroyed())return null;
        return snapshot(instance.a,m.cluster,l);
    }
    private void checkpoint(Mounted m,ServerLevel l){
        if(m.core.isRemoved()||!l.hasChunkAt(m.core.getBlockPos())||l.getBlockEntity(m.core.getBlockPos())!=m.core)return;
        var data=snapshot(a,m.cluster,l);
        m.core.getPersistentData().put(CHECKPOINT,data);m.core.setChanged();
    }
    @Override public void removed(ServerLevel l,HubStructure h,boolean unloading){
        candidates.remove(h);failed.remove(h);
        var m=hubs.get(h);if(m==null)return;
        var n=node(m.core);
        try{
            if(!((IAECluster)m.cluster).isDestroyed()){
                checkpoint(m,l);
                detach(m);
            }
        }finally{untrack(h,m);HubCpu.releaseExternal(l,h,OWNER,unloading);announce(n);}
    }
    /** Passive vanilla/EAEP blocks supply their real backing capacity once. They never acquire a
     * second vanilla crafting cluster during the lease. The addon's native Quantum multipliers
     * and native per-job allocation then operate over this total just like its own blocks. */
    private static long cappedAdd(long a,long b){return a+Math.min(Math.max(0L,b),Long.MAX_VALUE-a);}
    private void contributeNativeUnits(Mounted m) throws IllegalAccessException {
        var cluster=m.cluster;
        long storage=a.storage.getLong(cluster);
        long accelerator=a.accelerator.getInt(cluster);
        for(var unit:m.plain){
            if(!(unit instanceof LoopIntegratedCpuBlockEntity))storage=cappedAdd(storage,unit.getStorageBytes());
            accelerator=cappedAdd(accelerator,unit.getAcceleratorThreads());
        }
        m.limits.staticBytes=storage;
        a.accelerator.setInt(cluster,(int)Math.min(accelerator,(Integer.MAX_VALUE-1L)/Math.max(1,a.acceleratorMultiplier.getInt(cluster))));
        refreshDiskBytes(m);
    }
    private void refreshDiskBytes(Mounted m) throws IllegalAccessException {
        long storage=m.limits.staticBytes;
        for(var unit:m.plain)if(unit instanceof LoopIntegratedCpuBlockEntity disk)storage=cappedAdd(storage,disk.getStorageBytes());
        storage=Math.min(storage,Long.MAX_VALUE/Math.max(1L,a.storageMultiplier.getLong(m.cluster)));
        if(m.limits.lastBytes==storage)return;
        a.storage.setLong(m.cluster,storage);call(a.recalculate,m.cluster);m.limits.lastBytes=storage;
    }
    public static int nativeCoWithDisks(Object cluster,int ordinary){
        var s=instance;if(s==null)return ordinary;
        var m=s.clusters.get(cluster);if(m==null)return ordinary;
        long fluids=0;
        for(var unit:m.plain)if(unit instanceof LoopIntegratedCpuBlockEntity disk)fluids=cappedAdd(fluids,disk.fluidBytes());
        return (int)Math.min(Integer.MAX_VALUE-1L,Math.max(0,ordinary)+fluids/256L);
    }
    public static long usableStorage(Object cluster,long storage){
        return instance!=null&&instance.clusters.containsKey(cluster)?Math.max(0L,storage):storage;
    }
    private void detach(Mounted m){
        // AdvancedAE service can retain its old cluster until the next grid tick. Never
        // let that stale copy tick or accept items after the sole durable copy is parked.
        retired.add(m.cluster);
        detaching.addAll(m.parts);
        try{((IAECluster)m.cluster).destroy();}finally{detaching.removeAll(m.parts);}
    }
    private void track(HubStructure h,Mounted m){
        hubs.put(h,m);clusters.put(m.cluster,m);for(var b:m.parts)members.put(b,m);
    }
    private void untrack(HubStructure h,Mounted m){
        hubs.remove(h);clusters.remove(m.cluster);for(var b:m.parts)members.remove(b,m);
    }
    /** Block-entity chunk teardown can precede a level event. Save before the native disconnect
     * recursively tears down other members; the native physical-break/drop hook is not cancelled.
     */
    public static void disconnect(BlockEntity b){
        var s=instance;if(s==null||!(b.getLevel() instanceof ServerLevel l))return;
        var m=s.members.get(b);
        if(m==null||s.detaching.contains(b)||((IAECluster)m.cluster).isDestroyed())return;
        s.checkpoint(m,l);s.detach(m);
    }

    private static final class Abi {
        final Class<?> tile; final Constructor<?> construct;final Field unitType;
        final Field storage,storageMultiplier,accelerator,acceleratorMultiplier;
        final Method recalculate;final Constructor<?> cpuCtor;final Field activeCpus;
        final Method current,unit,setCore,attach,add,finish,config,entanglerLimit,threaderLimit,jobs,inventories,write,read,clusterConfig,cpuRead;
        Abi() throws ReflectiveOperationException {
            var loader=HubQuantum.class.getClassLoader();String p="net.pedroksl.advanced_ae.common.";
            tile=Class.forName(p+"entities.AdvCraftingBlockEntity",false,loader);
            var cluster=Class.forName(p+"cluster.AdvCraftingCPUCluster",false,loader);
            var cfg=Class.forName(p+"definitions.AAEConfig",false,loader);
            construct=cluster.getConstructor(BlockPos.class,BlockPos.class);
            storage=nativeField(cluster,"storage");storageMultiplier=nativeField(cluster,"storageMultiplier");
            accelerator=nativeField(cluster,"accelerator");acceleratorMultiplier=nativeField(cluster,"acceleratorMultiplier");
            recalculate=cluster.getMethod("recalculateRemainingStorage");
            current=tile.getMethod("getCluster");unit=tile.getMethod("getUnitBlock");unitType=unit.getReturnType().getField("type");
            setCore=tile.getMethod("setCoreBlock",boolean.class);attach=tile.getMethod("updateStatus",cluster);
            add=cluster.getDeclaredMethod("addBlockEntity",tile);finish=cluster.getDeclaredMethod("done");
            if(!add.trySetAccessible()||!finish.trySetAccessible())throw new IllegalAccessException("native quantum cluster method ABI");
            config=cfg.getMethod("instance");entanglerLimit=cfg.getMethod("getQuantumComputermaxDataEntanglers");threaderLimit=cfg.getMethod("getQuantumComputerMaxMultiThreaders");
            jobs=cluster.getMethod("getActiveCPUs");inventories=cluster.getMethod("getInventories");clusterConfig=cluster.getMethod("getConfigManager");
            write=cluster.getMethod("writeToNBT",net.minecraft.world.level.storage.ValueOutput.class);
            read=cluster.getMethod("readFromNBT",net.minecraft.world.level.storage.ValueInput.class);
            var cpu=Class.forName(p+"cluster.AdvCraftingCPU",false,loader);
            cpuCtor=cpu.getConstructor(cluster,UUID.class,long.class);
            cpuRead=cpu.getMethod("readFromNBT",net.minecraft.world.level.storage.ValueInput.class);
            activeCpus=nativeField(cluster,"activeCpus");
        }
    }
    private static CompoundTag snapshot(Abi abi,Object cluster,ServerLevel l){
        var out=net.minecraft.world.level.storage.TagValueOutput.createWithContext(net.minecraft.util.ProblemReporter.DISCARDING,l.registryAccess());
        call(abi.write,cluster,out);
        var t=out.buildResult();
        // AdvancedAE 26.1.7 writes "cpus" but reads "cpuList". Only normalize our copy.
        var jobs=t.get("cpus");
        if(t.get("cpuList")==null&&jobs!=null){t.put("cpuList",jobs);t.remove("cpus");}
        return t;
    }
    @SuppressWarnings("unchecked")
    private static void restore(Abi abi,Object cluster,ServerLevel l,CompoundTag tag) throws ReflectiveOperationException {
        var in=net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING,l.registryAccess(),tag);
        // 26.1.7 also reads the job child from the parent instead of the current entry.
        // Decode each item through its real AdvancedAE CPU reader with the correct input.
        var split=(Map<UUID,Object>)abi.activeCpus.get(cluster);
        if(!split.isEmpty())throw new IllegalStateException("quantum checkpoint would overwrite active CPUs");
        for(var entry:in.childrenListOrEmpty("cpuList")){
            var key=UUID.fromString(entry.getStringOr("key",""));
            var bytes=entry.getLongOr("bytes",-1);
            if(bytes<0 || split.containsKey(key))throw new IllegalStateException("invalid quantum checkpoint");
            var cpu=abi.cpuCtor.newInstance(cluster,key,bytes);
            call(abi.cpuRead,cpu,entry.child("cpu").orElseThrow());
            split.put(key,cpu);
        }
        call(abi.recalculate,cluster);
        if(tag.contains("config"))((appeng.api.util.IConfigManager)call(abi.clusterConfig,cluster)).readFromNBT(in.childOrEmpty("config"));
    }

    private static Field nativeField(Class<?> type,String name) throws ReflectiveOperationException {
        var f=type.getDeclaredField(name);if(!f.trySetAccessible())throw new IllegalAccessException(name);return f;
    }
    private static Object call(Method method,Object receiver,Object... args){
        try{return method.invoke(receiver,args);}
        catch(InvocationTargetException e){if(e.getCause() instanceof RuntimeException r)throw r;throw new IllegalStateException(method.getName(),e.getCause());}
        catch(ReflectiveOperationException e){throw new IllegalStateException(method.getName(),e);}
    }
}
