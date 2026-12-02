package com.example.ae2lightoptimizer.mixin;

import appeng.api.implementations.blockentities.PatternContainerGroup;
import appeng.api.stacks.AEItemKey;
import appeng.helpers.patternprovider.PatternProviderLogic;
import com.example.ae2lightoptimizer.block.ModBlocks;
import com.example.ae2lightoptimizer.hub.crafting.HubCrafting;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.util.List;

/** One terminal group per physical hub. ExtendedAE+'s default auto-upload recipe mapping looks up
 * the group display name using the literal key "crafting" regardless of client language. */
@Mixin(value=PatternProviderLogic.class,remap=false)
abstract class HubProviderGroupMixin {
 @Inject(method="getTerminalGroup",at=@At("HEAD"),cancellable=true)
 private void ae2lpt$craftingMapping(CallbackInfoReturnable<PatternContainerGroup> ci) {
     var be=HubCrafting.owner((PatternProviderLogic)(Object)this);
     if(!HubCrafting.isHubManagedProvider(be))return;
     var h=HubCrafting.structure(be);
     if(h==null)return;
     var at=h.anchor();
     var title=Component.translatableWithFallback("gui.ae2lpt.integration_hub","ME Integration Hub")
          .append(" [crafting] ("+at.getX()+", "+at.getY()+", "+at.getZ()+")");
     ci.setReturnValue(new PatternContainerGroup(AEItemKey.of(ModBlocks.HUB_FRAME.get()),title,List.of()));
 }
}

