package com.example.ae2lightoptimizer;

import appeng.api.AECapabilities;
import com.example.ae2lightoptimizer.compat.CrystalScienceCompat;
import com.example.ae2lightoptimizer.factory.FactoryContent;
import com.example.ae2lightoptimizer.omni.OmniContent;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.registries.DeferredHolder;
import com.example.ae2lightoptimizer.world.WorldSimulatorContent;
import net.neoforged.fml.ModContainer;
import appeng.api.storage.StorageCells;
import appeng.api.upgrades.Upgrades;
import appeng.core.definitions.AEItems;
import com.example.ae2lightoptimizer.block.ModBlockEntities;
import com.example.ae2lightoptimizer.integration.LoopTickerPower;
import com.example.ae2lightoptimizer.block.ModBlocks;
import com.example.ae2lightoptimizer.item.ModItems;
import com.example.ae2lightoptimizer.storage.LoopStorageCellHandler;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

@Mod(Ae2LightOptimizer.MOD_ID)
public final class Ae2LightOptimizer {
    public static final String MOD_ID = "ae2lpt";
    public static final String NAMESPACE = MOD_ID;
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, NAMESPACE);
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> AE2_LIGHTOPTIMIZER_TAB =
            CREATIVE_TABS.register("ae2_lightoptimizer", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.ae2lpt"))
                    .icon(() -> ModItems.LOOP_CRYSTAL.get().getDefaultInstance())
                    .displayItems((parameters, output) -> displayLoopTechItems(output))
                    .build());

    private static void displayLoopTechItems(CreativeModeTab.Output output) {
        // ME networking and the integration hub.
        output.accept(com.example.ae2lightoptimizer.entropy.EntropyContent.BUCKET.get());
        com.example.ae2lightoptimizer.entropy.EntropyGenerators.ITEMS.forEach(item -> output.accept(item.get()));
        output.accept(OmniContent.ITEM.get());
        output.accept(com.example.ae2lightoptimizer.controller.LoopControllerContent.ITEM.get());
        output.accept(ModItems.HUB_FRAME.get());
        output.accept(ModItems.HUB_GLASS.get());
        output.accept(ModItems.HUB_PLACEHOLDER.get());
        output.accept(OmniContent.BRIDGE_CORE_ITEM.get());

        // Crafting CPUs, planning terminals and automatic patterns.
        output.accept(ModItems.LOOP_INTEGRATED_CPU.get());
        output.accept(ModItems.SUPERCOMPUTING_CRAFTING_OPTIMIZER_INTERFACE.get());
        output.accept(ModItems.RECIPE_RING_SOLVER_TERMINAL.get());
        output.accept(ModItems.CRAFTING_RIPPER.get());
        output.accept(ModItems.LOOP_PATTERN_PROVIDER_PROVIDER.get());

        // Factory networking, execution and pattern authoring.
        output.accept(FactoryContent.CABLE_ITEM.get());
        output.accept(FactoryContent.TERMINAL_ITEM.get());
        output.accept(FactoryContent.PROVIDER_ITEM.get());
        output.accept(FactoryContent.PANEL.get());
        output.accept(FactoryContent.ENCODER.get());
        output.accept(ModItems.LOOP_FACTORY_PATTERN.get());

        // Machine acceleration, material processing and upgrades.
        output.accept(ModItems.LOOP_TICKER.get());
        output.accept(ModItems.LOOP_TICKER_PART.get());
        output.accept(ModItems.LOOP_CONDENSER.get());
        output.accept(ModItems.WORLD_SIMULATOR.get());
        output.accept(ModItems.RECURRENCE_ENTROPY_RECRYSTALLIZER.get());
        output.accept(ModItems.LOOP_CARD.get());

        // Storage components, installed cells and portable cells by tier.
        ModItems.loopStorageItems().forEach(output::accept);
        ModItems.PORTABLE_LOOP_STORAGE_CELLS.forEach(
                cell -> cell.get().emptyAndFullStacks().forEach(output::accept));

        // Crystal materials and optional crop-growth variants.
        output.accept(ModItems.LOOP_CRYSTAL_FRAGMENT.get());
        output.accept(ModItems.LOOP_CRYSTAL.get());
        output.accept(ModItems.LOOP_CRYSTAL_BLOCK.get());
        output.accept(ModItems.LOOP_CRYSTAL_POWDER.get());
        output.accept(ModItems.LOOP_CIRCUIT_BOARD.get());
        output.accept(ModItems.LOOP_PROCESSOR.get());
        if (ModList.get().isLoaded("ae2cs")) {
            CrystalScienceCompat.display(output);
        }
    }

    public Ae2LightOptimizer(IEventBus modEventBus, ModContainer container) {
        com.example.ae2lightoptimizer.config.LoopTechConfig.register(modEventBus, container);
        com.example.ae2lightoptimizer.loot.ModLootModifiers.register(modEventBus);
        com.example.ae2lightoptimizer.entropy.EntropyContent.register(modEventBus);
        com.example.ae2lightoptimizer.entropy.EntropyGenerators.register(modEventBus);
        WorldSimulatorContent.register(modEventBus, container);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.event.ModifyRecipeJsonsEvent event) ->
                        com.example.ae2lightoptimizer.compat.LoopComponentRecipes.extend(
                                event.getRecipeJsons(), net.minecraft.resources.Identifier::parse));
        com.example.ae2lightoptimizer.hub.HubContent.register(modEventBus);
        verifyTakeoverTargetLoads();
        com.example.ae2lightoptimizer.omni.OmniContent.register(modEventBus);
        com.example.ae2lightoptimizer.controller.LoopControllerContent.register(modEventBus);
        modEventBus.addListener(com.example.ae2lightoptimizer.menu.RipperPatternAccessPacket::register);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                com.example.ae2lightoptimizer.block.CraftingRipperLogic::onDatapackSync);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.event.OnDatapackSyncEvent event) ->
                        event.sendRecipes(appeng.recipes.AERecipeTypes.CELL_DISASSEMBLY));
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                com.example.ae2lightoptimizer.block.CraftingRipperLogic::onServerTick);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                com.example.ae2lightoptimizer.block.LoopPatternProviderProviderLogic::onServerTick);
        com.example.ae2lightoptimizer.LegacyNamespace.bind(ModBlocks.BLOCKS, modEventBus);
        com.example.ae2lightoptimizer.factory.FactoryContent.register(modEventBus);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(com.example.ae2lightoptimizer.factory.FactoryServer::tick);
        com.example.ae2lightoptimizer.LegacyNamespace.bind(ModItems.ITEMS, modEventBus);
        if (net.neoforged.fml.ModList.get().isLoaded("ae2cs")) com.example.ae2lightoptimizer.compat.CrystalScienceCompat.register(modEventBus);
        com.example.ae2lightoptimizer.storage.CellExcess.bootstrap();
        com.example.ae2lightoptimizer.LegacyNamespace.bind(com.example.ae2lightoptimizer.factory.FactoryPatternData.COMPONENTS, modEventBus);
        com.example.ae2lightoptimizer.LegacyNamespace.bind(CREATIVE_TABS, modEventBus);
        com.example.ae2lightoptimizer.LegacyNamespace.bind(com.example.ae2lightoptimizer.menu.CraftingRipperMenu.MENUS, modEventBus);
        com.example.ae2lightoptimizer.LegacyNamespace.bind(com.example.ae2lightoptimizer.menu.LoopPatternProviderProviderMenu.MENUS, modEventBus);
        com.example.ae2lightoptimizer.LegacyNamespace.bind(com.example.ae2lightoptimizer.menu.LoopTickerMenu.MENUS, modEventBus);
        com.example.ae2lightoptimizer.LegacyNamespace.bind(ModBlockEntities.BLOCK_ENTITIES, modEventBus);
        modEventBus.addListener(Ae2LightOptimizer::commonSetup);
        LegacyNamespace.bind(com.example.ae2lightoptimizer.menu.LoopIntegratedCpuMenu.MENUS, modEventBus);
        modEventBus.addListener(Ae2LightOptimizer::registerCapabilities);
    }

    private static void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            com.example.ae2lightoptimizer.factory.FactoryContent.setup();
            com.example.ae2lightoptimizer.omni.OmniContent.setup();
            com.example.ae2lightoptimizer.integration.CatalogSmithingPattern.registerDecoder();
            com.example.ae2lightoptimizer.integration.CatalogCraftingPattern.registerDecoder();
            ModBlocks.CRAFTING_RIPPER.get().setBlockEntity(
                    com.example.ae2lightoptimizer.block.CraftingRipperBlockEntity.class,
                    ModBlockEntities.CRAFTING_RIPPER.get(), null, null);
            ModBlocks.LOOP_PATTERN_PROVIDER_PROVIDER.get().setBlockEntity(
                    com.example.ae2lightoptimizer.block.LoopPatternProviderProviderBlockEntity.class,
                    ModBlockEntities.LOOP_PATTERN_PROVIDER_PROVIDER.get(), null, null);
            appeng.blockentity.AEBaseBlockEntity.registerBlockEntityItem(
                    ModBlockEntities.LOOP_PATTERN_PROVIDER_PROVIDER.get(), ModItems.LOOP_PATTERN_PROVIDER_PROVIDER.get());
            Upgrades.add(ModItems.LOOP_CARD.get(), ModBlocks.CRAFTING_RIPPER.get(), 1);
            @SuppressWarnings({"unchecked", "rawtypes"})
            var condenserType = (net.minecraft.world.level.block.entity.BlockEntityType)
                    ModBlockEntities.LOOP_CONDENSER.get();
            @SuppressWarnings({"unchecked", "rawtypes"})
            var tickerType26 = (net.minecraft.world.level.block.entity.BlockEntityType)
                    ModBlockEntities.LOOP_TICKER.get();
            ModBlocks.LOOP_TICKER.get().setBlockEntity(
                    com.example.ae2lightoptimizer.block.LoopTickerBlockEntity.class, tickerType26, null, null);
            ModBlocks.LOOP_CONDENSER.get().setBlockEntity(
                    appeng.blockentity.misc.CondenserBlockEntity.class, condenserType, null, null);
            ModBlocks.LOOP_INTEGRATED_CPU.get().setBlockEntity(
                    com.example.ae2lightoptimizer.block.LoopIntegratedCpuBlockEntity.class,
                    ModBlockEntities.LOOP_INTEGRATED_CPU.get(), null, null);
            appeng.blockentity.AEBaseBlockEntity.registerBlockEntityItem(
                    ModBlockEntities.LOOP_INTEGRATED_CPU.get(), ModItems.LOOP_INTEGRATED_CPU.get());
            Upgrades.add(AEItems.SPEED_CARD, ModBlocks.LOOP_TICKER.get(), 4);
            Upgrades.add(AEItems.SPEED_CARD, ModItems.LOOP_TICKER_PART.get(), 4);
            LoopTickerPower.setup();
            appeng.blockentity.AEBaseBlockEntity.registerBlockEntityItem(ModBlockEntities.LOOP_CONDENSER.get(), ModItems.LOOP_CONDENSER.get());
            appeng.blockentity.AEBaseBlockEntity.registerBlockEntityItem(ModBlockEntities.LOOP_TICKER.get(), ModItems.LOOP_TICKER.get());
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(com.example.ae2lightoptimizer.integration.CondenserLoopService::onServerTick);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(com.example.ae2lightoptimizer.integration.LoopTickerService::onServerTick);
            StorageCells.addCellHandler(LoopStorageCellHandler.INSTANCE);
            for (var cell : java.util.List.of(ModItems.LOOP_STORAGE_CELL_1K, ModItems.LOOP_STORAGE_CELL_4K, ModItems.LOOP_STORAGE_CELL_16K, ModItems.LOOP_STORAGE_CELL_64K, ModItems.LOOP_STORAGE_CELL_256K, ModItems.LOOP_STORAGE_CELL_1M, ModItems.LOOP_STORAGE_CELL_4M, ModItems.LOOP_STORAGE_CELL_16M, ModItems.LOOP_STORAGE_CELL_64M, ModItems.LOOP_STORAGE_CELL_256M, ModItems.INFINITE_LOOP_STORAGE_CELL)) {
                Upgrades.add(AEItems.FUZZY_CARD, cell.get(), 1);
                Upgrades.add(AEItems.INVERTER_CARD, cell.get(), 1);
            }
            for (var cell : ModItems.PORTABLE_LOOP_STORAGE_CELLS) {
                var item = cell.get();
                Upgrades.add(ModItems.LOOP_CARD.get(), item, 1);
                Upgrades.add(AEItems.FUZZY_CARD, item, 1);
                Upgrades.add(AEItems.INVERTER_CARD, item, 1);
                Upgrades.add(AEItems.EQUAL_DISTRIBUTION_CARD, item, 1);
                Upgrades.add(AEItems.VOID_CARD, item, 1);
                Upgrades.add(AEItems.ENERGY_CARD, item, 2);
            }
        });
    }

    private static void verifyTakeoverTargetLoads() {
        try {
            // Forces all required calculation and execution targets to transform at startup.
            var loader = Ae2LightOptimizer.class.getClassLoader();
            Class.forName("appeng.crafting.CraftingCalculation", false, loader);
            Class.forName("appeng.helpers.patternprovider.PatternProviderLogic", false, loader);
            Class.forName("appeng.crafting.CraftingPlan", false, loader);
            Class.forName("appeng.crafting.execution.ExecutingCraftingJob", false, loader);
            Class.forName("appeng.crafting.execution.ExecutingCraftingJob$TaskProgress", false, loader);
            Class.forName("appeng.crafting.execution.CraftingCpuLogic", false, loader);
            Class.forName("appeng.crafting.execution.ElapsedTimeTracker", false, loader);
        } catch (ClassNotFoundException missingAe2Internals) {
            throw new IllegalStateException("Cannot install the AE2 global crafting takeover", missingAe2Internals);
        }
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(AECapabilities.IN_WORLD_GRID_NODE_HOST, com.example.ae2lightoptimizer.omni.OmniContent.ENTITY.get(), (host, context) -> host);
        event.registerBlockEntity(AECapabilities.IN_WORLD_GRID_NODE_HOST, com.example.ae2lightoptimizer.omni.OmniContent.BRIDGE_CORE_ENTITY.get(), (host, context) -> host);
        event.registerBlockEntity(AECapabilities.IN_WORLD_GRID_NODE_HOST,
                ModBlockEntities.LOOP_INTEGRATED_CPU.get(), (cpu, context) -> cpu);
        com.example.ae2lightoptimizer.storage.PortableLoopEnergy.registerCapabilities(event);
        event.registerBlockEntity(net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK,
                ModBlockEntities.LOOP_CONDENSER.get(), (host, side) -> host.getExternalInv().toResourceHandler());
        event.registerBlockEntity(net.neoforged.neoforge.capabilities.Capabilities.Fluid.BLOCK,
                ModBlockEntities.LOOP_CONDENSER.get(), (host, side) -> host.getFluidHandler());
        event.registerBlockEntity(AECapabilities.IN_WORLD_GRID_NODE_HOST, com.example.ae2lightoptimizer.factory.FactoryContent.ENTITY.get(), (host, side) -> host);
        event.registerBlockEntity(AECapabilities.IN_WORLD_GRID_NODE_HOST,
                ModBlockEntities.CRAFTING_RIPPER.get(), (ripper, side) -> ripper);
        event.registerBlockEntity(AECapabilities.IN_WORLD_GRID_NODE_HOST,
                ModBlockEntities.LOOP_PATTERN_PROVIDER_PROVIDER.get(), (broadcaster, side) -> broadcaster);
        event.registerBlockEntity(
                AECapabilities.IN_WORLD_GRID_NODE_HOST,
                ModBlockEntities.RECIPE_RING_SOLVER_TERMINAL.get(),
                (terminal, ignoredContext) -> terminal);
        event.registerBlockEntity(
                AECapabilities.IN_WORLD_GRID_NODE_HOST,
                ModBlockEntities.SUPERCOMPUTING_CRAFTING_OPTIMIZER_INTERFACE.get(),
                (optimizer, ignoredContext) -> optimizer);
        event.registerBlockEntity(
                AECapabilities.IN_WORLD_GRID_NODE_HOST,
                ModBlockEntities.LOOP_CONDENSER.get(),
                (condenser, ignoredContext) -> condenser);
        event.registerBlockEntity(AECapabilities.IN_WORLD_GRID_NODE_HOST,
                ModBlockEntities.LOOP_TICKER.get(), (ticker, ignoredContext) -> ticker);
    }

}
