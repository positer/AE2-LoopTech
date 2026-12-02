package com.example.ae2lightoptimizer.mixin;
import net.minecraft.world.level.chunk.LightChunkGetter;
import net.minecraft.world.level.lighting.LightEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
@Mixin(LightEngine.class)
public interface HubLightReaderAccess {
    @Accessor("chunkSource") LightChunkGetter ae2lpt$chunkSource();
}
