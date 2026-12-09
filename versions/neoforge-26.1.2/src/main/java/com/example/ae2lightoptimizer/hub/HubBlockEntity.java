package com.example.ae2lightoptimizer.hub;

import appeng.blockentity.AEBaseBlockEntity;
import com.example.ae2lightoptimizer.block.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

public final class HubBlockEntity extends AEBaseBlockEntity implements appeng.api.networking.IInWorldGridNodeHost {
    // One geometry token for this chunk's shard only (never a member list).
    private static final int RECTANGLE = 0x80;
    private BlockPos lightAnchor = BlockPos.ZERO;
    private int lightX, lightY, lightZ;

    public void setLightShard(BlockPos origin, int x, int y, int z) {
        if (lightX == x && lightY == y && lightZ == z && lightAnchor.equals(origin)) return;
        lightX = x;
        lightY = y;
        lightZ = z;
        lightAnchor = origin.immutable();
        markForUpdate();
    }

    private void refreshLight(boolean clear) {
        if (level != null && level.isClientSide()) {
            com.example.ae2lightoptimizer.hub.light.HubLighting.client(level, getBlockPos(),
                    lightAnchor, clear ? 0 : lightX, lightY, lightZ);
        }
    }

    @Override
    protected void writeToStream(net.minecraft.network.RegistryFriendlyByteBuf buf) {
        super.writeToStream(buf);
        // Square shards retain the previous width-and-origin representation.
        boolean rectangle = lightX != 0 && (lightX != lightY || lightX != lightZ);
        buf.writeByte(rectangle ? RECTANGLE | lightX : lightX);
        if (lightX != 0) buf.writeLong(lightAnchor.asLong());
        if (rectangle) {
            buf.writeByte(lightY);
            buf.writeByte(lightZ);
        }
    }

    @Override
    protected boolean readFromStream(net.minecraft.network.RegistryFriendlyByteBuf buf) {
        boolean changed = super.readFromStream(buf);
        int header = buf.readUnsignedByte();
        boolean rectangle = (header & RECTANGLE) != 0;
        int x = header & ~RECTANGLE;
        if (header != 0 && !HubBounds.accepts(x)) throw new IllegalArgumentException("Hub light width");
        var origin = x == 0 ? BlockPos.ZERO : BlockPos.of(buf.readLong());
        int y = rectangle ? buf.readUnsignedByte() : x;
        int z = rectangle ? buf.readUnsignedByte() : x;
        if (x != 0) {
            var rep = getBlockPos();
            long dx = (long)rep.getX() - origin.getX(), dz = (long)rep.getZ() - origin.getZ();
            if (!HubBounds.accepts(x, y, z) || origin.getY() != rep.getY()
                    || dx < 0 || dx >= x || dz < 0 || dz >= z) {
                throw new IllegalArgumentException("Hub light geometry");
            }
        }
        if (x == lightX && y == lightY && z == lightZ && origin.equals(lightAnchor)) return changed;
        lightX = x;
        lightY = y;
        lightZ = z;
        lightAnchor = origin;
        refreshLight(false);
        return true;
    }
    @Override public appeng.api.networking.IGridNode getGridNode(net.minecraft.core.Direction side){return com.example.ae2lightoptimizer.hub.network.HubNetwork.exposed(this,side);}
    @Override public appeng.api.util.AECableType getCableConnectionType(net.minecraft.core.Direction side){return appeng.api.util.AECableType.DENSE_SMART;}
    public HubBlockEntity(BlockPos p, BlockState s) { super(ModBlockEntities.INTEGRATION_HUB.get(),p,s); }
    @Override public void clearRemoved(){ super.clearRemoved(); scheduleInit(); }
    @Override public void onReady(){ super.onReady(); if(level instanceof ServerLevel s) HubStructures.loaded(s,this); else if(lightX>0)refreshLight(false); }
    @Override public void onChunkUnloaded(){ if(level instanceof ServerLevel s) HubStructures.unloaded(s,this,true); else if(lightX>0)refreshLight(true); super.onChunkUnloaded(); }
    @Override public void setRemoved(){ if(level instanceof ServerLevel s) HubStructures.unloaded(s,this,false); else if(lightX>0)refreshLight(true); super.setRemoved(); }
}
