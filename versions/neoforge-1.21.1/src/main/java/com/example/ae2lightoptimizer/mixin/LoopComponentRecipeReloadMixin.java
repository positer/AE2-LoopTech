package com.example.ae2lightoptimizer.mixin;

import com.example.ae2lightoptimizer.compat.LoopComponentRecipes;
import com.google.gson.JsonElement;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(RecipeManager.class)
abstract class LoopComponentRecipeReloadMixin {
    @ModifyVariable(
            method = "apply(Ljava/util/Map;Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/util/profiling/ProfilerFiller;)V",
            at = @At("HEAD"), argsOnly = true)
    private Map<ResourceLocation, JsonElement> addLoopComponents(Map<ResourceLocation, JsonElement> input) {
        var recipes = new LinkedHashMap<>(input);
        LoopComponentRecipes.extend(recipes, ResourceLocation::parse);
        return recipes;
    }
}
