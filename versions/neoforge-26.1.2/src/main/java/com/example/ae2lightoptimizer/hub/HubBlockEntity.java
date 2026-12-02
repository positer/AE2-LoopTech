package com.example.ae2lightoptimizer.hub;

import appeng.blockentity.AEBaseBlockEntity;
import com.example.ae2lightoptimizer.block.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

public final class HubBlockEntity extends AEBaseBlockEntity implements appeng.api.networking.IInWorldGridNodeHost {
    // One geometry token for this chunk's shard only (never a member list).
    private BlockPos lightAnchor=BlockPos.ZERO;
    private int lightSize;
    public void setLightShard(BlockPos origin,int size){
        if(lightSize==size && (size==0 || lightAnchor.equals(origin)))return;
        lightSize=size;lightAnchor=origin.immutable();markForUpdate();
    }
    private void refreshLight(boolean clear){
        if(level!=null && level.isClientSide()) com.example.ae2lightoptimizer.hub.light.HubLighting.client(level,getBlockPos(),lightAnchor,clear?0:lightSize);
    }
    @Override protected void writeToStream(net.minecraft.network.RegistryFriendlyByteBuf buf){
        super.writeToStream(buf);buf.writeByte(lightSize);if(lightSize!=0)buf.writeLong(lightAnchor.asLong());
    }
    @Override protected boolean readFromStream(net.minecraft.network.RegistryFriendlyByteBuf buf){
        boolean changed=super.readFromStream(buf);
        int n=buf.readUnsignedByte();if(n!=0&&(n<3||n>13))throw new IllegalArgumentException("Hub light size");
        var a=n==0?BlockPos.ZERO:BlockPos.of(buf.readLong());
        if(n!=0){
            var p=getBlockPos();if(a.getY()!=p.getY()||Math.abs((long)p.getX()-a.getX())>12||Math.abs((long)p.getZ()-a.getZ())>12)
                throw new IllegalArgumentException("Hub light origin");
        }
        if(n!=lightSize||!a.equals(lightAnchor)){lightSize=n;lightAnchor=a;refreshLight(false);return true;}return changed;
    }
    @Override public appeng.api.networking.IGridNode getGridNode(net.minecraft.core.Direction side){return com.example.ae2lightoptimizer.hub.network.HubNetwork.exposed(this,side);}
    @Override public appeng.api.util.AECableType getCableConnectionType(net.minecraft.core.Direction side){return appeng.api.util.AECableType.DENSE_SMART;}
    public HubBlockEntity(BlockPos p, BlockState s) { super(ModBlockEntities.INTEGRATION_HUB.get(),p,s); }
    @Override public void clearRemoved(){ super.clearRemoved(); scheduleInit(); }
    @Override public void onReady(){ super.onReady(); if(level instanceof ServerLevel s) HubStructures.loaded(s,this); else if(lightSize>0)refreshLight(false); }
    @Override public void onChunkUnloaded(){ if(level instanceof ServerLevel s) HubStructures.unloaded(s,this,true); else if(lightSize>0)refreshLight(true); super.onChunkUnloaded(); }
    @Override public void setRemoved(){ if(level instanceof ServerLevel s) HubStructures.unloaded(s,this,false); else if(lightSize>0)refreshLight(true); super.setRemoved(); }
}
