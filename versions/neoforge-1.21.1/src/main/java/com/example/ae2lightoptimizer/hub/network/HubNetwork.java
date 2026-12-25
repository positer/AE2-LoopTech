package com.example.ae2lightoptimizer.hub.network;

import appeng.api.networking.*;
import appeng.api.networking.events.GridChannelRequirementChanged;
import appeng.api.networking.pathing.*;
import appeng.api.networking.security.IActionHost;
import appeng.blockentity.networking.ControllerBlockEntity;
import com.example.ae2lightoptimizer.hub.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Live-only topology. Each cube has one demand, a virtual source iff real controllers are backed,
 * and shell sockets exposed on outward normals only. Never destroy nodes owned by members.
 * All maps are server-thread confined; unlike node NBT none of this derived state is saved.
 */
public final class HubNetwork {
    private HubNetwork() {}
    private static final Map<ServerLevel,Map<BlockPos,Pool>> worlds = new IdentityHashMap<>();
    private static final Map<IGridNode,Pool> joined = new IdentityHashMap<>();
    public static final class Root { public final Pool pool; Root(Pool p){pool=p;} }
    public static final class Trunk { public final Pool pool; Trunk(Pool p){pool=p;} }
    public static final class Socket { public final Pool pool; Socket(Pool p){pool=p;} }
    public interface LiveGrid { @Nullable IGrid hub$liveGrid(); }
    private record Port(IManagedGridNode node, EnumSet<Direction> sides) {}
    private record Bound(IGridNode node,IGridConnection connection) {}

    public static void register(IEventBus modBus) {
        HubStructures.listen(new HubStructures.Listener(){
            public void formed(ServerLevel l,HubStructure h){HubNetwork.formed(l,h);}
            public void removed(ServerLevel l,HubStructure h){HubNetwork.removed(l,h);}
            public void tick(ServerLevel l,HubStructure h){HubNetwork.tick(l,h);}
        });
        NeoForge.EVENT_BUS.addListener((LevelEvent.Unload e)->{
            if(e.getLevel() instanceof ServerLevel l) {
                var m=worlds.remove(l);
                if(m!=null) for(var p:m.values()) p.close();
            }
        });
    }
    public static @Nullable IGrid grid(ServerLevel l,HubStructure h){
        var m=worlds.get(l);var p=m==null?null:m.get(h.anchor());
        return p==null||p.closed?null:p.trunk.getGrid();
    }
    public enum ChannelHealth { NONE, ONLINE, UNPOWERED, CONFLICT }
    public record ChannelStatus(boolean controller, int used, int total, ChannelHealth health) {
        public static final ChannelStatus NONE = new ChannelStatus(false, 0, 0, ChannelHealth.NONE);
        public ChannelStatus(boolean controller, int used, int total) {
            this(controller, used, total, controller ? ChannelHealth.ONLINE : ChannelHealth.NONE);
        }
    }
    private static boolean hasCompetingController(IGrid g, Pool p) {
        var root = p.root == null ? null : p.root.getNode();
        int roots = 0;
        for (var n : g.getMachineNodes(Root.class)) {
            if (n != root) return true;
            roots++;
        }
        if (roots != 1) return true;
        for (var kind : g.getMachineClasses()) {
            if (ControllerBlockEntity.class.isAssignableFrom(kind)) {
                for (var n : g.getMachineNodes(kind)) {
                    if (memberPool(n) != p) return true;
                }
            }
        }
        return false;
    }
    public static ChannelStatus channelStatus(ServerLevel l, HubStructure h) {
        var m = worlds.get(l);
        var p = m == null ? null : m.get(h.anchor());
        if (p == null || p.closed || p.root == null || p.units <= 0) return ChannelStatus.NONE;
        var g = p.trunk.getGrid();
        if (g == null) return ChannelStatus.NONE;
        var path = g.getPathingService();
        boolean powered = g.getEnergyService().isNetworkPowered();
        boolean conflict = path.getControllerState() == ControllerState.CONTROLLER_CONFLICT
                || hasCompetingController(g, p);
        boolean online = powered
                && !conflict
                && !path.isNetworkBooting()
                && path.getControllerState() == ControllerState.CONTROLLER_ONLINE
                && p.trunk.isActive();
        ChannelHealth health = conflict ? ChannelHealth.CONFLICT
                : !powered ? ChannelHealth.UNPOWERED
                : online ? ChannelHealth.ONLINE
                : ChannelHealth.UNPOWERED;
        if (path.getChannelMode() == ChannelMode.INFINITE) {
            return new ChannelStatus(true, online ? Math.max(0, path.getUsedChannels()) : 0, -1, health);
        }
        int total = p.capacity(g);
        if (total <= 0) return ChannelStatus.NONE;
        if (!online) {
            return new ChannelStatus(true, 0, total, health);
        }
        int used = Math.max(0, path.getUsedChannels());
        return new ChannelStatus(true, used, total, health);
    }
    /** Authoritative controller glow: formed does not imply online; never light an unpowered or competing domain. */
    public static boolean isControllerOnline(ServerLevel l,HubStructure h){
        var m=worlds.get(l);var p=m==null?null:m.get(h.anchor());
        if(p==null||p.closed||p.root==null)return false;
        var root=p.root.getNode();var demand=p.trunk.getNode();
        if(root==null||demand==null||!p.trunk.isActive())return false;
        var g=p.trunk.getGrid();if(g==null||root.getGrid()!=g||!g.getEnergyService().isNetworkPowered())return false;
        var path=g.getPathingService();
        if(path.isNetworkBooting()||path.getControllerState()!=ControllerState.CONTROLLER_ONLINE)return false;
        return !hasCompetingController(g,p);
    }
    public static void formed(ServerLevel l,HubStructure h){
        var m=worlds.computeIfAbsent(l,k->new HashMap<>());
        if(m.containsKey(h.anchor()))return;
        var p=new Pool(l,h); m.put(h.anchor(),p); p.open();
    }
    public static void removed(ServerLevel l,HubStructure h){
        var m=worlds.get(l); if(m==null)return;
        var p=m.remove(h.anchor()); if(p!=null)p.close();
        if(m.isEmpty())worlds.remove(l);
    }
    public static void tick(ServerLevel l,HubStructure h){
        var m=worlds.get(l);var p=m==null?null:m.get(h.anchor()); if(p==null)return;
        if((p.fastRefreshTicks>0 && p.fastRefreshTicks<=20) || Math.floorMod(l.getGameTime()+h.anchor().asLong(),20)==0) p.refresh();
    }
    public static @Nullable IGridNode exposed(HubBlockEntity be,Direction side){
        if(side==null || !(be.getLevel() instanceof ServerLevel l))return null;
        var h=HubStructures.find(l,be.getBlockPos());var m=worlds.get(l);if(h==null||m==null)return null;
        var p=m.get(h.anchor());if(p==null)return null;
        var port=p.ports.get(be.getBlockPos());
        return port!=null && port.sides.contains(side)?port.node.getNode():null;
    }
    private static IManagedGridNode node(Object owner,boolean world,GridFlags... flags){
        return GridHelper.createManagedNode(owner,(o,n)->{}).setInWorldNode(world)
                .setFlags(flags).setIdlePowerUsage(0);
    }
    // Reject ambiguous multi-node hosts instead of joining two subnets through one member.
    private static @Nullable IGridNode member(ServerLevel l,BlockPos pos,BlockEntity be){
        if(be==null||be.isRemoved())return null;
        if(be instanceof IActionHost h){
            var n=h.getActionableNode();
            if(n!=null && (!(n.getOwner() instanceof BlockEntity ownerBe) || ownerBe==be))return n;
        }
        var host=GridHelper.getNodeHost(l,pos);
        IGridNode selected=null;
        if(host!=null){
            for(var side:Direction.values()){
                var n=host.getGridNode(side);if(n!=null){
                    if(selected!=null && selected!=n)return null;
                    selected=n;
                }
            }
            if(selected!=null)return selected;
        }
        if(be instanceof appeng.me.helpers.IGridConnectedBlockEntity g) return g.getMainNode().getNode();
        return null;
    }
    private static boolean expectsNode(ServerLevel l,BlockPos pos,@Nullable BlockEntity be){
        return be!=null && !be.isRemoved() && (be instanceof IActionHost
                || be instanceof appeng.me.helpers.IGridConnectedBlockEntity
                || be instanceof IInWorldGridNodeHost
                || l.getCapability(appeng.api.AECapabilities.IN_WORLD_GRID_NODE_HOST,pos)!=null);
    }
    public static final class Pool {
        final HubStructure h; final ServerLevel l;
        private final Map<BlockPos,Bound> bindings=new HashMap<>();
        final Map<BlockPos,Port> ports=new HashMap<>();
        final Map<BlockPos,EnumSet<Direction>> shell=new HashMap<>();
        final IManagedGridNode trunk;
        IManagedGridNode root;
        long units=0; boolean closed=false; private boolean wireless;
        int fastRefreshTicks;
        public boolean hasWireless(){return wireless;}
        private Pool(ServerLevel l, HubStructure h){this.h=h;this.l=l;
            trunk=node(new Trunk(this),false,GridFlags.REQUIRE_CHANNEL,GridFlags.DENSE_CAPACITY,GridFlags.PREFERRED);
            int x = h.sizeX() - 1, y = h.sizeY() - 1, z = h.sizeZ() - 1;
            for (int u = 0; u <= y; u++) for (int v = 0; v <= z; v++) {
                face(0, u, v, Direction.WEST);
                face(x, u, v, Direction.EAST);
            }
            for (int u = 0; u <= x; u++) for (int v = 0; v <= z; v++) {
                face(u, 0, v, Direction.DOWN);
                face(u, y, v, Direction.UP);
            }
            for (int u = 0; u <= x; u++) for (int v = 0; v <= y; v++) {
                face(u, v, 0, Direction.NORTH);
                face(u, v, z, Direction.SOUTH);
            }
        }
        void face(int x, int y, int z, Direction outward) {
            var pos = h.anchor().offset(x, y, z);
            // Exposed machines own their native connection faces and interactions.
            if (l.getBlockState(pos).getBlock() instanceof HubBlock) {
                shell.computeIfAbsent(pos, key -> EnumSet.noneOf(Direction.class)).add(outward);
            }
        }
        private void open(){trunk.create(l,h.anchor()); refresh();}
        public IGridNode demand(){return trunk.getNode();}
        public int capacity(IGrid grid){
            var mode=grid.getPathingService().getChannelMode();
            int nativeTotal=HubChannelBudget.capacity(units,mode.getCableCapacityFactor(),mode==ChannelMode.INFINITE);
            // Same passive, grid-local registry as native wire capacity. Count once for the whole hub;
            // never multiply once per controller, per active interface, socket or output face.
            return com.example.ae2lightoptimizer.network.ChannelCapacityPolicy.effective(nativeTotal,
                    com.example.ae2lightoptimizer.integration.OptimizerChannelCapacity.enabled(grid));
        }
        private void refresh(){
            if(closed)return;
            long total=0; boolean controller=false;wireless=false;
            boolean boundChanged=false; boolean pending=false;
            var resolved=new HashMap<BlockPos,@Nullable IGridNode>();
            var entities=new HashMap<BlockPos,@Nullable BlockEntity>();
            var claimed=Collections.newSetFromMap(new IdentityHashMap<IGridNode,Boolean>());
            for(var pos:h.members()){
                var be=l.getBlockEntity(pos);var n=member(l,pos,be);
                entities.put(pos,be);resolved.put(pos,n);
                var old=bindings.get(pos);
                if(old!=null && (old.node!=n || !old.node.getConnections().contains(old.connection))){
                    unbind(old);bindings.remove(pos);old=null;boundChanged=true;
                }
                if(old!=null) claimed.add(old.node);
            }
            var trunkNode=trunk.getNode();
            for(var pos:h.members()){
                var be=entities.get(pos);var n=resolved.get(pos);
                if(n==null){
                    if(expectsNode(l,pos,be)) pending=true;
                    continue;
                }
                if(bindings.get(pos)==null && claimed.add(n)){
                    boolean alreadyConnected=false;
                    for(var existingLink:trunkNode.getConnections()){
                        if(existingLink.getOtherSide(trunkNode)==n){alreadyConnected=true;break;}
                    }
                    if(!alreadyConnected){
                        joined.put(n,this);
                        IGridConnection link;
                        try{link=GridHelper.createConnection(trunk.getNode(),n);}
                        catch(RuntimeException ex){joined.remove(n,this);throw ex;}
                        bindings.put(pos,new Bound(n,link));changed(n);boundChanged=true;
                    }
                }
                long c=HubControllerAdapters.units(be);
                if(c>=0){total+=c;controller=true;if(HubControllerAdapters.wireless(be))wireless=true;}
            }
            if(pending && fastRefreshTicks<20) fastRefreshTicks++; else fastRefreshTicks=0;
            boolean dirty=total!=units; units=total;
            if(controller && root==null){
                root=node(new Root(this),false,GridFlags.DENSE_CAPACITY);
                root.create(l,h.anchor());GridHelper.createConnection(root.getNode(),trunk.getNode());dirty=true;
            }else if(!controller && root!=null){root.destroy();root=null;dirty=true;}
            for(var entry:shell.entrySet()){
                var pos=entry.getKey();var sides=entry.getValue();boolean present=false;
                for(var side:sides){var neighbor=pos.relative(side);
                    // Don't force a chunk. Check host presence, rather than current node readiness:
                    // an AE in-world node will negotiate cable colour and directional connection.
                    if(l.hasChunkAt(neighbor) && GridHelper.getNodeHost(l,neighbor)!=null){present=true;break;}
                }
                var existing=ports.get(pos);
                if(present && existing==null){
                    var s=node(new Socket(this),true,GridFlags.DENSE_CAPACITY,GridFlags.PREFERRED);
                    s.setExposedOnSides(sides);ports.put(pos,new Port(s,sides));s.create(l,pos);
                    GridHelper.createConnection(trunk.getNode(),s.getNode());
                }else if(!present && existing!=null){ports.remove(pos);existing.node.destroy();}
            }
            if((dirty || boundChanged) && trunk.getGrid()!=null) trunk.getGrid().getPathingService().repath();
        }
        private static void changed(IGridNode n){
            n.getGrid().postEvent(new GridChannelRequirementChanged(n));
        }
        private void unbind(Bound b){
            joined.remove(b.node,this);
            if(b.node.getConnections().contains(b.connection))b.connection.destroy();
            // Do not force a destroyed node to create a new singleton grid.
            if(b.node instanceof LiveGrid n && n.hub$liveGrid()!=null)changed(b.node);
        }
        void close(){
            if(closed)return;closed=true;
            for(var p:ports.values())p.node.destroy();ports.clear();
            if(root!=null){root.destroy();root=null;}
            for(var b:bindings.values())unbind(b);bindings.clear();trunk.destroy();
        }
    }
    public static @Nullable Pool memberPool(IGridNode n){return joined.get(n);}
    /** These nodes report the already-scaled shared pool rather than an unscaled native wire limit. */
    public static @Nullable Pool capacityOwner(IGridNode n){
        var grid=n.getGrid();
        if(grid==null)return null;
        var p=fabricPool(n.getOwner());
        if(p==null && n.getOwner() instanceof ControllerBlockEntity)p=memberPool(n);
        if(p!=null)return source(grid)==p?p:null;
        var owner=n.getOwner();
        if(!(owner instanceof com.example.ae2lightoptimizer.omni.OmniNetworkNode))return null;
        var s=source(grid);
        if(s==null)return null;
        if(owner instanceof com.example.ae2lightoptimizer.omni.OmniNetworks.Hub)return isHubOmniRelay(n,s)?s:null;
        if(owner instanceof com.example.ae2lightoptimizer.omni.OmniConnectorBlockEntity){
            if(isDirectHubOmni(n,s))return s;
            for(var c:n.getConnections()){
                var other=c.getOtherSide(n);
                if(other.getOwner() instanceof com.example.ae2lightoptimizer.omni.OmniNetworks.Hub && isHubOmniRelay(other,s))return s;
            }
        }
        return null;
    }
    private static boolean isDirectHubOmni(IGridNode n,Pool p){
        if(!(n.getOwner() instanceof com.example.ae2lightoptimizer.omni.OmniConnectorBlockEntity))return false;
        if(memberPool(n)==p)return true;
        for(var c:n.getConnections()){
            if(c.getOtherSide(n).getOwner() instanceof Socket s && s.pool==p)return true;
        }
        return false;
    }
    private static boolean isHubOmniRelay(IGridNode hubNode,Pool p){
        if(!(hubNode.getOwner() instanceof com.example.ae2lightoptimizer.omni.OmniNetworks.Hub))return false;
        for(var c:hubNode.getConnections()){
            if(isDirectHubOmni(c.getOtherSide(hubNode),p))return true;
        }
        return false;
    }
    public static @Nullable Pool fabricPool(Object owner){
        return owner instanceof Socket s?s.pool:owner instanceof Trunk t?t.pool:null;
    }
    // Exact machine-class lookup avoids scanning every external grid node in hot path.
    public static @Nullable Pool source(IGrid g){
        for(var n:g.getMachineNodes(Root.class))return ((Root)n.getOwner()).pool;
        return null;
    }
    /** Only a unique, live, nonconflicting source may override an optional addon's panel.
     * The native -1 infinity marker belongs to the panel protocol, not to the path allocator. */
    public static @Nullable Integer wirelessPanelMaximum(IGrid grid){
        if(grid==null || grid.getPathingService().isNetworkBooting()
                || grid.getPathingService().getControllerState()!=ControllerState.CONTROLLER_ONLINE)return null;
        Pool selected=null;
        for(var n:grid.getMachineNodes(Root.class)){
            var p=((Root)n.getOwner()).pool;
            if(selected!=null||p.closed||p.root==null||n!=p.root.getNode()||p.trunk.getGrid()!=grid)return null;
            selected=p;
        }
        if(selected==null)return null;
        // Also reject a newly merged foreign controller in the tick before pathing publishes CONFLICT.
        for(var kind:grid.getMachineClasses())if(ControllerBlockEntity.class.isAssignableFrom(kind))
            for(var n:grid.getMachineNodes(kind))
                if(memberPool(n)!=selected && !HubControllerAdapters.linkedGravitySlave((ControllerBlockEntity)n.getOwner(),selected))return null;
        return grid.getPathingService().getChannelMode()==ChannelMode.INFINITE?-1:selected.capacity(grid);
    }
    /** Null delegates to the ordinary controller validator. Never silently merge distinct controller domains. */
    public static @Nullable ControllerState controllerState(IGrid grid,Collection<ControllerBlockEntity> vanilla){
        Pool source=null;
        for(var n:grid.getMachineNodes(Root.class)){
            var candidate=((Root)n.getOwner()).pool;
            if(source!=null && source!=candidate)return ControllerState.CONTROLLER_CONFLICT;
            source=candidate;
        }
        if(source==null)return null;
        for(var c:vanilla)
            if(joined.get(c.getMainNode().getNode())!=source && !HubControllerAdapters.linkedGravitySlave(c,source))
                return ControllerState.CONTROLLER_CONFLICT;
        return ControllerState.CONTROLLER_ONLINE;
    }
}