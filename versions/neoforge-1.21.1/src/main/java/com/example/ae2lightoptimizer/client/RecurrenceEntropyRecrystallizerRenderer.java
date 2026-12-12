package com.example.ae2lightoptimizer.client;

import com.example.ae2lightoptimizer.block.ModBlockEntities;
import com.example.ae2lightoptimizer.world.WorldSimulatorBlock;
import com.example.ae2lightoptimizer.world.WorldSimulatorBlockEntity;
import com.example.ae2lightoptimizer.world.WorldSimulatorContent;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

import net.minecraft.client.renderer.MultiBufferSource;

final class RecurrenceEntropyRecrystallizerRenderer implements BlockEntityRenderer<WorldSimulatorBlockEntity> {
    RecurrenceEntropyRecrystallizerRenderer(BlockEntityRendererProvider.Context context) {}

    static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.RECURRENCE_ENTROPY_RECRYSTALLIZER.get(), RecurrenceEntropyRecrystallizerRenderer::new);
    }

    @Override
    public void render(WorldSimulatorBlockEntity machine, float partialTick, PoseStack pose,
            MultiBufferSource buffers, int light, int overlay) {
        if (!machine.getBlockState().getValue(WorldSimulatorBlock.ACTIVE)
                || machine.recrystallizerDisplayInput().isEmpty() || machine.getLevel() == null) return;

        emitParticles(machine);
        float time = machine.getLevel().getGameTime() % 200 + partialTick;
        pose.pushPose();
        placeInput(pose, time);
        Minecraft.getInstance().getItemRenderer().renderStatic(machine.recrystallizerDisplayInput(),
                ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers, machine.getLevel(),
                (int) machine.getBlockPos().asLong());
        pose.popPose();
    }

    private static void emitParticles(WorldSimulatorBlockEntity machine) {
        if (Minecraft.getInstance().isPaused() || !appeng.core.AEConfig.instance().isEnableEffects()
                || !machine.claimRecrystallizerParticleEmission()) return;
        var level = machine.getLevel();
        var center = machine.getBlockPos().getCenter();
        var random = level.getRandom();
        for (int i = 0; i < 2; i++) {
            double x = (random.nextDouble() - 0.5) * 0.62;
            double y = (random.nextDouble() - 0.5) * 0.62;
            double z = (random.nextDouble() - 0.5) * 0.62;
            double outer = Math.max(Math.abs(x), Math.max(Math.abs(y), Math.abs(z)));
            if (outer < 0.08) continue;
            double travel = RecurrenceEntropyRecrystallizerParticle.TRAVEL_TICKS;
            level.addParticle(WorldSimulatorContent.RECRYSTALLIZATION_PARTICLE.get(), center.x + x, center.y + y,
                    center.z + z, -x / travel, -y / travel, -z / travel);
        }
    }

    private static void placeInput(PoseStack pose, float time) {
        pose.translate(0.5, 0.5 + Math.sin(time * Math.PI / 25) * 0.035, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(time * 3.6f));
        pose.scale(0.55f, 0.55f, 0.55f);
    }
}
