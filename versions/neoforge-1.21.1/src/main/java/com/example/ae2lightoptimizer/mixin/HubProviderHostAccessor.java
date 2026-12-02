package com.example.ae2lightoptimizer.mixin;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import com.example.ae2lightoptimizer.hub.crafting.HubCrafting;
import appeng.helpers.patternprovider.*;
import org.spongepowered.asm.mixin.gen.Accessor;
@Mixin(value=PatternProviderLogic.class,remap=false)
public interface HubProviderHostAccessor {
 @Accessor("host") PatternProviderLogicHost ae2lpt$host();
}
