package com.example.ae2lightoptimizer.mixin;

import appeng.api.networking.IGrid;
import com.example.ae2lightoptimizer.hub.network.HubNetwork;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Both released generations' wireless transmitter and receiver panel helpers calculate a separate
 * display maximum. They use 32 per vanilla controller outside a hub, which must remain unchanged. */
@Pseudo
@Mixin(targets={"com.moakiee.ae2lt.blockentity.WirelessOverloadedControllerBlockEntity",
                "com.moakiee.ae2lt.grid.FrequencyBindingHelper"},remap=false)
abstract class HubLightningPanelCapacityMixin {
    @Inject(method="getGridMaxChannels()I",at=@At(value="INVOKE",ordinal=0,
            target="Lappeng/api/networking/IGrid;getPathingService()Lappeng/api/networking/pathing/IPathingService;"),
            cancellable=true,require=0)
    private void hub$displayActivePool(CallbackInfoReturnable<Integer> cir,@Local(ordinal=0) IGrid grid){
        var max=HubNetwork.wirelessPanelMaximum(grid);
        if(max!=null)cir.setReturnValue(max);
    }
}