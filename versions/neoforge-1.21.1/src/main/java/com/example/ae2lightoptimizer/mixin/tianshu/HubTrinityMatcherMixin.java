package com.example.ae2lightoptimizer.mixin.tianshu;

import com.example.ae2lightoptimizer.hub.addon.HubDataEnergistics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.fish_dan_.data_energistics.common.multiblock.json.matching.JsonMultiBlockPatternMatcher", remap = false)
abstract class HubTrinityMatcherMixin {
    private static final String ARGUMENTS = "(Lcom/modularmc/mdl/api/multiblock/BlockPattern;"
            + "Lcom/modularmc/mdl/api/multiblock/StructureWorldView;Lnet/minecraft/core/BlockPos;"
            + "Lnet/minecraft/core/Direction;";
    private static final String RESULT = "Ljava/lang/String;)Lcom/modularmc/mdl/api/multiblock/StructureMatchResult;";

    @Inject(method = "match" + ARGUMENTS + RESULT, at = @At("HEAD"), cancellable = true, require = 0)
    private static void ae2lpt$hubMatch(@Coerce Object pattern, @Coerce Object view, BlockPos anchor,
            Direction facing, String structure, CallbackInfoReturnable<Object> callback) {
        var result = HubDataEnergistics.match(view, anchor, facing, structure);
        if (result != null) callback.setReturnValue(result);
    }

    @Inject(method = "matchExact" + ARGUMENTS + "Z" + RESULT, at = @At("HEAD"), cancellable = true, require = 0)
    private static void ae2lpt$hubExactMatch(@Coerce Object pattern, @Coerce Object view, BlockPos anchor,
            Direction facing, boolean flipped, String structure, CallbackInfoReturnable<Object> callback) {
        var result = HubDataEnergistics.match(view, anchor, facing, structure);
        if (result != null) callback.setReturnValue(result);
    }
}
