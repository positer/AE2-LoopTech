package com.example.ae2lightoptimizer.hub;

import appeng.api.AECapabilities;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.api.parts.IPartHost;
import appeng.me.helpers.IGridConnectedBlockEntity;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/** World-thread authority for formation. Does not persist duplicate blocks/inventories or load chunks.
 * Only loaded frame positions are considered as prospective minimum corners. The three edge lengths are identified from frame corners before inspecting the volume. */
public final class HubStructures {
    private static final org.slf4j.Logger LOG=org.slf4j.LoggerFactory.getLogger("ae2lpt/integration-hub");
    public interface Listener {
        default void formed(ServerLevel level, HubStructure cube) {}
        default void removed(ServerLevel level, HubStructure cube) {}
        default void removed(ServerLevel level, HubStructure cube, boolean unloading) { removed(level,cube); }
        default void afterRemoved(ServerLevel level,HubStructure cube,boolean unloading) {}
        default void tick(ServerLevel level, HubStructure cube) {}
    }
    public interface AdditionalMember { boolean accepts(ServerLevel level,BlockPos pos,BlockEntity block); }
    private static final List<Listener> listeners=new ArrayList<>();
    private static final List<AdditionalMember> adapters=new ArrayList<>();
    public static void listen(Listener l){listeners.add(l);}
    public static void acceptAdditional(AdditionalMember a){adapters.add(a);}
    private record MemberIdentity(net.minecraft.world.level.block.Block block,java.lang.ref.WeakReference<BlockEntity> be) {}
    private static final class State {
        // Spread expensive full-volume validation across ticks, rather than validating all
        // 13^3 hubs in the world on the same server tick.
        final List<Set<BlockPos>> frames = new ArrayList<>(20);
        final Set<BlockPos> paint=new HashSet<>(), changed=new HashSet<>();
        State(){for(int i=0;i<20;i++)frames.add(new HashSet<>());}
        final Map<BlockPos,HubStructure> lookup=new HashMap<>(), formed=new HashMap<>();
        final Map<BlockPos,Long> retryAfter=new HashMap<>();
        final Set<BlockPos> online=new HashSet<>();
        // A replacement by the same kind of block must also tear down its predecessor's node.
        final Map<BlockPos,List<MemberIdentity>> identities=new HashMap<>();
    }
    private static final Map<ServerLevel,State> worlds=new WeakHashMap<>();
    private static State state(ServerLevel l){return worlds.computeIfAbsent(l,k->new State());}
    private static int slot(BlockPos p){return Math.floorMod(31*p.getX()+17*p.getY()+p.getZ(),20);}
    /** Pure ticket/future query: unlike level.getBlockState/getBlockEntity, this cannot
     * add an UNKNOWN access ticket. A structure must not keep itself or its neighbor
     * chunks awake after the last player/chunk-loader ticket goes away. */
    private static boolean simulating(ServerLevel l,int x,int z){
        return l.getChunkSource().isPositionTicking(net.minecraft.world.level.ChunkPos.pack(x,z));
    }
    private static boolean simulating(ServerLevel l,BlockPos anchor,BlockPos far){
        int maxX=far.getX()>>4,maxZ=far.getZ()>>4;
        for(int x=anchor.getX()>>4;x<=maxX;x++)for(int z=anchor.getZ()>>4;z<=maxZ;z++)
            if(!simulating(l,x,z))return false;
        return true;
    }
    private static boolean is(ServerLevel l,BlockPos p,HubBlock.Kind k) {
        return simulating(l,p.getX()>>4,p.getZ()>>4) && l.hasChunkAt(p) && l.getBlockState(p).getBlock() instanceof HubBlock b && b.kind==k;
    }
    public static void loaded(ServerLevel l,HubBlockEntity be) {
        var p=be.getBlockPos().immutable();var idx=state(l);
        // Commands/worldgen bypass BlockPlaceContext. Reconcile the local six-direction state
        // exactly once when the BE becomes ready (without force-loading neighbors).
        var original=l.getBlockState(p);
        if(original.getBlock() instanceof HubBlock){
            var joined=original;
            for(var d:net.minecraft.core.Direction.values()) {
                var n=p.relative(d);
                if(l.hasChunkAt(n)) {
                    var adj=l.getBlockState(n);
                    joined=HubVisualLinks.neighbor(joined,d,adj);
                    if(adj.getBlock() instanceof HubBlock){
                        var other=HubVisualLinks.neighbor(adj,d.getOpposite(),original);
                        if(other!=adj)l.setBlock(n,other,2);
                    }
                }
            }
            if(joined!=original)l.setBlock(p,joined,2);
        }
        // AE2 can deliver onReady before the chunk starts ticking. Remember the frame now:
        // a second ready callback on entering simulation is not guaranteed. inspect() still requires
        // the whole volume to be ticking, and unloaded() removes this entry.
        if (original.getBlock() instanceof HubBlock frame && frame.kind == HubBlock.Kind.FRAME)
            idx.frames.get(slot(p)).add(p);
        if(be.getBlockState().hasProperty(HubBlock.FORMED) && be.getBlockState().getValue(HubBlock.FORMED)) idx.paint.add(p);
    }
    public static void unloaded(ServerLevel l,HubBlockEntity be,boolean unloading) {
        var idx=worlds.get(l);if(idx==null)return;
        var p=be.getBlockPos();idx.frames.get(slot(p)).remove(p);idx.retryAfter.remove(p);
        var found=idx.lookup.get(p);
        if(found!=null) remove(l,idx,found,unloading);
    }
    /** Fast read for UI/network/crafting; never probes neighbors or force-loads a chunk. */
    public static @Nullable HubStructure find(ServerLevel l,BlockPos p) {
        var idx=worlds.get(l);return idx==null?null:idx.lookup.get(p);
    }
    /** O(1) steady-state read for automation. A pending block event is checked before the first
     * mutation. Do not clear the pending marker on success: BreakEvent can run before the block
     * actually disappears, so the next server tick must still validate the post-event world. */
    public static @Nullable HubStructure findForIO(ServerLevel l,BlockPos p) {
        var idx=worlds.get(l); if(idx==null)return null;
        var h=idx.lookup.get(p);
        return h!=null && idx.changed.contains(h.anchor()) ? validateForAction(l,p) : h;
    }
    /** Strict boundary for player actions: cached geometry alone must not authorize a remote GUI or write. */
    public static @Nullable HubStructure validateForAction(ServerLevel l,BlockPos pos) {
        HubStructure h=find(l,pos);
        if(h==null)return null;
        var idx=worlds.get(l);
        if(!simulating(l,h.anchor(),h.max())){remove(l,idx,h,true);return null;}
        var now=inspect(l,h.anchor());
        if(now!=null && sameMembers(l,idx,h,now))return h;
        remove(l,idx,h,false);
        return null;
    }
    public static void onBreak(net.neoforged.neoforge.event.level.BlockEvent.NeighborNotifyEvent e){ markChanged(e); }
    public static void onPlace(net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent e){ markChanged(e); }
    private static void markChanged(net.neoforged.neoforge.event.level.BlockEvent e){
        if(e.getLevel() instanceof ServerLevel l) {
            var idx=worlds.get(l); if(idx==null)return;
            var h=idx.lookup.get(e.getPos()); if(h!=null)idx.changed.add(h.anchor());
        }
    }
    private static boolean member(ServerLevel l,BlockPos p,BlockEntity be) {
        if(be instanceof HubBlockEntity || be instanceof IPartHost || (be!=null && be.isRemoved())) return false;
        if(be != null && (be instanceof IGridConnectedBlockEntity || be instanceof IInWorldGridNodeHost ||
                l.getCapability(AECapabilities.IN_WORLD_GRID_NODE_HOST,p)!=null)) return true;
        for(var a:adapters) if(a.accepts(l,p,be))return true;
        return false;
    }
    private static boolean upperHalf(ServerLevel level, BlockPos position) {
        var state = level.getBlockState(position);
        var half = BlockStateProperties.DOUBLE_BLOCK_HALF;
        if (!state.hasProperty(half) || state.getValue(half) != DoubleBlockHalf.UPPER) return false;
        var lower = position.below();
        var base = level.getBlockState(lower);
        return base.is(state.getBlock()) && base.getValue(half) == DoubleBlockHalf.LOWER
                && member(level, lower, level.getBlockEntity(lower));
    }
    private static int edgeLength(ServerLevel level, BlockPos anchor, Direction edge,
            Direction adjoiningA, Direction adjoiningB) {
        for (int distance = 1; distance < HubBounds.MAX; distance++) {
            var pos = anchor.relative(edge, distance);
            if (!is(level, pos, HubBlock.Kind.FRAME)) return 0;
            if (is(level, pos.relative(adjoiningA), HubBlock.Kind.FRAME)
                    && is(level, pos.relative(adjoiningB), HubBlock.Kind.FRAME)) {
                return distance + 1;
            }
        }
        return 0;
    }

    static @Nullable HubStructure inspect(ServerLevel level, BlockPos anchor) {
        if (!is(level, anchor, HubBlock.Kind.FRAME)) return null;
        int xLength = edgeLength(level, anchor, Direction.EAST, Direction.UP, Direction.SOUTH);
        int yLength = edgeLength(level, anchor, Direction.UP, Direction.EAST, Direction.SOUTH);
        int zLength = edgeLength(level, anchor, Direction.SOUTH, Direction.EAST, Direction.UP);
        if (!HubBounds.accepts(xLength, yLength, zLength)) return null;
        int lastX = xLength - 1, lastY = yLength - 1, lastZ = zLength - 1;
        var far = anchor.offset(lastX, lastY, lastZ);
        if (level.isOutsideBuildHeight(anchor) || level.isOutsideBuildHeight(far)
                || !simulating(level, anchor, far)) return null;
        for (int cx = anchor.getX() >> 4; cx <= far.getX() >> 4; cx++) {
            for (int cz = anchor.getZ() >> 4; cz <= far.getZ() >> 4; cz++) {
                if (!level.hasChunk(cx, cz)) return null;
            }
        }

        var members = new ArrayList<BlockPos>();
        for (int x = 0; x <= lastX; x++) for (int y = 0; y <= lastY; y++) for (int z = 0; z <= lastZ; z++) {
            var pos = anchor.offset(x, y, z);
            int planes = HubBounds.planes(x, y, z, lastX, lastY, lastZ);
            var state = level.getBlockState(pos);
            if (state.isAir()) return null;
            if (state.getBlock() instanceof HubBlock hubBlock) {
                var expected = switch (planes) {
                    case 0 -> HubBlock.Kind.PLACEHOLDER;
                    case 1 -> HubBlock.Kind.GLASS;
                    default -> HubBlock.Kind.FRAME;
                };
                if (hubBlock.kind != expected) return null;
            } else if (planes >= 2) {
                return null;
            } else if (y == 0 || !upperHalf(level, pos)) {
                if (!member(level, pos, level.getBlockEntity(pos))) return null;
                members.add(pos);
            }
        }
        return new HubStructure(anchor, xLength, yLength, zLength, members);
    }

    private static Iterable<BlockPos> volume(HubStructure hub) {
        return BlockPos.betweenClosed(hub.anchor(), hub.max());
    }
    private static void remove(ServerLevel l, State idx,HubStructure h, boolean unloading) {
        if(!idx.formed.remove(h.anchor(),h))return;
        com.example.ae2lightoptimizer.hub.light.HubLighting.change(l,h,false);
        for(var p:volume(h)) {
            idx.lookup.remove(p,h);
            idx.paint.add(p.immutable());
        }
        idx.identities.remove(h.anchor());idx.online.remove(h.anchor());
        // A third-party adapter must not prevent native grids and other leases from being released.
        for(var listener:listeners)try{listener.removed(l,h,unloading);}
        catch(RuntimeException ex){LOG.error("Cleanup failed at {} for {}",h.anchor(),listener.getClass().getName(),ex);}
        for(var listener:listeners)try{listener.afterRemoved(l,h,unloading);}
        catch(RuntimeException ex){LOG.error("Post-cleanup failed at {} for {}",h.anchor(),listener.getClass().getName(),ex);}
    }
    private static boolean sameMembers(ServerLevel l,State idx,HubStructure existing,HubStructure next) {
        if(!existing.equals(next))return false;
        var old=idx.identities.get(existing.anchor());
        for(int i=0;i<old.size();i++) {
            BlockPos p=next.members().get(i);var was=old.get(i);
            if(was.block()!=l.getBlockState(p).getBlock() || was.be().get()!=l.getBlockEntity(p)) return false;
        }
        return true;
    }
    private static void form(ServerLevel l,State idx,HubStructure h) {
        // Never attach two pools to a shared block, even for adjoining partial shells.
        for(var p:volume(h)) if(idx.lookup.containsKey(p))return;
        idx.formed.put(h.anchor(),h);
        for(var p:volume(h)) {var pos=p.immutable();idx.lookup.put(pos,h);idx.paint.add(pos);}
        idx.identities.put(h.anchor(),h.members().stream().map(p->new MemberIdentity(l.getBlockState(p).getBlock(),new java.lang.ref.WeakReference<>(l.getBlockEntity(p)))).toList());
        try{
            com.example.ae2lightoptimizer.hub.light.HubLighting.change(l,h,true);
            for(var listener:listeners) listener.formed(l,h);
        }catch(RuntimeException ex){
            LOG.error("Formation failed at {}; releasing derived hub services and retrying in 10s",h.anchor(),ex);
            remove(l,idx,h,false);idx.retryAfter.put(h.anchor(),l.getGameTime()+200);
        }
    }
    public static void chunkUnloading(net.neoforged.neoforge.event.level.ChunkEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel l)) return;
        var idx=worlds.get(l); if(idx==null) return;
        var chunk=event.getChunk().getPos();
        for(var h:List.copyOf(idx.formed.values())) {
            var min = h.anchor();
            var max = h.max();
            if((min.getX()>>4)<=chunk.x() && (max.getX()>>4)>=chunk.x()
                    && (min.getZ()>>4)<=chunk.z() && (max.getZ()>>4)>=chunk.z())
                remove(l,idx,h,true);
        }
    }
    public static void onConfigReloaded() {
        for (var entry : List.copyOf(worlds.entrySet())) {
            var level = entry.getKey();
            var idx = entry.getValue();
            if (level == null || idx == null) continue;
            for (var h : List.copyOf(idx.formed.values())) {
                remove(level, idx, h, false);
            }
            idx.retryAfter.clear();
        }
    }

    public static void levelUnloading(net.neoforged.neoforge.event.level.LevelEvent.Unload event) {
        if(!(event.getLevel() instanceof ServerLevel l)) return;
        var idx=worlds.remove(l); if(idx!=null) for(var h:List.copyOf(idx.formed.values())) remove(l,idx,h,true);
    }
    public static void serverTick(ServerTickEvent.Post e) {
        for(var l:e.getServer().getAllLevels()) {
            var idx=worlds.get(l);if(idx==null)continue;
            // Run before any full geometry / network / CPU reads, not after those reads
            // have renewed vanilla cache-miss tickets. Losing simulation is not a break.
            for(var h:List.copyOf(idx.formed.values()))
                if(!simulating(l,h.anchor(),h.max()))remove(l,idx,h,true);
            if(!idx.changed.isEmpty()){
                var dirty=List.copyOf(idx.changed);idx.changed.clear();
                for(var a:dirty) {
                    var h=idx.formed.get(a);if(h!=null)validateForAction(l,a);
                }
            }
            {
                int turn=Math.floorMod(e.getServer().getTickCount(),20);
                // Validate existing hubs first so an invalid one cannot permanently reserve its volume.
                for(var h:List.copyOf(idx.formed.values())) {
                    if(slot(h.anchor())!=turn)continue;
                    var next=inspect(l,h.anchor());
                    if(next==null||!sameMembers(l,idx,h,next))remove(l,idx,h,false);
                }
                var order=new ArrayList<>(idx.frames.get(turn));order.sort(BlockPos::compareTo);
                for(var a:order) {
                    if(idx.lookup.containsKey(a))continue;
                    Long defer=idx.retryAfter.get(a);if(defer!=null){if(l.getGameTime()<defer)continue;idx.retryAfter.remove(a);}
                    var h=inspect(l,a);if(h!=null)form(l,idx,h);
                }
            }
            for(var h:idx.formed.values()){
                boolean active=com.example.ae2lightoptimizer.hub.network.HubNetwork.isControllerOnline(l,h);
                if(active!=idx.online.contains(h.anchor())){
                    if(active)idx.online.add(h.anchor());else idx.online.remove(h.anchor());
                    // Only frames display the online trace. No relighting, ticking animation packets or member changes.
                    for(var p:volume(h))if(is(l,p,HubBlock.Kind.FRAME))idx.paint.add(p.immutable());
                }
            }
            if(!idx.paint.isEmpty()) {
                var work=new ArrayList<>(idx.paint);idx.paint.clear();
                for(var p:work) if(l.hasChunkAt(p)) {
                    var s=l.getBlockState(p);
                    if(s.getBlock() instanceof HubBlock block){
                        var h=idx.lookup.get(p);boolean formed=h!=null;
                        boolean online=formed && block.kind==HubBlock.Kind.FRAME && idx.online.contains(h.anchor());
                        var next=s.setValue(HubBlock.FORMED,formed).setValue(HubBlock.CONTROLLER_ONLINE,online);
                        next=HubVisualLinks.paint(l,p,s,next,h);
                        if(next!=s)l.setBlock(p,next,2);
                    }
                }
            }
            for(var h:List.copyOf(idx.formed.values())) for(var listener:listeners) listener.tick(l,h);
        }
    }
    private HubStructures(){}
}
