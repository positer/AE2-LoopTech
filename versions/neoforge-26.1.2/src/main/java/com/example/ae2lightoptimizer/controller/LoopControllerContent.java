package com.example.ae2lightoptimizer.controller;

import appeng.api.AECapabilities;
import appeng.api.networking.GridHelper;
import appeng.api.networking.events.GridControllerChange;
import appeng.blockentity.AEBaseBlockEntity;
import appeng.blockentity.networking.ControllerBlockEntity;
import com.example.ae2lightoptimizer.block.ModBlockEntities;
import com.example.ae2lightoptimizer.block.ModBlocks;
import com.example.ae2lightoptimizer.item.ModItems;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

public final class LoopControllerContent {
    public static final String ID = "loop_me_controller";
    public static final DeferredBlock<LoopControllerBlock> BLOCK = ModBlocks.BLOCKS.registerBlock(ID, LoopControllerBlock::new,
            () -> BlockBehaviour.Properties.of().sound(SoundType.METAL).strength(6).requiresCorrectToolForDrops());
    public static final DeferredItem<BlockItem> ITEM = ModItems.ITEMS.registerSimpleBlockItem(BLOCK);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ControllerBlockEntity>> ENTITY =
            ModBlockEntities.BLOCK_ENTITIES.register(ID, () -> new BlockEntityType<>(LoopControllerEntity::new, BLOCK.get()));

    private LoopControllerContent() {}

    public static void register(IEventBus bus) {
        bus.addListener((RegisterCapabilitiesEvent event) -> {
            event.registerBlockEntity(AECapabilities.IN_WORLD_GRID_NODE_HOST, ENTITY.get(), (controller, side) -> controller);
            event.registerBlockEntity(Capabilities.Energy.BLOCK, ENTITY.get(), ControllerBlockEntity::getEnergyStorage);
        });
        bus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(() -> {
            BLOCK.get().setBlockEntity(ControllerBlockEntity.class, ENTITY.get(), null,
                    (level, pos, state, controller) -> ((LoopControllerEntity) controller).tickController());
            AEBaseBlockEntity.registerBlockEntityItem(ENTITY.get(), ITEM.get());
            GridHelper.addNodeOwnerEventHandler(
                    GridControllerChange.class, LoopControllerEntity.class,
                    (controller, change) -> controller.updateState());
        }));
    }
}
