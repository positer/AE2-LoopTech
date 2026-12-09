package com.example.ae2lightoptimizer.entropy;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;

public final class EntropyFluid extends BaseFlowingFluid {
    private final boolean source;

    public EntropyFluid(Properties properties, boolean source) {
        super(properties);
        this.source = source;
        registerDefaultState(getStateDefinition().any().setValue(LEVEL, 7).setValue(FALLING, false));
    }

    @Override
    protected void createFluidStateDefinition(StateDefinition.Builder<Fluid, FluidState> builder) {
        super.createFluidStateDefinition(builder);
        builder.add(LEVEL);
    }

    @Override
    public boolean isSource(FluidState state) {
        return source;
    }

    @Override
    public int getAmount(FluidState state) {
        return source ? 8 : state.getValue(LEVEL);
    }

    @Override
    public int getTickDelay(net.minecraft.world.level.LevelReader level) {
        return level instanceof net.minecraft.world.level.Level world && world.getGameTime() % 5 >= 2 ? 3 : 2;
    }

    @Override
    public Vec3 getFlow(BlockGetter level, BlockPos pos, FluidState state) {
        Vec3 flow = super.getFlow(level, pos, state);
        return new Vec3(flow.x, -flow.y, flow.z);
    }
}
