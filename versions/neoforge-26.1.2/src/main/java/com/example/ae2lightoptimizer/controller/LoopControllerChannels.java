package com.example.ae2lightoptimizer.controller;

import appeng.api.networking.GridFlags;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridConnection;
import appeng.api.networking.IGridNode;
import appeng.api.networking.pathing.ChannelMode;
import appeng.blockentity.networking.ControllerBlockEntity;
import com.example.ae2lightoptimizer.hub.network.HubControllerAdapters;
import com.example.ae2lightoptimizer.hub.network.HubNetwork;
import com.example.ae2lightoptimizer.integration.OptimizerChannelCapacity;
import com.example.ae2lightoptimizer.network.ChannelCapacityPolicy;
import com.example.ae2lightoptimizer.omni.OmniEndpoint;
import com.example.ae2lightoptimizer.omni.OmniNetworks;
import java.util.ArrayList;

public final class LoopControllerChannels {
    public static final int CONTROLLER_CAPACITY = 192;

    private LoopControllerChannels() {}

    public static Iterable<IGridNode> nativeRoots(IGrid grid, Class<?> rootType) {
        var loops = grid.getMachineNodes(LoopControllerEntity.class);
        if (!loops.iterator().hasNext()) return grid.getMachineNodes(rootType);
        var roots = new ArrayList<IGridNode>();
        grid.getMachineNodes(rootType).forEach(roots::add);
        loops.forEach(roots::add);
        return roots;
    }

    public static int clusterCapacity(IGrid grid) {
        if (grid == null || !grid.getMachineNodes(LoopControllerEntity.class).iterator().hasNext()) return -1;
        var pool = HubNetwork.source(grid);
        if (pool != null) return pool.capacity(grid);
        var mode = grid.getPathingService().getChannelMode();
        if (mode == ChannelMode.INFINITE) return Integer.MAX_VALUE;
        long capacity = 0;
        for (var kind : grid.getMachineClasses()) {
            if (!ControllerBlockEntity.class.isAssignableFrom(kind)) continue;
            for (var node : grid.getMachineNodes(kind)) {
                capacity += Math.max(0, HubControllerAdapters.units((ControllerBlockEntity) node.getOwner()));
            }
        }
        int scaled = (int) Math.min(Integer.MAX_VALUE, capacity * mode.getCableCapacityFactor());
        return ChannelCapacityPolicy.effective(scaled, OptimizerChannelCapacity.enabled(grid));
    }

    public static int nodeCapacity(IGridNode node) {
        if (node.getOwner() instanceof LoopControllerEntity || isWideOmni(node)) return clusterCapacity(node.getGrid());
        if (node.hasFlag(GridFlags.CANNOT_CARRY) || !node.hasFlag(GridFlags.DENSE_CAPACITY)) return -1;
        // The first dense junction exposes the whole port. Remaining ordinary cables keep their own limits.
        for (var edge : node.getConnections()) {
            if (edge.isInWorld() && isWidePort(edge.getOtherSide(node))) return clusterCapacity(node.getGrid());
        }
        return -1;
    }

    public static int connectionCapacity(IGridConnection edge) {
        if (isWidePort(edge.a()) || isWidePort(edge.b())) return clusterCapacity(edge.a().getGrid());
        return -1;
    }

    private static boolean isWidePort(IGridNode node) {
        return node.getOwner() instanceof LoopControllerEntity || isWideOmni(node);
    }

    private static boolean isWideOmni(IGridNode node) {
        if (node.getOwner() instanceof OmniNetworks.Hub) return isLoopLink(node);
        if (node.getOwner() instanceof OmniEndpoint) {
            for (var edge : node.getConnections()) {
                if (isLoopLink(edge.getOtherSide(node))) return true;
            }
        }
        return false;
    }

    private static boolean isLoopLink(IGridNode node) {
        if (!(node.getOwner() instanceof OmniNetworks.Hub)) return false;
        for (var edge : node.getConnections()) {
            if (edge.getOtherSide(node).getOwner() instanceof LoopControllerEntity) return true;
        }
        return false;
    }
}
