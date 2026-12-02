package com.example.ae2lightoptimizer.mixin;

import com.example.ae2lightoptimizer.hub.crafting.HubSelfAssembler;
import org.spongepowered.asm.mixin.*;
@Pseudo @Mixin(targets="io.github.lounode.ae2cs.common.me.logic.MeteoritePatternProviderLogic",remap=false)
abstract class HubSelfAssemblerRateMixin implements HubSelfAssembler {
    @Shadow private int maxWorksInRound;
    @Override public int ae2lpt$batchCapacity(){return maxWorksInRound;}
}

