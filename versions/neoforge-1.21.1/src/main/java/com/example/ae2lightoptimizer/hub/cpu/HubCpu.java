package com.example.ae2lightoptimizer.hub.cpu;

import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.events.GridCraftingCpuChange;
import appeng.blockentity.crafting.CraftingBlockEntity;
import appeng.me.cluster.MBCalculator;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import com.example.ae2lightoptimizer.hub.HubSharedPartArbitration;
import com.example.ae2lightoptimizer.hub.HubStructure;
import com.example.ae2lightoptimizer.hub.HubStructures;
import com.example.ae2lightoptimizer.hub.network.HubNetwork;
import com.example.ae2lightoptimizer.mixin.HubCpuClusterInvoker;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/** A hub's ordinary CPU members form one real AE2 cluster. No separate job scheduler. */
public final class HubCpu implements HubStructures.Listener {
    private record Active(CraftingCPUCluster cluster, CraftingBlockEntity core, List<CraftingBlockEntity> members) {}
    private static final Map<HubStructure, Active> active = new IdentityHashMap<>();
    private final Map<HubStructure, List<BlockPos>> candidates = new IdentityHashMap<>();
    private final Set<HubStructure> blockedRestores=Collections.newSetFromMap(new IdentityHashMap<>());
    private static final Set<CraftingCPUCluster> hydrating=Collections.newSetFromMap(new IdentityHashMap<>());
    private static final Map<CraftingBlockEntity, Active> managed = new IdentityHashMap<>();
    private static final Map<CraftingCPUCluster, Boolean> connected = new IdentityHashMap<>();

    /** A native addon may own the only scheduler, but never the inventories of its real members.
     * Refuse a hand-off if any native CPU has work, saved jobs, or members outside this hub.
     * Actual byte/co-processor integration is the caller's responsibility, not a UI total. */
    public record ExternalLease(String owner,List<CraftingBlockEntity> members) {}
    public interface ExternalCandidate {
        String owner();
        int priority();
        HubSharedPartArbitration.CpuEligibility assess(ServerLevel level, HubStructure hub);
    }
    private static final List<ExternalCandidate> externalCandidates = new ArrayList<>();
    private static final Map<HubStructure,Map<String,ExternalLease>> delegates=new IdentityHashMap<>();
    private static final Map<HubStructure,String> sharedOwner=new IdentityHashMap<>();
    private static final Map<CraftingBlockEntity,ExternalLease> delegatedMembers=new IdentityHashMap<>();
    public static void registerExternalCandidate(ExternalCandidate candidate){
        for(int i=0;i<externalCandidates.size();i++){
            if(externalCandidates.get(i).owner().equals(candidate.owner())){
                externalCandidates.set(i,candidate);
                return;
            }
        }
        externalCandidates.add(candidate);
    }
    public static String externalOwner(HubStructure hub){return sharedOwner.get(hub);}
    public static String memberOwner(CraftingBlockEntity member){
        var lease=delegatedMembers.get(member);
        return lease==null?null:lease.owner();
    }
    private static String resolveWinner(ServerLevel level,HubStructure hub,String requesterOwner){
        var claimants=new ArrayList<HubSharedPartArbitration.CpuClaimant>();
        boolean seenRequester=false;
        for(var candidate:externalCandidates){
            var eligibility=candidate.assess(level,hub);
            if(candidate.owner().equals(requesterOwner)){
                seenRequester=true;
                claimants.add(new HubSharedPartArbitration.CpuClaimant(
                        candidate.owner(),eligibility.hasPendingJobs(),candidate.priority()));
            }else if(eligibility.eligible()){
                claimants.add(new HubSharedPartArbitration.CpuClaimant(
                        candidate.owner(),eligibility.hasPendingJobs(),candidate.priority()));
            }
        }
        if(!seenRequester){
            claimants.add(new HubSharedPartArbitration.CpuClaimant(requesterOwner,false,Integer.MAX_VALUE));
        }
        return HubSharedPartArbitration.resolveCpuLeaseOwner(sharedOwner.get(hub),claimants);
    }
    public static ExternalLease tryExternal(ServerLevel level,HubStructure hub,String owner,
            Predicate<CraftingBlockEntity> supported){
        var byOwner=delegates.get(hub);
        if(byOwner!=null){
            var already=byOwner.get(owner);
            if(already!=null)return already;
        }
        if(HubStructures.find(level,hub.anchor())!=hub || MBCalculator.isModificationInProgress())return null;
        String winner=resolveWinner(level,hub,owner);
        if(!owner.equals(winner)){
            var emptyLease=new ExternalLease(owner,List.of());
            delegates.computeIfAbsent(hub,k->new LinkedHashMap<>()).put(owner,emptyLease);
            return emptyLease;
        }
        return acquireSharedMembers(level,hub,owner,supported);
    }
    public static ExternalLease tryUpgradeExternal(ServerLevel level,HubStructure hub,String owner,
            Predicate<CraftingBlockEntity> supported){
        var byOwner=delegates.get(hub);
        var current=byOwner==null?null:byOwner.get(owner);
        if(current==null || !current.members().isEmpty() || sharedOwner.containsKey(hub))return null;
        if(HubStructures.find(level,hub.anchor())!=hub || MBCalculator.isModificationInProgress())return null;
        if(!owner.equals(resolveWinner(level,hub,owner)))return null;
        var upgraded=acquireSharedMembers(level,hub,owner,supported);
        if(upgraded==null || upgraded.members().isEmpty())return null;
        return upgraded;
    }
    private static ExternalLease acquireSharedMembers(ServerLevel level,HubStructure hub,String owner,
            Predicate<CraftingBlockEntity> supported){
        var currentShared=sharedOwner.get(hub);
        if(currentShared!=null && !currentShared.equals(owner))return null;
        var members=new ArrayList<CraftingBlockEntity>();
        var clusters=Collections.newSetFromMap(new IdentityHashMap<CraftingCPUCluster,Boolean>());
        for(var pos:hub.members()){
            if(!level.hasChunkAt(pos))return null;
            var rawBe = level.getBlockEntity(pos);
            if(!isVanillaPathCpuMember(rawBe))continue;
            var be = (CraftingBlockEntity) rawBe;
            if(!supported.test(be)||be.getPreviousState()!=null
                || ((HubCpuMemberAccess)be).ae2lpt$holdsHubCheckpoint() || delegatedMembers.containsKey(be))return null;
            members.add(be);
            if(be.getCluster()!=null)clusters.add(be.getCluster());
        }
        var normal=active.get(hub);
        if(normal!=null)clusters.add(normal.cluster());
        for(var cluster:clusters){
            if(cluster.isBusy()||HubSplitGuard.active(cluster)||!cluster.craftingLogic.getInventory().list.isEmpty())return null;
            var iter=cluster.getBlockEntities();while(iter.hasNext())if(!members.contains(iter.next()))return null;
        }
        var lease=new ExternalLease(owner,List.copyOf(members));
        delegates.computeIfAbsent(hub,k->new LinkedHashMap<>()).put(owner,lease);
        for(var m:members)delegatedMembers.put(m,lease);
        sharedOwner.put(hub,owner);
        try{
            if(normal!=null)forget(hub,normal);
            for(var cluster:clusters)if(!cluster.isDestroyed())cluster.destroy();
            for(var m:members)announce(m.getGridNode());
        }catch(RuntimeException|Error ex){
            var map=delegates.get(hub);
            if(map!=null){map.remove(owner,lease);if(map.isEmpty())delegates.remove(hub);}
            sharedOwner.remove(hub,owner);
            for(var m:members)delegatedMembers.remove(m,lease);
            throw ex;
        }
        return lease;
    }
    public static void releaseExternal(ServerLevel level,HubStructure h,String owner,boolean unloading){
        var byOwner=delegates.get(h);if(byOwner==null)return;
        var lease=byOwner.remove(owner);if(lease==null)return;
        if(byOwner.isEmpty())delegates.remove(h);
        sharedOwner.remove(h,owner);
        for(var m:lease.members())delegatedMembers.remove(m,lease);
        if(!unloading)for(var m:lease.members()){
            if(level.hasChunkAt(m.getBlockPos()) && level.getBlockEntity(m.getBlockPos())==m) {
                m.updateMultiBlock(m.getBlockPos());announce(m.getGridNode());
            }
        }
    }
    public static boolean clusterConnected(CraftingCPUCluster cluster) {
        return connected.getOrDefault(cluster, true);
    }

    private static HubNetwork.Pool connectedPool(CraftingBlockEntity member) {
        var node = member.getGridNode();
        if (node == null) return null;
        var pool = HubNetwork.memberPool(node);
        if (pool == null || pool.demand() == null || pool.demand().getGrid() != node.getGrid()) return null;
        return pool;
    }

    public static void register() { HubStructures.listen(new HubCpu()); }
    public static boolean owns(CraftingBlockEntity block) { return managed.containsKey(block) || delegatedMembers.containsKey(block); }

    private static final ClassValue<Boolean> VANILLA_PATH_CPU = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            for (Class<?> cur = type; cur != null && cur != CraftingBlockEntity.class; cur = cur.getSuperclass()) {
                try {
                    for (var method : cur.getDeclaredMethods()) {
                        String name = method.getName();
                        var params = method.getParameterTypes();
                        if ((name.equals("isFormed") && params.length == 0)
                                || (name.equals("updateMultiBlock") && params.length == 1 && params[0] == BlockPos.class)
                                || (name.equals("openMenu") && params.length == 1
                                    && net.minecraft.world.entity.player.Player.class.isAssignableFrom(params[0]))) {
                            return false;
                        }
                    }
                    continue;
                } catch (LinkageError ignored) {
                }
                if (hasCustomCpuMethodViaAsm(cur)) {
                    return false;
                }
            }
            return true;
        }
    };

    private static boolean hasCustomCpuMethodViaAsm(Class<?> cur) {
        var loader = cur.getClassLoader();
        if (loader == null) return false;
        String resource = cur.getName().replace('.', '/') + ".class";
        try (var in = loader.getResourceAsStream(resource)) {
            if (in == null) return false;
            final boolean[] found = new boolean[1];
            new ClassReader(in).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public MethodVisitor visitMethod(int access, String name, String desc, String sig, String[] ex) {
                    if (found[0]) return null;
                    if ("isFormed".equals(name) && desc.startsWith("()")) {
                        found[0] = true;
                    } else if ("updateMultiBlock".equals(name) && desc.startsWith("(Lnet/minecraft/core/BlockPos;)")) {
                        found[0] = true;
                    } else if ("openMenu".equals(name)) {
                        var args = org.objectweb.asm.Type.getArgumentTypes(desc);
                        if (args.length == 1 && args[0].getSort() == org.objectweb.asm.Type.OBJECT) {
                            try {
                                Class<?> pCls = Class.forName(args[0].getClassName(), false, loader);
                                if (net.minecraft.world.entity.player.Player.class.isAssignableFrom(pCls)) {
                                    found[0] = true;
                                }
                            } catch (ClassNotFoundException | LinkageError ignored) {
                            }
                        }
                    }
                    return null;
                }
            }, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            return found[0];
        } catch (IOException | LinkageError ignored) {
            return false;
        }
    }

    /** Only vanilla-style crafting unit blocks (AE2 and standard capacity/co-processor extensions) merge into one hub CPU. */
    public static boolean isVanillaPathCpuClass(Class<?> cls) {
        if (cls == null || !CraftingBlockEntity.class.isAssignableFrom(cls)) return false;
        if (cls == CraftingBlockEntity.class || com.example.ae2lightoptimizer.block.LoopIntegratedCpuBlockEntity.class.isAssignableFrom(cls)) {
            return true;
        }
        return VANILLA_PATH_CPU.get(cls);
    }

    public static boolean isVanillaPathCpuMember(net.minecraft.world.level.block.entity.BlockEntity be) {
        if (be == null || be.isRemoved() || !(be instanceof CraftingBlockEntity)) return false;
        return isVanillaPathCpuClass(be.getClass());
    }

    public static Set<CraftingBlockEntity> discover(IGrid grid, Set<CraftingBlockEntity> original) {
        Set<CraftingBlockEntity> result = original;
        for (var value : active.values()) {
            var node = value.core().getGridNode();
            if (!value.cluster().isDestroyed() && !hydrating.contains(value.cluster()) && node != null && node.getGrid() == grid
                    && !original.contains(value.core())) {
                if (result == original) result = new LinkedHashSet<>(original);
                result.add(value.core());
            }
        }
        return result;
    }

    @Override
    public void formed(ServerLevel level, HubStructure hub) {
        var positions = new ArrayList<BlockPos>();
        for (var pos : hub.members()) if (level.hasChunkAt(pos)
                && isVanillaPathCpuMember(level.getBlockEntity(pos))) {
            positions.add(pos.immutable());
        }
        if (!positions.isEmpty()) candidates.put(hub, List.copyOf(positions));
    }

    @Override
    public void tick(ServerLevel level, HubStructure hub) {
        if(sharedOwner.containsKey(hub)||blockedRestores.contains(hub))return;
        var positions = candidates.get(hub);
        if (positions == null) return;
        var existing = active.get(hub);
        if (existing != null) {
            if (!existing.cluster().isDestroyed()) {
                var pool = connectedPool(existing.core());
                boolean allConnected = pool != null;
                if (allConnected) {
                    for (var member : existing.members()) {
                        if (connectedPool(member) != pool) {
                            allConnected = false;
                            break;
                        }
                    }
                }
                connected.put(existing.cluster(), allConnected);
                return;
            }
            forget(hub, existing);
        }
        // Wait for channel integration to attach the real member nodes; never claim unrelated CPU nodes.
        if (MBCalculator.isModificationInProgress()) return;
        var members = new ArrayList<CraftingBlockEntity>();
        var oldClusters = Collections.newSetFromMap(new IdentityHashMap<CraftingCPUCluster, Boolean>());
        HubNetwork.Pool pool = null;
        for (BlockPos pos : positions) {
            if (!level.hasChunkAt(pos)) return;
            var rawBe = level.getBlockEntity(pos);
            if (!isVanillaPathCpuMember(rawBe)) continue;
            var member = (CraftingBlockEntity) rawBe;
            if (delegatedMembers.containsKey(member)) return;
            var attached = connectedPool(member);
            if (attached == null) return;
            if (pool == null) pool = attached;
            else if (pool != attached) return;
            members.add(member);
            if (member.getCluster() != null) oldClusters.add(member.getCluster());
        }
        if (members.isEmpty()) return;
        // Never steal members or redistribute work from a running pre-existing CPU.
        for (var old : oldClusters) {
            if (old.isBusy() || HubSplitGuard.active(old) || !old.craftingLogic.getInventory().list.isEmpty()) return;
            var iter = old.getBlockEntities();
            while (iter.hasNext()) if (!members.contains(iter.next())) return;
        }
        var savedOwners = members.stream().filter(m -> saved(m) != null).toList();
        if (savedOwners.size() > 1) return; // Never choose between two potentially real saved jobs.
        var core = savedOwners.isEmpty() ? members.getFirst() : savedOwners.getFirst();
        var checkpoint=saved(core);
        boolean split=HubSplitGuard.isSplitCheckpoint(checkpoint);
        var access=(HubCpuMemberAccess)core;
        if(split){
            checkpoint=checkpoint.copy();
            if(!HubSplitGuard.available()){
                access.ae2lpt$retainHubCheckpoint(checkpoint);
                blockRestore(hub,"native Split CPU dependency is unavailable",null);
                return;
            }
            // Vanilla done() consumes PreviousState. Keep the authoritative source separately,
            // and restore once the new master has its actual grid and its complete geometry.
            access.ae2lpt$retainHubCheckpoint(checkpoint);
            core.setPreviousState(null);
        }
        for (var old : oldClusters) old.destroy();

        var clusterPositions = members.stream().map(CraftingBlockEntity::getBlockPos).toList();
        var cluster = new CraftingCPUCluster(hub.memberBound(clusterPositions, false), hub.memberBound(clusterPositions, true));
        var state = new Active(cluster, core, List.copyOf(members));
        active.put(hub, state);
        connected.put(cluster, !split);
        if(split)hydrating.add(cluster);
        for (var member : members) managed.put(member, state);
        MBCalculator.setModificationInProgress(cluster);
        try {
            for (var member : members) {
                member.setCoreBlock(member == core);
                member.updateStatus(cluster);
                ((HubCpuClusterInvoker) (Object) cluster).ae2lpt$addHubMember(member);
            }
            ((HubCpuClusterInvoker) (Object) cluster).ae2lpt$finishHubCpu();
            if(split){
                var node=core.getGridNode();
                if(node==null || cluster.getGrid()!=node.getGrid()
                        || !HubSplitGuard.restore(cluster,checkpoint,level.registryAccess()))
                    throw new IllegalStateException("native job IDs and reservations did not round-trip");
                connected.put(cluster,true);
            }
            access.ae2lpt$clearHubCheckpoint();
            core.saveChanges();
        } catch (RuntimeException ex) {
            if(split){
                // No grid tick has processed this tentative restore. Do not refund a
                // partially restored duplicate into the world while the original is retained.
                access.ae2lpt$retainHubCheckpoint(checkpoint);
                for(var member:members)((HubCpuMemberAccess)member).ae2lpt$detachHubCpu(cluster);
                try{
                    HubSplitGuard.destroyCheckpointed(cluster);
                    forget(hub,state);
                }catch(RuntimeException cleanup){
                    // Even an addon cleanup fault must never reopen the tentative scheduler.
                    ex.addSuppressed(cleanup);
                    forget(hub,state);
                    connected.put(cluster,false);
                }
                blockRestore(hub,"original jobs and inventory retained; restore did not verify",ex);
                return;
            }
            forget(hub, state);
            cluster.destroy();
            throw ex;
        } finally {
            hydrating.remove(cluster);
            MBCalculator.setModificationInProgress(null);
        }
        announce(core.getGridNode());
    }

    @Override
    public void removed(ServerLevel level, HubStructure hub, boolean unloading) {
        candidates.remove(hub);
        blockedRestores.remove(hub);
        var current = active.get(hub);
        if (current == null) return;
        var node = current.core().getGridNode();
        if (!current.cluster().isDestroyed()) {
            if (unloading) {
                ((HubCpuMemberAccess) current.core()).ae2lpt$checkpointHubCpu(current.cluster(), level);
                for (var member : current.members()) {
                    ((HubCpuMemberAccess) member).ae2lpt$detachHubCpu(current.cluster());
                }
            } else {
                current.core().breakCluster();
            }
            if(unloading) HubSplitGuard.destroyCheckpointed(current.cluster());
            else current.cluster().destroy();
        }
        forget(hub, current);
        announce(node);
        if (!unloading) for (var member : current.members()) {
            if (level.hasChunkAt(member.getBlockPos()) && level.getBlockEntity(member.getBlockPos()) == member) {
                member.updateMultiBlock(member.getBlockPos());
            }
        }
    }

    @Override public void afterRemoved(ServerLevel level,HubStructure hub,boolean unloading){
        // Normally the addon releases this after its native save/deform has completed.
        // The fallback only releases our lease and cannot cancel an external native job.
        var left=delegates.get(hub);
        if(left!=null)for(var owner:List.copyOf(left.keySet()))releaseExternal(level,hub,owner,unloading);
    }

    private static net.minecraft.nbt.CompoundTag saved(CraftingBlockEntity member){
        var nativeCopy=((HubCpuMemberAccess)member).ae2lpt$getHubCheckpoint();
        return nativeCopy!=null?nativeCopy:member.getPreviousState();
    }
    private void blockRestore(HubStructure hub,String reason,Throwable cause){
        blockedRestores.add(hub);
        org.slf4j.LoggerFactory.getLogger("AE2LpT/HubCpu")
                .error("Split CPU has been left offline at {}: {}",hub.anchor(),reason,cause);
    }
    private static void forget(HubStructure h, Active entry) {
        active.remove(h, entry);
        connected.remove(entry.cluster());
        for (var member : entry.members()) managed.remove(member, entry);
    }
    private static void announce(IGridNode node) {
        if (node != null) node.getGrid().postEvent(new GridCraftingCpuChange(node));
    }
}