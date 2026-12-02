package com.example.ae2lightoptimizer.mixin;

import appeng.api.networking.events.GridControllerChange;
import appeng.api.networking.pathing.ControllerState;
import appeng.blockentity.networking.ControllerBlockEntity;
import appeng.me.Grid;
import appeng.me.service.PathingService;
import com.example.ae2lightoptimizer.hub.network.HubNetwork;
import java.util.Set;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=PathingService.class,remap=false)
abstract class HubControllerPathingMixin {
    @Shadow @Final private Grid grid;
    @Shadow @Final private Set<ControllerBlockEntity> controllers;
    @Shadow private ControllerState controllerState;
    @Shadow private boolean recalculateControllerNextTick;
    @Shadow private boolean reboot;
    @Unique private boolean hub$wasManaged;
    @Inject(method="onServerEndTick",at=@At("HEAD"))
    private void hub$validateTopology(CallbackInfo ci){
        if(reboot && (hub$wasManaged || HubNetwork.source(grid)!=null))recalculateControllerNextTick=true;
    }
    @Inject(method="updateControllerState",at=@At("HEAD"),cancellable=true)
    private void hub$oneMainController(CallbackInfo ci){
        var status=HubNetwork.controllerState(grid,controllers);
        hub$wasManaged=status!=null;
        if(status==null)return;
        recalculateControllerNextTick=false;
        if(controllerState!=status){controllerState=status;grid.postEvent(new GridControllerChange());}
        ci.cancel();
    }
}