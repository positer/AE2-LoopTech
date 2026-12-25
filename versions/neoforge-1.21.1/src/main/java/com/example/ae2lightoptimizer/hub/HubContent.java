package com.example.ae2lightoptimizer.hub;
import com.example.ae2lightoptimizer.block.ModBlockEntities;
import com.example.ae2lightoptimizer.block.ModBlocks;
import com.example.ae2lightoptimizer.item.ModItems;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;

public final class HubContent {
    public static void register(IEventBus bus) {
        com.example.ae2lightoptimizer.hub.light.HubLightHistory.register(bus);
        NeoForge.EVENT_BUS.addListener(HubStructures::serverTick);
        NeoForge.EVENT_BUS.addListener(HubStructures::chunkUnloading);
        NeoForge.EVENT_BUS.addListener(HubStructures::onBreak);
        NeoForge.EVENT_BUS.addListener(HubStructures::onPlace);
        NeoForge.EVENT_BUS.addListener(HubStructures::levelUnloading);
        com.example.ae2lightoptimizer.hub.ui.HubUi.register(bus);
        com.example.ae2lightoptimizer.hub.cpu.HubCpu.register();
        com.example.ae2lightoptimizer.hub.crafting.HubCrafting.register();
        com.example.ae2lightoptimizer.hub.addon.HubAddons.register();
        com.example.ae2lightoptimizer.hub.addon.HubDataEnergistics.register();
        com.example.ae2lightoptimizer.hub.addon.HubQuantum.register();
        com.example.ae2lightoptimizer.hub.addon.gravity.HubGravityStructures.register();
        com.example.ae2lightoptimizer.hub.addon.tianshu.HubTianshu.register();
        com.example.ae2lightoptimizer.hub.addon.matrix.HubMatterMatrix.register();
        com.example.ae2lightoptimizer.hub.addon.eco.HubNeoEcoMultiblock.register();
        com.example.ae2lightoptimizer.hub.addon.useless.HubUselessFurnace.register();
        com.example.ae2lightoptimizer.hub.network.HubNetwork.register(bus);
        com.example.ae2lightoptimizer.hub.quantum.HubNativeQuantum.register();
        bus.addListener((net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent event) -> event.registerBlockEntity(appeng.api.AECapabilities.IN_WORLD_GRID_NODE_HOST,ModBlockEntities.INTEGRATION_HUB.get(),(host,ctx)->host));
        bus.addListener((net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent event) -> event.registerBlockEntity(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK,ModBlockEntities.INTEGRATION_HUB.get(),(host,side)->com.example.ae2lightoptimizer.hub.crafting.HubCrafting.patternPort(host,side).toItemHandler()));
        bus.addListener((FMLCommonSetupEvent e)->e.enqueueWork(()->{
            com.example.ae2lightoptimizer.hub.addon.HubOmniSequence.register();
            com.example.ae2lightoptimizer.hub.addon.virtual.HubVirtualStructures.register();
            com.example.ae2lightoptimizer.hub.addon.ae2mm.HubAe2mmStructures.register();
            var type=ModBlockEntities.INTEGRATION_HUB.get();
            for(var b:java.util.List.of(ModBlocks.HUB_FRAME,ModBlocks.HUB_GLASS,ModBlocks.HUB_PLACEHOLDER))
                b.get().setBlockEntity(HubBlockEntity.class,type,null,null);
        }));
    }
    private HubContent(){}
}
