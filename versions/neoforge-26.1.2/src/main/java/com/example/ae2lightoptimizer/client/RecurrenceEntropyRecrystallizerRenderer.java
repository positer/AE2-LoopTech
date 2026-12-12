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

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

final class RecurrenceEntropyRecrystallizerRenderer
        implements BlockEntityRenderer<WorldSimulatorBlockEntity, RecurrenceEntropyRecrystallizerRenderer.RenderState> {
    private final ItemModelResolver items;

    RecurrenceEntropyRecrystallizerRenderer(BlockEntityRendererProvider.Context context) {
        items = context.itemModelResolver();
    }

    static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.RECURRENCE_ENTROPY_RECRYSTALLIZER.get(), RecurrenceEntropyRecrystallizerRenderer::new);
    }

    @Override public RenderState createRenderState() { return new RenderState(); }

    @Override
    public void extractRenderState(WorldSimulatorBlockEntity machine, RenderState state, float partialTick,
            Vec3 camera, @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderer.super.extractRenderState(machine, state, partialTick, camera, crumblingOverlay);
        state.input.clear();
        state.active = machine.getBlockState().getValue(WorldSimulatorBlock.ACTIVE)
                && !machine.recrystallizerDisplayInput().isEmpty() && machine.getLevel() != null;
        if (!state.active) return;

        emitParticles(machine);
        state.time = machine.getLevel().getGameTime() % 200 + partialTick;
        items.updateForTopItem(state.input, machine.recrystallizerDisplayInput(), ItemDisplayContext.FIXED,
                machine.getLevel(), null, (int) machine.getBlockPos().asLong());
    }

    @Override
    public void submit(RenderState state, PoseStack pose, SubmitNodeCollector nodes, CameraRenderState camera) {
        if (!state.active) return;
        pose.pushPose();
        placeInput(pose, state.time);
        state.input.submit(pose, nodes, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }

    static final class RenderState extends BlockEntityRenderState {
        final ItemStackRenderState input = new ItemStackRenderState();
        boolean active;
        float time;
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
