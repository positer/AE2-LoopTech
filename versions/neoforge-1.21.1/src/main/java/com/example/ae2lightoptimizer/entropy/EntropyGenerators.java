package com.example.ae2lightoptimizer.entropy;

import appeng.api.AECapabilities;
import appeng.api.upgrades.Upgrades;
import appeng.blockentity.AEBaseBlockEntity;
import appeng.core.definitions.AEItems;
import com.example.ae2lightoptimizer.block.ModBlockEntities;
import com.example.ae2lightoptimizer.block.ModBlocks;
import com.example.ae2lightoptimizer.item.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

public final class EntropyGenerators {
    public static final List<DeferredBlock<EntropyGeneratorBlock>> BLOCKS;
    public static final List<DeferredItem<BlockItem>> ITEMS;
    static {
        var blocks = new ArrayList<DeferredBlock<EntropyGeneratorBlock>>();
        var items = new ArrayList<DeferredItem<BlockItem>>();
        for (var tier : com.example.ae2lightoptimizer.storage.LoopStorageTier.values()) {
            if (tier.infinite()) continue;
            String id = tier.id() + "_entropy_recovery_generator";
            var block = ModBlocks.BLOCKS.registerBlock(id, p -> new EntropyGeneratorBlock(p, Math.toIntExact(tier.singleTypeCapacityBytes())),
                    BlockBehaviour.Properties.of().strength(3.5F).sound(SoundType.METAL));
            blocks.add(block);
            items.add(ModItems.ITEMS.registerSimpleBlockItem(block));
        }
        BLOCKS = List.copyOf(blocks);
        ITEMS = List.copyOf(items);
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<EntropyGeneratorEntity>> ENTITY =
            ModBlockEntities.BLOCK_ENTITIES.register("entropy_recovery_generator",
                    () -> BlockEntityType.Builder.of(EntropyGeneratorEntity::new, BLOCKS.stream().map(DeferredBlock::get).toArray(Block[]::new)).build(null));

    private EntropyGenerators() {}

    public static void register(IEventBus bus) {
        EntropyGeneratorMenu.MENUS.register(bus);
        bus.addListener((RegisterCapabilitiesEvent event) -> {
            event.registerBlockEntity(AECapabilities.IN_WORLD_GRID_NODE_HOST, ENTITY.get(), (machine, side) -> machine);
            event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ENTITY.get(), (machine, side) -> machine.fuelPort());
            event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ENTITY.get(), (machine, side) -> machine.energyPort());
        });
        bus.addListener((net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent event) -> event.enqueueWork(() -> {
            for (var block : BLOCKS) {
                block.get().setBlockEntity(EntropyGeneratorEntity.class, ENTITY.get(), null, EntropyGeneratorEntity::tick);
                Upgrades.add(AEItems.SPEED_CARD, block.get(), EntropyGeneratorEntity.UPGRADE_SLOTS);
                Upgrades.add(ModItems.LOOP_CARD.get(), block.get(), 1);
            }
            // A shared entity type uses its state to identify the individual tier in the menu.
            AEBaseBlockEntity.registerBlockEntityItem(ENTITY.get(), ITEMS.getFirst().get());
        }));
    }
}
