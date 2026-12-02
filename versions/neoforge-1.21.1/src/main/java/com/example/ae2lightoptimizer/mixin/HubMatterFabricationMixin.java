package com.example.ae2lightoptimizer.mixin;

import com.example.ae2lightoptimizer.hub.addon.HubOmniSequence;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import java.util.List;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.atir.molecularmanipulator.blockentity.MatterFabricationBlockEntity", remap = false)
abstract class HubMatterFabricationMixin {
    @ModifyExpressionValue(method = "refreshServiceCache", at = @At(value = "INVOKE",
            target = "Lcom/atir/molecularmanipulator/blockentity/MatterFabricationStructure;patternAssemblyBays()Ljava/util/List;"), require = 0)
    private List<?> ae2lpt$readHubBays(List<?> nativeBays) {
        var machine = (BlockEntity)(Object)this;
        return HubOmniSequence.ownsBlueprint(machine) ? HubOmniSequence.serviceBays(machine) : nativeBays;
    }

    @ModifyExpressionValue(method = "updateOptionalLinks", at = @At(value = "INVOKE",
            target = "Lcom/atir/molecularmanipulator/blockentity/MatterFabricationStructure;patternAssemblyBays()Ljava/util/List;"), require = 0)
    private List<?> ae2lpt$avoidSavingGeometricAddresses(List<?> nativeBays) {
        return HubOmniSequence.ownsBlueprint((BlockEntity)(Object)this) ? List.of() : nativeBays;
    }

}
