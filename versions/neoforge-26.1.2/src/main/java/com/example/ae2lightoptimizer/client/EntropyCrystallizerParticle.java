package com.example.ae2lightoptimizer.client;

import com.example.ae2lightoptimizer.block.ModBlocks;
import com.example.ae2lightoptimizer.world.WorldSimulatorBlock;
import com.example.ae2lightoptimizer.world.WorldSimulatorContent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SimpleAnimatedParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.BlockPos;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

final class EntropyCrystallizerParticle extends SimpleAnimatedParticle {
    static final int TRAVEL_TICKS = 17;
    private final BlockPos machine;

    private EntropyCrystallizerParticle(ClientLevel level, double x, double y, double z,
            double vx, double vy, double vz, SpriteSet sprites) {
        super(level, x, y, z, sprites, 0);
        machine = BlockPos.containing(x, y, z);
        xd = vx;
        yd = vy;
        zd = vz;
        gravity = 0;
        friction = 1;
        hasPhysics = false;
        lifetime = TRAVEL_TICKS;
        quadSize = 0.026f;
        setColor(0xFFFFFF);
        setSpriteFromAge(sprites);
    }

    @Override
    public void tick() {
        var state = level.getBlockState(machine);
        if (!state.is(ModBlocks.ENTROPY_CRYSTALLIZER.get()) || !state.getValue(WorldSimulatorBlock.ACTIVE)) {
            remove();
            return;
        }
        super.tick();
        setAlpha(Math.min(1, (lifetime - age) / 6f));
    }

    static void register(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(WorldSimulatorContent.CRYSTALLIZATION_PARTICLE.get(),
                sprites -> (type, level, x, y, z, vx, vy, vz, random) ->
                        new EntropyCrystallizerParticle(level, x, y, z, vx, vy, vz, sprites));
    }
}
