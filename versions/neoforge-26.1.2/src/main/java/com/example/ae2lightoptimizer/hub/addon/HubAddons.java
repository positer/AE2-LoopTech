package com.example.ae2lightoptimizer.hub.addon;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.networking.ticking.IGridTickable;
import appeng.api.stacks.KeyCounter;
import appeng.me.helpers.IGridConnectedBlockEntity;
import com.example.ae2lightoptimizer.hub.HubStructure;
import com.example.ae2lightoptimizer.hub.HubStructures;
import com.example.ae2lightoptimizer.hub.crafting.HubCrafting;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.ModList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.*;

/** Optional ExtendedAE assembler-matrix adapter. The native machines (not the hub) own every
 * inventory, crafting thread and buffer. A shell is an alternative geometry, not a second server
 * tick, simulated crafting CPU or duplicate recipe/inventory store.
 */
public final class HubAddons implements HubStructures.Listener {
    private static final Logger LOG=LoggerFactory.getLogger("AE2LpT/HubMatrix");
    private static HubAddons instance;
    private final Map<ServerLevel,Map<BlockPos,Mounted>> worlds=new IdentityHashMap<>();
    private final Set<BlockEntity> owned=Collections.newSetFromMap(new IdentityHashMap<>());
    private final Abi api;
    private record Mounted(Object cluster,List<BlockEntity> members,List<BlockEntity> workers) {}

    private HubAddons(Abi api){this.api=api;}
    public static void register() {
        if(instance!=null || !ModList.get().isLoaded("extendedae")) return;
        try {
            var candidate=new HubAddons(new Abi());
            instance=candidate;
            HubStructures.listen(candidate);
            HubCrafting.matrixAdapter(HubAddons::matrixSpeed,HubAddons::pushMatrix);
        } catch(ReflectiveOperationException | LinkageError ex) {
            LOG.error("ExtendedAE matrix ABI unavailable: hub adapter disabled, ordinary matrices unchanged.",ex);
        }
    }
    /** Only cancel the native neighbor shape check for exact members of our own live cluster.
     * Native onReady, destruction, capability lifecycle and ticking are untouched. */
    public static boolean owns(BlockEntity tile){return tile.getLevel() instanceof ServerLevel && instance!=null && instance.owned.contains(tile);}
    private Mounted at(ServerLevel l,HubStructure h) {var m=worlds.get(l);return m==null?null:m.get(h.anchor());}

    @Override public void formed(ServerLevel l,HubStructure h) {
        if(!com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.hubBypass().allows("extendedae")) return;
        List<BlockEntity> tiles=new ArrayList<>(), workers=new ArrayList<>();
        for(var pos:h.members()) {
            var tile=l.getBlockEntity(pos);
            if(!api.base.isInstance(tile)) continue;
            // A pre-existing native Matrix remains the exclusive owner of its components.
            if(call(api.current,tile)!=null) continue;
            if(!(tile instanceof IGridConnectedBlockEntity)) continue;
            tiles.add(tile);
            if(isWorkerTile(tile)) workers.add(tile);
        }
        if (workers.isEmpty() || tiles.stream().noneMatch(api.pattern::isInstance)) return;
        Object cluster;
        try {cluster=api.create.newInstance(h.anchor(),h.max());}
        catch(ReflectiveOperationException e){throw abiFailure(e);}
        var mounted=new Mounted(cluster,List.copyOf(tiles),List.copyOf(workers));
        owned.addAll(tiles);
        try {
            for(var tile:tiles){
                call(api.attach,tile,cluster);
                call(api.add,cluster,tile); // registers native pattern/crafter/speed/extension exactly once
            }
            call(api.finish,cluster);
            worlds.computeIfAbsent(l,unused->new HashMap<>()).put(h.anchor(),mounted);
            for(var tile:tiles){
                var main=((IGridConnectedBlockEntity)tile).getMainNode();
                if(main.getNode()==null)continue;
                if(tile instanceof ICraftingProvider) ICraftingProvider.requestUpdate(main);
                if((isWorkerTile(tile)) && main.getGrid()!=null)
                    main.getGrid().getTickManager().wakeDevice(main.getNode());
            }
        } catch(RuntimeException | Error e){
            try { call(api.destroy,cluster); }
            finally{ owned.removeAll(tiles);var map=worlds.get(l);if(map!=null){map.remove(h.anchor());if(map.isEmpty())worlds.remove(l);} }
            throw e;
        }
    }

    private boolean isWorkerTile(BlockEntity tile) {
        return api.crafter.isInstance(tile)
                || (api.function.isInstance(tile)
                && !api.pattern.isInstance(tile)
                && !api.speedTile.isInstance(tile)
                && tile instanceof IGridTickable);
    }
    @Override public void tick(ServerLevel l,HubStructure h) {
        if(!com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.hubBypass().allows("extendedae")) return;
        // Late native onReady/disconnect may destroy the synthetic geometry once. Reattach
        // only a previously mounted hub after the geometry rescan, never take a foreign cluster.
        if (Math.floorMod(l.getServer().getTickCount(),20)!=0)return;
        var m=at(l,h);
        if(m!=null && (Boolean)call(api.destroyed,m.cluster)) {removed(l,h,false);formed(l,h);}
    }
    public static boolean acceptsNativePattern(BlockEntity tile, IPatternDetails p) {
        if(!owns(tile))return true;
        var l=(ServerLevel)tile.getLevel();var h=HubStructures.find(l,tile.getBlockPos());
        return h!=null && HubCrafting.crafting(p) && matrixSpeed(l,h)>0;
    }
    @Override public void removed(ServerLevel l,HubStructure h,boolean unloading) {
        var byAnchor=worlds.get(l);if(byAnchor==null)return;
        var m=byAnchor.remove(h.anchor());if(byAnchor.isEmpty())worlds.remove(l);
        if(m==null)return;
        try {
            // destroy() only disconnects members; unlike breaking a physical block, does not
            // call native stop(), clearContent() or its drop hooks.
            call(api.destroy,m.cluster);
        } finally {owned.removeAll(m.members);}
        if(!unloading)for(var tile:m.members)
            if(tile instanceof ICraftingProvider && !tile.isRemoved() && ((IGridConnectedBlockEntity)tile).getMainNode().getNode()!=null)
                ICraftingProvider.requestUpdate(((IGridConnectedBlockEntity)tile).getMainNode());
    }

    // The native matrix distributes work among eight-thread crafters; send the original
    // KeyCounter[] exactly once. Never retry a job after native execution threw.
    public static boolean pushMatrix(ServerLevel l,HubStructure h,IPatternDetails p,KeyCounter[] in) {
        if(!HubCrafting.crafting(p) || matrixSpeed(l,h)==0)return false;
        var s=instance; return (Boolean)call(s.api.push,s.at(l,h).cluster,p,in);
    }
    public static int matrixSpeed(ServerLevel l,HubStructure h) {
        var s=instance;if(s==null)return 0;
        var m=s.at(l,h);
        if(m==null || m.workers.isEmpty() || (Boolean)call(s.api.destroyed,m.cluster) || (Boolean)call(s.api.busy,m.cluster))return 0;
        // Native getAvailableCrafter may choose any available member, so reject partially
        // booted/split grids instead of feeding a worker that cannot return the result.
        var core=call(s.api.node,m.cluster);
        if(!(core instanceof appeng.api.networking.IGridNode node) || !node.isActive())return 0;
        var pool=com.example.ae2lightoptimizer.hub.network.HubNetwork.memberPool(node);
        if(pool==null || pool.demand()==null || !pool.demand().isActive() || pool.demand().getGrid()!=node.getGrid())return 0;
        for(var be:m.workers) {
            var main=((IGridConnectedBlockEntity)be).getMainNode();
            if(com.example.ae2lightoptimizer.hub.network.HubNetwork.memberPool(main.getNode())!=pool || be.isRemoved() || !main.isActive() || main.getGrid()!=node.getGrid() || call(s.api.current,be)!=m.cluster)return 0;
        }
        return switch((Integer)call(s.api.speed,m.cluster)){
            case 0->20;case 1->26;case 2->34;case 3->40;case 4->50;case 5->100;default->0;
        };
    }

    /** Resolve exact public descriptors once at registration. No per-tick class or method discovery. */
    private static final class Abi {
        final Class<?> base,crafter,pattern,function,speedTile;
        final Constructor<?> create;
        final Method current,attach,add,finish,destroy,destroyed,push,busy,speed,node;
        Abi() throws ReflectiveOperationException {
            var loader=HubAddons.class.getClassLoader();
            String prefix="com.glodblock.github.extendedae.common.";
            base=Class.forName(prefix+"tileentities.matrix.TileAssemblerMatrixBase",false,loader);
            crafter=Class.forName(prefix+"tileentities.matrix.TileAssemblerMatrixCrafter",false,loader);
            pattern=Class.forName(prefix+"tileentities.matrix.TileAssemblerMatrixPattern",false,loader);
            function=Class.forName(prefix+"tileentities.matrix.TileAssemblerMatrixFunction",false,loader);
            speedTile=Class.forName(prefix+"tileentities.matrix.TileAssemblerMatrixSpeed",false,loader);
            var cluster=Class.forName(prefix+"me.matrix.ClusterAssemblerMatrix",false,loader);
            create=cluster.getConstructor(BlockPos.class,BlockPos.class);
            current=base.getMethod("getCluster");attach=base.getMethod("updateStatus",cluster);
            add=cluster.getMethod("addTileEntity",base);finish=cluster.getMethod("done");
            destroy=cluster.getMethod("destroy");destroyed=cluster.getMethod("isDestroyed");
            push=cluster.getMethod("pushCraftingJob",IPatternDetails.class,KeyCounter[].class);
            busy=cluster.getMethod("isBusy");speed=cluster.getMethod("getSpeedCore");node=cluster.getMethod("getNode");
        }
    }
    private static Object call(Method m,Object target,Object... args){
        try{return m.invoke(target,args);}catch(ReflectiveOperationException e){throw abiFailure(e);}
    }
    private static RuntimeException abiFailure(ReflectiveOperationException e){
        if(e instanceof InvocationTargetException i && i.getCause() instanceof RuntimeException r)return r;
        if(e instanceof InvocationTargetException i && i.getCause() instanceof Error a)throw a;
        return new IllegalStateException("Incompatible ExtendedAE matrix runtime",e);
    }
}
