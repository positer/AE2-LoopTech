package com.example.ae2lightoptimizer.integration;

import appeng.api.parts.IPartHost;
import com.example.ae2lightoptimizer.api.LoopTickerHost;
import com.example.ae2lightoptimizer.block.LoopTickerBlockEntity;
import com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig;
import com.example.ae2lightoptimizer.part.LoopTickerPart;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;

public final class LoopTickerTarget {
    public static final TagKey<Block> BLOCK_BLACKLIST =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("ae2lpt", "loop_ticker_blacklist"));
    public static final TagKey<BlockEntityType<?>> BLOCK_ENTITY_BLACKLIST =
            TagKey.create(Registries.BLOCK_ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("ae2lpt", "loop_ticker_blacklist"));

    // Protect a server tick even if a branching arrangement would multiply millions of calls.
    private static final LoopTickerCascade<LoopTickerHost> CASCADE =
            new LoopTickerCascade<>(LoopTechRuntimeConfig.loopTicker().cascadeWorkLimit());
    private static final Direction[] SIDES = Direction.values();

    private LoopTickerTarget() {}

    public static void refreshCascadeLimit() {
        CASCADE.setWorkLimit(LoopTechRuntimeConfig.loopTicker().cascadeWorkLimit());
    }

    public static void accelerate(LoopTickerHost source, ServerLevel server, BlockPos target, int times) {
        if (!LoopTechRuntimeConfig.loopTicker().enabled()) return;
        CASCADE.run(source, times, () -> tickTarget(source, server, target));
    }

    private static boolean tickTarget(LoopTickerHost source, ServerLevel server, BlockPos target) {
        var cfg = LoopTechRuntimeConfig.loopTicker();
        if (!cfg.enabled() || !server.hasChunkAt(target) || !server.shouldTickBlocksAt(target)) return false;
        var state = server.getBlockState(target);
        if (state.isAir() || state.is(BLOCK_BLACKLIST)) return false;
        var entity = server.getBlockEntity(target);
        if (entity != null && !entity.isRemoved()
                && BuiltInRegistries.BLOCK_ENTITY_TYPE.wrapAsHolder(entity.getType()).is(BLOCK_ENTITY_BLACKLIST)) {
            return false;
        }
        if (entity instanceof LoopTickerBlockEntity ticker && !entity.isRemoved()) {
            if (!cfg.allowCascade() || !source.payForAdvance()) return false;
            ticker.accelerate();
            return true;
        }
        if (entity instanceof IPartHost host && !entity.isRemoved()) {
            boolean hasTicker = false;
            // Queue in reverse: the iterative cascade executes the top frame first.
            for (int i = SIDES.length - 1; i >= 0; i--) {
                if (host.getPart(SIDES[i]) instanceof LoopTickerPart ticker) {
                    if (!cfg.allowCascade()) return false;
                    if (!hasTicker && !source.payForAdvance()) return false;
                    hasTicker = true;
                    ticker.accelerateFromTicker();
                }
            }
            if (hasTicker) return true;
        }
        @SuppressWarnings("unchecked")
        var ticker = entity != null && !entity.isRemoved() && state.getBlock() instanceof EntityBlock block
                ? (BlockEntityTicker<BlockEntity>) block.getTicker(server, state, entity.getType()) : null;
        if (ticker == null && !state.isRandomlyTicking()) return false;
        if (!source.payForAdvance()) return false;
        if (ticker != null) ticker.tick(server, target, state, entity);
        state = server.getBlockState(target);
        if (state.isRandomlyTicking()) state.randomTick(server, target, server.getRandom());
        return true;
    }
}
