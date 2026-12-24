package com.example.ae2lightoptimizer.client;

import appeng.api.client.StorageCellModels;
import com.example.ae2lightoptimizer.Ae2LightOptimizer;
import com.example.ae2lightoptimizer.item.ModItems;
import com.example.ae2lightoptimizer.storage.LoopStorageTier;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.InitializeClientRegistriesEvent;

@Mod(value = Ae2LightOptimizer.MOD_ID, dist = Dist.CLIENT)
public final class Ae2LightOptimizerClient {
    private static void registerScreens(net.neoforged.neoforge.client.event.RegisterMenuScreensEvent event) {
        appeng.client.InitScreens.register(event, com.example.ae2lightoptimizer.entropy.EntropyGeneratorMenu.TYPE.get(),
                EntropyGeneratorScreen::new, "/screens/ae2lpt_entropy_generator.json");
        appeng.client.InitScreens.register(event, com.example.ae2lightoptimizer.world.WorldSimulatorMenu.TYPE.get(),
                WorldSimulatorScreen::new, "/screens/ae2lpt_loop_world_simulator.json");
        appeng.client.InitScreens.register(event, com.example.ae2lightoptimizer.world.WorldSimulatorMenu.RECRYSTALLIZER_TYPE.get(),
                WorldSimulatorScreen::new, "/screens/ae2lpt_recurrence_entropy_recrystallizer.json");
        appeng.client.InitScreens.register(event,
                com.example.ae2lightoptimizer.menu.LoopIntegratedCpuMenu.TYPE.get(),
                LoopIntegratedCpuScreen::new, "/screens/ae2lpt_loop_integrated_cpu.json");
        appeng.client.InitScreens.register(event, com.example.ae2lightoptimizer.omni.OmniConnectorMenu.TYPE.get(), OmniConnectorScreen::new, "/screens/ae2lightoptimizer_omni_connector.json");
        appeng.client.InitScreens.register(event, com.example.ae2lightoptimizer.factory.FactoryPanelRecipeMenu.TYPE.get(), FactoryPanelRecipeScreen::new, "/screens/ae2lightoptimizer_factory_panel_recipe.json");
        appeng.client.InitScreens.register(event,
                com.example.ae2lightoptimizer.factory.FactoryEditorMenu.TYPE.get(),
                FactoryEditorScreen::new, "/screens/ae2lightoptimizer_factory_editor.json");
        appeng.client.InitScreens.register(event,
                com.example.ae2lightoptimizer.menu.CraftingRipperMenu.TYPE.get(),
                CraftingRipperScreen::new, "/screens/ae2lightoptimizer_crafting_ripper.json");
        appeng.client.InitScreens.register(event,
                com.example.ae2lightoptimizer.menu.LoopPatternProviderProviderMenu.TYPE.get(),
                LoopPatternProviderProviderScreen::new, "/screens/ae2lpt_loop_pattern_provider_provider.json");
        appeng.client.InitScreens.register(event,
                com.example.ae2lightoptimizer.menu.LoopTickerMenu.TYPE.get(),
                LoopTickerScreen::new, "/screens/ae2lightoptimizer_loop_ticker.json");
        appeng.client.InitScreens.register(event,
                com.example.ae2lightoptimizer.menu.LoopTickerMenu.PART_TYPE.get(),
                LoopTickerScreen::new, "/screens/ae2lightoptimizer_loop_ticker.json");
    }

    public Ae2LightOptimizerClient(IEventBus modEventBus) {
        modEventBus.addListener(EntropyFluidClient::register);
        modEventBus.addListener(OmniWhiteSprite::register);
        modEventBus.addListener(HubControllerMeshSprite::register);
        modEventBus.addListener(LoopControllerSprite::register);
        modEventBus.addListener(RecurrenceEntropyRecrystallizerSprites::register);
        modEventBus.addListener(PurifiedLoopCrystalSprite::register);
        modEventBus.addListener(RecurrenceEntropyRecrystallizerParticle::register);
        modEventBus.addListener(RecurrenceEntropyRecrystallizerRenderer::register);
        modEventBus.addListener(OmniPulseParticle::register);
        modEventBus.addListener(OmniOrbitParticle::register);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(FactoryEncoderClient::scroll);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(FactoryEncoderClient::use);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(FactoryEncoderClient::render);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(FactoryEncoderClient::renderGui);
        modEventBus.addListener(LoopIntegratedCpuModel::register);
        modEventBus.addListener(Ae2LightOptimizerClient::registerScreens);
        modEventBus.addListener(Ae2LightOptimizerClient::initializeClientRegistries);
    }

    private static void initializeClientRegistries(InitializeClientRegistriesEvent event) {
        StorageCellModels.registerModel(ModItems.LOOP_STORAGE_CELL_1K, model(LoopStorageTier.SIZE_1K));
        StorageCellModels.registerModel(ModItems.LOOP_STORAGE_CELL_4K, model(LoopStorageTier.SIZE_4K));
        StorageCellModels.registerModel(ModItems.LOOP_STORAGE_CELL_16K, model(LoopStorageTier.SIZE_16K));
        StorageCellModels.registerModel(ModItems.LOOP_STORAGE_CELL_64K, model(LoopStorageTier.SIZE_64K));
        StorageCellModels.registerModel(ModItems.LOOP_STORAGE_CELL_256K, model(LoopStorageTier.SIZE_256K));
        StorageCellModels.registerModel(ModItems.LOOP_STORAGE_CELL_1M, model(LoopStorageTier.SIZE_1M));
        StorageCellModels.registerModel(ModItems.LOOP_STORAGE_CELL_4M, model(LoopStorageTier.SIZE_4M));
        StorageCellModels.registerModel(ModItems.LOOP_STORAGE_CELL_16M, model(LoopStorageTier.SIZE_16M));
        StorageCellModels.registerModel(ModItems.LOOP_STORAGE_CELL_64M, model(LoopStorageTier.SIZE_64M));
        StorageCellModels.registerModel(ModItems.LOOP_STORAGE_CELL_256M, model(LoopStorageTier.SIZE_256M));
        StorageCellModels.registerModel(ModItems.INFINITE_LOOP_STORAGE_CELL, model(LoopStorageTier.INFINITE));
    }

    private static Identifier model(LoopStorageTier tier) {
        return Identifier.fromNamespaceAndPath(
                Ae2LightOptimizer.NAMESPACE,
                "block/drive/cells/" + tier.id() + "_loop_storage_cell");
    }
}