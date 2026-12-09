package com.example.ae2lightoptimizer.client;

import com.example.ae2lightoptimizer.entropy.EntropyContent;
import net.minecraft.resources.Identifier;

final class EntropyFluidClient {
    private EntropyFluidClient() {}

    private static Identifier texture(String path) {
        return Identifier.fromNamespaceAndPath("ae2lpt", path);
    }

    static void register(net.neoforged.neoforge.client.event.RegisterFluidModelsEvent event) {
        var still = texture("block/poincare_recurrence_entropy_still");
        var flow = texture("block/poincare_recurrence_entropy_flow");
        var model = new net.minecraft.client.renderer.block.FluidModel.Unbaked(
                new net.minecraft.client.resources.model.sprite.Material(still),
                new net.minecraft.client.resources.model.sprite.Material(flow), null, null, null);
        event.register(model, EntropyContent.SOURCE, EntropyContent.FLOWING);
    }
}
