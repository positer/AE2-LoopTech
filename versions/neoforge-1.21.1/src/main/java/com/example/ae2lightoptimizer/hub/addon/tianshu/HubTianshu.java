package com.example.ae2lightoptimizer.hub.addon.tianshu;

import appeng.blockentity.crafting.CraftingBlockEntity;
import com.example.ae2lightoptimizer.hub.HubSharedPartArbitration;
import com.example.ae2lightoptimizer.hub.HubStructure;
import com.example.ae2lightoptimizer.hub.HubStructures;
import com.example.ae2lightoptimizer.hub.cpu.HubCpu;
import java.lang.reflect.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.ModList;
import org.slf4j.LoggerFactory;

/** Alternate geometry for Lightning's native Tianshu. UUID, jobs, reservation, order,
 * ticking, splits, links and save data remain in its controller/port/pool. */
public final class HubTianshu implements HubStructures.Listener {
    private static final String OWNER="ae2lt:tianshu";
    private static final Set<String> COMPONENTS=Set.of("CONTROLLER","PORT","CASING","COOLING","GLASS",
            "MAIN_BASELINE","MAIN_QUANTUM","MAIN_OVERLOAD","MAIN_MULTIDIMENSIONAL","BLANK_UNIT",
            "STORAGE_UNIT","PARALLEL_UNIT","AMPLIFIER_UNIT","CLOSED_LOOP_PATTERN_STORAGE","CLOSED_LOOP_SEED_STORAGE");
    private static HubTianshu instance;
    private final Api api;
    private final Map<HubStructure,Mount> active=new IdentityHashMap<>();
    private final Map<HubStructure,Long> retry=new IdentityHashMap<>();
    private final Map<BlockEntity,Mount> byController=new IdentityHashMap<>();
    private record Parts(BlockEntity controller, BlockEntity port, String main, Direction facing,
                         List<BlockPos> components, List<BlockPos> cores, List<BlockPos> patterns,
                         List<BlockPos> seeds, List<BlockPos> amplifierPositions, Set<BlockPos> componentSet,
                         int storage, int parallel, int amplifiers) {}
    private record BaseScan(BlockEntity controller, BlockEntity port, String main, Direction facing,
                            List<BlockPos> baseComponents, List<BlockPos> baseCores, List<BlockPos> patterns,
                            List<BlockPos> seeds, int storage, int parallel) {}
    private record Budget(long bytes,int accelerators) {}
    private record Mount(HubStructure hub, Parts parts, HubCpu.ExternalLease lease, Budget extras) {}

    private HubTianshu(Api api){this.api=api;}
    public static void register() {
        if(instance!=null || !ModList.get().isLoaded("ae2lt"))return;
        try{
            var candidate=new HubTianshu(new Api());
            instance=candidate;
            HubCpu.registerExternalCandidate(new HubCpu.ExternalCandidate() {
                @Override public String owner() { return OWNER; }
                @Override public int priority() { return 20; }
                @Override public HubSharedPartArbitration.CpuEligibility assess(ServerLevel level, HubStructure hub) {
                    return candidate.assessCpu(level, hub);
                }
            });
            HubLightningAmplifiers.register(new HubLightningAmplifiers.ClaimantProvider() {
                @Override public String owner() { return OWNER; }
                @Override public int priority() { return 10; }
                @Override public boolean isAmplifier(ServerLevel level, BlockPos pos) {
                    return "AMPLIFIER_UNIT".equals(candidate.role(level, pos));
                }
                @Override public OptionalInt assessMaxAmplifiers(ServerLevel level, HubStructure hub) {
                    return candidate.assessAmplifierClaim(level, hub);
                }
            });
            HubStructures.acceptAdditional((l, p, b) ->
                    com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.hubBypass().allows("ae2lt")
                            && candidate.isComponent(l, p, b));
            HubStructures.listen(candidate);
        }catch(ReflectiveOperationException|LinkageError invalid){
            LoggerFactory.getLogger("AE2LpT/Tianshu").warn("No supported native TimeWheel ABI; default Lightning geometry retained.",invalid);
        }
    }
    private boolean isComponent(ServerLevel l,BlockPos p,BlockEntity ignored){
        return COMPONENTS.contains(role(l,p));
    }
    private String role(Level l,BlockPos p){return ((Enum<?>)call(api.component,null,l,p)).name();}
    @Override public void formed(ServerLevel l,HubStructure h){
        if(!com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.hubBypass().allows("ae2lt"))return;
        for(var p:h.members()) if(api.controller.isInstance(l.getBlockEntity(p))){
            retry.put(h,l.getGameTime());return;
        }
    }
    @Override public void tick(ServerLevel l,HubStructure h){
        if(!com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.hubBypass().allows("ae2lt"))return;
        try {
            tickMount(l,h);
        } catch(RuntimeException e) {
            // Disable just this candidate until its physical geometry changes; do not crash the world.
            retry.remove(h);
            try { detach(l,h,false); } catch(RuntimeException cleanup) { e.addSuppressed(cleanup); }
            LoggerFactory.getLogger("AE2LpT/Tianshu").error("Native Tianshu hub adaptation failed at {}",h.anchor(),e);
        }
    }
    private void tickMount(ServerLevel l,HubStructure h){
        Long next=retry.get(h);
        if(next==null || l.getGameTime()<next)return;
        retry.put(h,l.getGameTime()+20);
        var parts=find(l,h);
        var current=active.get(h);
        if(current!=null){
            if(parts==null || parts.controller!=current.parts.controller || parts.port!=current.parts.port){
                detach(l,h,false);
                return;
            }
            var lease=current.lease;
            if(lease.members().isEmpty()){
                var upgraded=HubCpu.tryUpgradeExternal(l,h,OWNER,HubTianshu::supportedOrdinary);
                if(upgraded!=null) lease=upgraded;
            }
            // Native controller itself compares profiles and defers reductions while real jobs run.
            var extras=extras(lease);
            if(parts.equals(current.parts) && lease==current.lease && extras.equals(current.extras))return;
            HubLightningAmplifiers.recordClaim(h,OWNER,parts.amplifierPositions);
            var update=new Mount(h,parts,lease,extras);
            active.put(h,update);byController.put(parts.controller,update);
            call(api.scanNow,parts.controller);
            return;
        }
        if(parts==null || !(boolean)call(api.nativeOwner,parts.controller))return;
        var owning=call(api.getPortController,parts.port);
        if(owning!=null && !parts.controller.getBlockPos().equals(owning))return;
        // Do not commandeer a working independently formed structure inside a large hub.
        // Our scan injection has not been enabled yet, so this is the original scanner.
        Object ordinary=call(api.nativeScan,null,l,parts.controller.getBlockPos(),parts.facing);
        if((boolean)call(api.scanFormed,ordinary) || (boolean)call(api.controllerFormed,parts.controller))return;
        var lease=HubCpu.tryExternal(l,h,OWNER,HubTianshu::supportedOrdinary);
        if(lease==null)return;
        HubLightningAmplifiers.recordClaim(h,OWNER,parts.amplifierPositions);
        var mount=new Mount(h,parts,lease,extras(lease));active.put(h,mount);byController.put(parts.controller,mount);
        call(api.scanNow,parts.controller);
        if(!(boolean)call(api.controllerFormed,parts.controller)) detach(l,h,false);
    }
    /** Real bytes and accelerator threads can be transferred while idle without copying inventories or job NBT. */
    private static boolean supportedOrdinary(CraftingBlockEntity member){
        return member.getClass()==CraftingBlockEntity.class ||
                member.getClass().getName().equals("com.example.ae2lightoptimizer.block.LoopIntegratedCpuBlockEntity");
    }
    @Override public void removed(ServerLevel l,HubStructure h,boolean unloading){retry.remove(h);detach(l,h,unloading);}
    private void detach(ServerLevel l,HubStructure h,boolean unloading){
        var m=active.remove(h);if(m==null)return;
        try{
            var c=m.parts.controller;
            if(!c.isRemoved() && c.getLevel()==l){
                call(api.persist,c);
                if(unloading)call(api.suspend,c);
                else call(api.deform,c);
            }
        }finally{
            byController.remove(m.parts.controller);
            HubLightningAmplifiers.releaseClaim(h,OWNER);
            HubCpu.releaseExternal(l,h,OWNER,unloading);
        }
    }
    private int maxAmplifiersForMain(String main){
        Object tier=call(api.tierFromName,null,main);
        Object computeTier=call(api.computeTierMethod,tier);
        return (int)call(api.maxAmplifierUnits,computeTier);
    }
    private BaseScan scanBase(ServerLevel l,HubStructure h){
        BlockEntity c=null,p=null;String main=null;int s=0,t=0;
        List<BlockPos> components=new ArrayList<>(),cores=new ArrayList<>(),patterns=new ArrayList<>(),seeds=new ArrayList<>();
        for(var pos:h.members()){
            if(!l.hasChunkAt(pos))return null;
            var real=l.getBlockEntity(pos);
            String role=role(l,pos);
            if(!COMPONENTS.contains(role) || "AMPLIFIER_UNIT".equals(role))continue;
            var imm=pos.immutable();
            components.add(imm);
            switch(role){
                case "CONTROLLER" -> {if(c!=null || !api.controller.isInstance(c=real))return null;}
                case "PORT" -> {if(p!=null || !api.port.isInstance(p=real))return null;}
                case "MAIN_BASELINE","MAIN_QUANTUM","MAIN_OVERLOAD","MAIN_MULTIDIMENSIONAL" -> {
                    if(main!=null)return null;
                    main=role.substring(5);cores.add(imm);
                }
                case "BLANK_UNIT" -> cores.add(imm);
                case "STORAGE_UNIT" -> {s++;cores.add(imm);}
                case "PARALLEL_UNIT" -> {t++;cores.add(imm);}
                case "CLOSED_LOOP_PATTERN_STORAGE" -> patterns.add(imm);
                case "CLOSED_LOOP_SEED_STORAGE" -> seeds.add(imm);
                default -> {}
            }
        }
        if(c==null||p==null||main==null||c.isRemoved()||p.isRemoved())return null;
        if("MULTIDIMENSIONAL".equals(main)?(s+t!=0):(s+t>26))return null;
        for(var pos:patterns) if(!unboundOrOwned(l,pos,p,api.patternOwner))return null;
        for(var pos:seeds) if(!unboundOrOwned(l,pos,p,api.seedOwner))return null;
        var facing=c.getBlockState().getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING);
        return new BaseScan(c,p,main,facing,List.copyOf(components),List.copyOf(cores),List.copyOf(patterns),List.copyOf(seeds),s,t);
    }
    private boolean canClaimBase(ServerLevel l,HubStructure h,BaseScan base){
        if(base==null || !retry.containsKey(h))return false;
        if(!(boolean)call(api.nativeOwner,base.controller))return false;
        var owning=call(api.getPortController,base.port);
        if(owning!=null && !base.controller.getBlockPos().equals(owning))return false;
        if(!active.containsKey(h)){
            Object ordinary=call(api.nativeScan,null,l,base.controller.getBlockPos(),base.facing);
            if((boolean)call(api.scanFormed,ordinary) || (boolean)call(api.controllerFormed,base.controller))return false;
        }
        return true;
    }
    private OptionalInt assessAmplifierClaim(ServerLevel l,HubStructure h){
        if(!com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.hubBypass().allows("ae2lt"))return OptionalInt.empty();
        var base=scanBase(l,h);
        if(!canClaimBase(l,h,base))return OptionalInt.empty();
        if("MULTIDIMENSIONAL".equals(base.main))return OptionalInt.of(0);
        int limit=Math.min(maxAmplifiersForMain(base.main),Math.max(0,26-base.storage-base.parallel));
        return OptionalInt.of(limit);
    }
    private HubSharedPartArbitration.CpuEligibility assessCpu(ServerLevel l,HubStructure h){
        if(!com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.hubBypass().allows("ae2lt"))return HubSharedPartArbitration.CpuEligibility.ineligible();
        if(!retry.containsKey(h))return HubSharedPartArbitration.CpuEligibility.ineligible();
        var parts=find(l,h);
        if(parts==null || !canClaimBase(l,h,new BaseScan(parts.controller,parts.port,parts.main,parts.facing,
                parts.components,parts.cores,parts.patterns,parts.seeds,parts.storage,parts.parallel))){
            return HubSharedPartArbitration.CpuEligibility.ineligible();
        }
        return HubSharedPartArbitration.CpuEligibility.eligible(hasPendingJobs(l,parts.controller));
    }
    private boolean hasPendingJobs(ServerLevel l,BlockEntity controller){
        Object pool=call(api.getPool,controller);
        if((boolean)call(api.hasPersistentState,pool))return true;
        if(api.savedDataGet==null || api.savedDataGetState==null || api.machineTypeTianshu==null || api.getMachineId==null)return false;
        try{
            Object data=api.savedDataGet.invoke(null,l);
            Object uuid=api.getMachineId.invoke(controller);
            if(data==null || uuid==null)return false;
            Object raw=api.savedDataGetState.invoke(data,api.machineTypeTianshu,uuid);
            if(raw instanceof CompoundTag tag && tag.get("CpuPool") instanceof CompoundTag cpuPool){
                return cpuPool.get("cpus") instanceof ListTag list && !list.isEmpty();
            }
            return false;
        }catch(ReflectiveOperationException ignored){
            return false;
        }
    }
    private Parts find(ServerLevel l,HubStructure h){
        var base=scanBase(l,h);
        if(base==null)return null;
        var allocation=HubLightningAmplifiers.resolve(l,h);
        var myAmps=allocation.owned(OWNER);
        var unassigned=allocation.unassigned();
        int effectiveAmps=myAmps.size()+unassigned.size();
        if("MULTIDIMENSIONAL".equals(base.main)?(effectiveAmps!=0)
                :(base.storage+base.parallel+effectiveAmps>26 || effectiveAmps>maxAmplifiersForMain(base.main))){
            return null;
        }
        var components=new ArrayList<>(base.baseComponents);
        var cores=new ArrayList<>(base.baseCores);
        for(var amp:myAmps){
            components.add(amp);
            cores.add(amp);
        }
        var componentSet=Set.copyOf(components);
        return new Parts(base.controller,base.port,base.main,base.facing,
                List.copyOf(components),List.copyOf(cores),base.patterns,base.seeds,
                List.copyOf(myAmps),componentSet,base.storage,base.parallel,myAmps.size());
    }
    private static boolean unboundOrOwned(ServerLevel level,BlockPos storage,BlockEntity port,Method owner){
        var be=level.getBlockEntity(storage);
        if(!owner.getDeclaringClass().isInstance(be))return false;
        var attached=call(owner,be);
        return attached==null || port.getBlockPos().equals(attached);
    }
    private static Mount current(Level level,BlockPos pos){
        return instance==null || !(level instanceof ServerLevel) || !level.hasChunkAt(pos)
                ? null : instance.byController.get(level.getBlockEntity(pos));
    }
    public static Boolean loadedOverride(Level level,BlockPos pos){
        var m=current(level,pos);if(m==null)return null;
        var h=m.hub;
        if(HubStructures.find((ServerLevel)level,pos)!=h)return false;
        var lo=h.anchor();var hi=h.max();
        for(int x=lo.getX()>>4;x<=hi.getX()>>4;x++)for(int z=lo.getZ()>>4;z<=hi.getZ()>>4;z++)
            if(!level.hasChunk(x,z))return false;
        return true;
    }
    private static Budget extras(HubCpu.ExternalLease lease){
        long bytes=0;
        int threads=0;
        for(var member:lease.members()){
            long b=Math.max(0,member.getStorageBytes());
            bytes=Long.MAX_VALUE-bytes<b?Long.MAX_VALUE:bytes+b;
            threads=(int)Math.min(Integer.MAX_VALUE,(long)threads+Math.max(0,member.getAcceleratorThreads()));
        }
        return new Budget(bytes,threads);
    }
    /** Called only for a mounted controller by the optional scanner bridge. */
    public static Object scanOverride(Level l,BlockPos p,Direction facing){
        var m=current(l,p);if(m==null || !Boolean.TRUE.equals(loadedOverride(l,p)))return null;
        var a=instance.api;var parts=m.parts;var h=m.hub;
        Object tier=call(a.tierFromName,null,parts.main);
        Object profile=call(a.calculate,null,tier,parts.storage,parts.parallel,parts.amplifiers);
        long bytes=(long)call(a.bytes,profile);
        int dispatch=(int)call(a.dispatch,profile);
        for(var member:m.lease.members()){
            if(member.isRemoved() || !l.hasChunkAt(member.getBlockPos()) || l.getBlockEntity(member.getBlockPos())!=member) return null;
        }
        bytes=Long.MAX_VALUE-bytes<m.extras.bytes?Long.MAX_VALUE:bytes+m.extras.bytes;
        dispatch=(int)Math.min(Integer.MAX_VALUE,(long)dispatch+m.extras.accelerators);
        if(!m.lease.members().isEmpty()) profile=create(a.profile,tier,parts.storage,parts.parallel,parts.amplifiers,bytes,
                dispatch,call(a.copies,profile),call(a.unbounded,profile),call(a.capped,profile));
        Object features=create(a.functions,parts.patterns.size(),parts.seeds.size());
        Object rs=create(a.result,p,facing,h.memberBound(parts.componentSet,false),
                h.memberBound(parts.componentSet,true),parts.port.getBlockPos(),
                parts.components,parts.cores,parts.patterns,parts.seeds,profile,features);
        return create(a.attempt,rs,List.of());
    }
    /** Native rectangle cleanup must never paint/detach the hub shell or a non-Tianshu/foreign-owned block. */
    public static boolean skipNativePaint(BlockEntity controller,BlockPos pos){
        if(instance==null)return false;
        var mount=instance.byController.get(controller);
        if(mount==null)return false;
        var level=controller.getLevel();
        return level==null || !level.hasChunkAt(pos) || !mount.parts.componentSet.contains(pos);
    }
    private static final class Api{
        final Class<?> controller=type("blockentity.TianshuSupercomputerControllerBlockEntity"),
                port=type("blockentity.TianshuSupercomputerPortBlockEntity"),
                tier=type("logic.tianshu.CpuMainCoreTier"),
                computeTier=type("logic.compute.ComputeTier"),
                poolType=type("crafting.timewheel.TimeWheelCraftingCpuPool"),
                p=type("logic.tianshu.CpuInternalCoreProfile"),
                f=type("logic.tianshu.TianshuFunctionProfile"),
                r=type("logic.tianshu.TianshuMultiblockScanResult"),
                at=type("logic.tianshu.TianshuMultiblockScanAttempt"),
                scan=type("logic.tianshu.TianshuMultiblockScanner");
        final Method component=scan.getMethod("componentAt",Level.class,BlockPos.class),
                nativeScan=scan.getMethod("scan",Level.class,BlockPos.class,Direction.class),
                scanFormed=at.getMethod("formed"),controllerFormed=controller.getMethod("isFormed"),
                nativeOwner=controller.getMethod("isPersistentStateOwner"),getPortController=port.getMethod("getControllerPos"),
                patternOwner=type("blockentity.TianshuPatternStorageBlockEntity").getMethod("getPortPos"),
                seedOwner=type("blockentity.TianshuSeedStorageBlockEntity").getMethod("getPortPos"),
                tierFromName=tier.getMethod("valueOf",String.class),
                computeTierMethod=tier.getMethod("computeTier"),
                maxAmplifierUnits=computeTier.getMethod("maxAmplifierUnits"),
                getPool=controller.getMethod("getTimeWheelCraftingCpuPool"),
                hasPersistentState=poolType.getMethod("hasPersistentState"),
                calculate=type("logic.tianshu.CpuInternalCoreCalculator").getMethod("calculate",tier,int.class,int.class,int.class),
                bytes=p.getMethod("storageBytes"),dispatch=p.getMethod("successfulDispatchesPerTick"),copies=p.getMethod("maxCopiesPerTick"),
                unbounded=p.getMethod("unboundedBatch"),capped=p.getMethod("parallelCapped"),scanNow=controller.getMethod("scanNow"),
                persist=controller.getMethod("persistRuntimeStateIfChanged"),suspend=privateMethod(controller,"suspendForUnloadedChunks"),
                deform=privateMethod(controller,"deform");
        final Method savedDataGet, savedDataGetState, getMachineId;
        final Object machineTypeTianshu;
        final Constructor<?> profile=p.getConstructor(tier,int.class,int.class,int.class,long.class,int.class,long.class,boolean.class,boolean.class),
                functions=f.getConstructor(int.class,int.class),
                result=r.getConstructor(BlockPos.class,Direction.class,BlockPos.class,BlockPos.class,BlockPos.class,List.class,List.class,List.class,List.class,p,f),
                attempt=at.getConstructor(r,List.class);
        Api() throws ReflectiveOperationException{
            Method sdGet=null, sdGetState=null, machId=null; Object mtTianshu=null;
            try{
                var sd=type("logic.persistence.ControllerMachineStateSavedData");
                var mt=Class.forName("com.moakiee.ae2lt.logic.persistence.ControllerMachineStateSavedData$MachineType");
                sdGet=sd.getMethod("get",ServerLevel.class);
                sdGetState=sd.getMethod("getState",mt,UUID.class);
                mtTianshu=Enum.valueOf(mt.asSubclass(Enum.class),"TIANSHU");
                machId=controller.getMethod("getMachineId");
            }catch(ReflectiveOperationException ignored){}
            savedDataGet=sdGet; savedDataGetState=sdGetState; machineTypeTianshu=mtTianshu; getMachineId=machId;
        }
        private static Class<?> type(String tail) throws ClassNotFoundException{return Class.forName("com.moakiee.ae2lt."+tail);}
        private static Method privateMethod(Class<?> c,String n) throws ReflectiveOperationException{
            var m=c.getDeclaredMethod(n);m.setAccessible(true);return m;
        }
    }
    private static Object create(Constructor<?> c,Object... args){
        try{return c.newInstance(args);}catch(ReflectiveOperationException e){throw new IllegalStateException("native TimeWheel scan result",e);}
    }
    private static Object call(Method method,Object instance,Object... args){
        try{return method.invoke(instance,args);}catch(ReflectiveOperationException e){
            throw new IllegalStateException("native TimeWheel call: "+method.getName(),e);
        }
    }
}