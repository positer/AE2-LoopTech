package com.example.ae2lightoptimizer.client;

import com.example.ae2lightoptimizer.entropy.EntropyContent;
import net.minecraft.resources.ResourceLocation;

final class EntropyFluidClient {
    private EntropyFluidClient() {}

    private static ResourceLocation texture(String path) {
        return ResourceLocation.fromNamespaceAndPath("ae2lpt", path);
    }

    static void register(net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent event) {
        var still = texture("block/poincare_recurrence_entropy_still");
        var flow = texture("block/poincare_recurrence_entropy_flow");
        event.registerFluidType(new net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions() {
            @Override public ResourceLocation getStillTexture() { return still; }
            @Override public ResourceLocation getFlowingTexture() { return flow; }
            @Override public int getTintColor() { return 0xffffffff; }
        }, EntropyContent.TYPE.get());
    }
}
