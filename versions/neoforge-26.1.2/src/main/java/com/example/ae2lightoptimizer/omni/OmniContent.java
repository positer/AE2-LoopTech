package com.example.ae2lightoptimizer.omni;

import net.neoforged.neoforge.registries.*;
import net.neoforged.bus.api.IEventBus;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.entity.BlockEntityType;

public final class OmniContent {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks("ae2lpt");
    public static final DeferredRegister<net.minecraft.core.particles.ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, "ae2lpt");
    public static final DeferredHolder<net.minecraft.core.particles.ParticleType<?>, net.minecraft.core.particles.SimpleParticleType> PULSE = PARTICLES.register("omni_pulse", () -> new net.minecraft.core.particles.SimpleParticleType(false) {});
    /** Ring particle shown while a formed Loop Factory structure is wirelessly bridged. */
    public static final DeferredHolder<net.minecraft.core.particles.ParticleType<?>, net.minecraft.core.particles.SimpleParticleType> ORBIT = PARTICLES.register("omni_orbit", () -> new net.minecraft.core.particles.SimpleParticleType(false) {});
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems("ae2lpt");
    public static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, "ae2lpt");
    public static final DeferredBlock<OmniConnectorBlock> BLOCK = BLOCKS.registerBlock("omnidirectional_connector", OmniConnectorBlock::new,
            () -> net.minecraft.world.level.block.state.BlockBehaviour.Properties.ofFullCopy(appeng.core.definitions.AEBlocks.WIRELESS_ACCESS_POINT.block()));
    public static final DeferredItem<BlockItem> ITEM = ITEMS.registerSimpleBlockItem(BLOCK);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<OmniConnectorBlockEntity>> ENTITY = ENTITIES.register("omnidirectional_connector",
            () -> new BlockEntityType<>(OmniConnectorBlockEntity::new, BLOCK.get()));
    public static final DeferredBlock<LoopWirelessBridgeCoreBlock> BRIDGE_CORE_BLOCK = BLOCKS.registerBlock("loop_wireless_bridge_core", LoopWirelessBridgeCoreBlock::new,
            () -> net.minecraft.world.level.block.state.BlockBehaviour.Properties.of().strength(3.5F).sound(net.minecraft.world.level.block.SoundType.METAL));
    public static final DeferredItem<BlockItem> BRIDGE_CORE_ITEM = ITEMS.registerSimpleBlockItem(BRIDGE_CORE_BLOCK);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<OmniConnectorBlockEntity>> BRIDGE_CORE_ENTITY = ENTITIES.register("loop_wireless_bridge_core",
            () -> new BlockEntityType<>(OmniContent::createBridgeCore, BRIDGE_CORE_BLOCK.get()));
    private static OmniConnectorBlockEntity createBridgeCore(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        return new OmniConnectorBlockEntity(BRIDGE_CORE_ENTITY.get(), pos, state);
    }
    public static void register(IEventBus bus) {
        com.example.ae2lightoptimizer.LegacyNamespace.bind(BLOCKS, bus); com.example.ae2lightoptimizer.LegacyNamespace.bind(ITEMS, bus); com.example.ae2lightoptimizer.LegacyNamespace.bind(PARTICLES, bus); com.example.ae2lightoptimizer.LegacyNamespace.bind(ENTITIES, bus); com.example.ae2lightoptimizer.LegacyNamespace.bind(OmniConnectorMenu.MENUS, bus);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(OmniNetworks::stopped);
    }
    public static void setup() {
        BLOCK.get().setBlockEntity(OmniConnectorBlockEntity.class, ENTITY.get(), (level, pos, state, endpoint) -> {
            // A small stable cadence; native random display ticks alone are too sparse for one block.
            if (Math.floorMod(level.getGameTime() + pos.asLong(), 12) == 0)
                BLOCK.get().animateTick(state, level, pos, level.getRandom());
            // Re-check the factory structure once per second so a machine that finished loading after the
            // neighbour update still joins the channel's factory network.
            if (!level.isClientSide() && Math.floorMod(level.getGameTime() + pos.asLong(), 20) == 0)
                endpoint.refreshFactoryLink();
        }, null);
        appeng.blockentity.AEBaseBlockEntity.registerBlockEntityItem(ENTITY.get(), ITEM.get());
        BRIDGE_CORE_BLOCK.get().setBlockEntity(OmniConnectorBlockEntity.class, BRIDGE_CORE_ENTITY.get(), null, null);
        appeng.blockentity.AEBaseBlockEntity.registerBlockEntityItem(BRIDGE_CORE_ENTITY.get(), BRIDGE_CORE_ITEM.get());
    }
    private OmniContent() {}
}
