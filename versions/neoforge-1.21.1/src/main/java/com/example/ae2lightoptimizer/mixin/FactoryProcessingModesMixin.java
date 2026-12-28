package com.example.ae2lightoptimizer.mixin;

import appeng.api.stacks.AEItemKey;
import com.example.ae2lightoptimizer.factory.FactoryPatternData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** On re-edit, read the same inner pattern as AE2's PatternEncodingLogic. No second copy of its modes. */
@Pseudo
@Mixin(targets = "com.fish_dan_.data_energistics.common.crafting.pattern.matching.EncodedPatternMatching", remap = false)
abstract class FactoryProcessingModesMixin {
    @ModifyVariable(method = "modes(Lappeng/api/stacks/AEItemKey;Z)Ljava/lang/String;",
            at = @At("HEAD"), argsOnly = true, require = 0)
    private static AEItemKey ae2lpt$boundProcessingPattern(AEItemKey key) {
        var data = key == null ? null : key.get(FactoryPatternData.TYPE.get());
        return data != null && data.hasRecipe() ? AEItemKey.of(data.recipe()) : key;
    }
}
