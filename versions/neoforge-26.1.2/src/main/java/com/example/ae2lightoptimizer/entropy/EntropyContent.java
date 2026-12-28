package com.example.ae2lightoptimizer.entropy;

import appeng.api.config.Actionable;
import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyTypes;
import appeng.core.definitions.AEItems;
import com.example.ae2lightoptimizer.Ae2LightOptimizer;
import com.example.ae2lightoptimizer.block.ModBlocks;
import com.example.ae2lightoptimizer.item.ModItems;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class EntropyContent {
    public static final String ID = "poincare_recurrence_entropy";
    private static final DeferredRegister<FluidType> TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, Ae2LightOptimizer.NAMESPACE);
    private static final DeferredRegister<net.minecraft.world.level.material.Fluid> FLUIDS =
            DeferredRegister.create(Registries.FLUID, Ae2LightOptimizer.NAMESPACE);
    public static final net.neoforged.neoforge.registries.DeferredHolder<FluidType, FluidType> TYPE = TYPES.register(ID, () -> new FluidType(
            FluidType.Properties.create().density(-1000).canDrown(false).canSwim(false)));
    public static final net.neoforged.neoforge.registries.DeferredHolder<net.minecraft.world.level.material.Fluid, EntropyFluid> SOURCE =
            FLUIDS.register(ID, () -> new EntropyFluid(fluidProperties(), true));
    public static final net.neoforged.neoforge.registries.DeferredHolder<net.minecraft.world.level.material.Fluid, EntropyFluid> FLOWING =
            FLUIDS.register("flowing_" + ID, () -> new EntropyFluid(fluidProperties(), false));
    public static final net.neoforged.neoforge.registries.DeferredBlock<LiquidBlock> BLOCK =
            ModBlocks.BLOCKS.registerBlock(ID, p -> new LiquidBlock(SOURCE.get(), p),
                    () -> BlockBehaviour.Properties.ofFullCopy(Blocks.WATER));
    public static final net.neoforged.neoforge.registries.DeferredItem<BucketItem> BUCKET =
            ModItems.ITEMS.registerItem(ID + "_bucket", p -> new BucketItem(SOURCE.get(),
                    p.stacksTo(1).craftRemainder(Items.BUCKET)));

    private EntropyContent() {}

    private static BaseFlowingFluid.Properties fluidProperties() {
        // Two tick intervals averaging half of water's five ticks.
        return new BaseFlowingFluid.Properties(TYPE, SOURCE, FLOWING).block(BLOCK).bucket(BUCKET).tickRate(2);
    }

    public static AEFluidKey key() {
        return AEFluidKey.of(SOURCE.get());
    }

    public static AEKey forgeEnergyKey() {
        return ForgeEnergyKey.KEY;
    }

    private static final class ForgeEnergyKey {
        private static final AEKey KEY = decode();

        private static AEKey decode() {
            // AEKeyTypes.get throws for an unregistered id, including when Applied Flux is absent.
            var fluxId = net.minecraft.resources.Identifier.fromNamespaceAndPath("appflux", "flux");
            var fluxType = AEKeyTypes.getAll().stream()
                    .filter(type -> fluxId.equals(type.getId()))
                    .findFirst().orElse(null);
            if (fluxType == null) return null;
            var encoded = new com.google.gson.JsonObject();
            encoded.addProperty("type", "FE");
            return fluxType.codec().codec().parse(com.mojang.serialization.JsonOps.INSTANCE, encoded).result()
                    .filter(key -> com.example.ae2lightoptimizer.storage.PortableEnergyMath.isForgeEnergy(
                            fluxType.getId().toString(), key.getId().toString()))
                    .orElse(null);
        }
    }

    public static long insert(IManagedGridNode node, long amount, Actionable mode) {
        var grid = node.getGrid();
        return grid == null || !node.isActive() ? 0
                : grid.getStorageService().getInventory().insert(key(), amount, mode, IActionSource.empty());
    }

    public static void register(IEventBus bus) {
        TYPES.register(bus);
        FLUIDS.register(bus);
        NeoForge.EVENT_BUS.addListener(EntropyContent::entityTick);
        NeoForge.EVENT_BUS.addListener(EntropyContent::tooltip);
    }

    private static void entityTick(EntityTickEvent.Post event) {
        var entity = event.getEntity();
        if (!(entity.level() instanceof ServerLevel level)) return;
        if (entity instanceof LivingEntity living && living.isInFluidType(TYPE.get())) {
            var effect = living.getEffect(MobEffects.LEVITATION);
            if (effect == null || effect.getDuration() < 100) {
                living.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 100));
            }
        }
        if (!com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.recrystallizer().worldSingularityImmersionEnabled()) return;
        if (!(entity instanceof ItemEntity item) || !item.isAlive()
                || !item.getItem().is(AEItems.MATTER_BALL.asItem())) return;
        var pos = item.blockPosition();
        if (!level.getBlockState(pos).is(BLOCK.get()) || !level.getFluidState(pos).isSource()) return;
        if (!level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL)) return;
        item.getItem().shrink(1);
        if (item.getItem().isEmpty()) item.discard();
        int yield = com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.recrystallizer().worldSingularityYield();
        var output = new ItemEntity(level, item.getX(), item.getY(), item.getZ(), AEItems.SINGULARITY.stack(yield));
        output.setDefaultPickUpDelay();
        level.addFreshEntity(output);
    }

    private static void tooltip(ItemTooltipEvent event) {
        var stack = event.getItemStack();
        var wrapped = appeng.api.stacks.GenericStack.unwrapItemStack(stack);
        if (stack.is(BUCKET.get()) || (wrapped != null && key().matches(wrapped)) || containsEntropy(stack)
                || cellContainsEntropy(stack)) {
            event.getToolTip().add(lore());
        }
    }

    private static boolean cellContainsEntropy(net.minecraft.world.item.ItemStack stack) {
        var inventory = appeng.api.storage.StorageCells.getCellInventory(stack.copy(), null);
        if (inventory == null) return false;
        for (var entry : inventory.getAvailableStacks()) {
            if (entry.getLongValue() > 0 && entry.getKey() instanceof AEFluidKey fluid
                    && SOURCE.get().isSame(fluid.getFluid())) {
                return true;
            }
        }
        return false;
    }

    public static Component lore() {
        return Component.translatable("tooltip.ae2lpt.poincare_recurrence_entropy")
                .withStyle(net.minecraft.ChatFormatting.GRAY);
    }

    static boolean containsEntropy(net.minecraft.world.item.ItemStack stack) {
        var access = net.neoforged.neoforge.transfer.access.ItemAccess.forStack(stack.copy());
        var handler = access.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Fluid.ITEM);
        if (handler == null) return false;
        for (int i = 0; i < handler.size(); i++) {
            var fluid = handler.getResource(i);
            if (handler.getAmountAsLong(i) > 0 && !fluid.isEmpty() && SOURCE.get().isSame(fluid.getFluid())) return true;
        }
        return false;
    }
}
