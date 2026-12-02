package com.example.ae2lightoptimizer.hub.ui;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/** Dist-isolated: the dedicated server never links Minecraft client screen classes. */
@Mod(value="ae2lpt", dist=Dist.CLIENT)
public final class HubUiClient {
    public HubUiClient(IEventBus bus) { bus.addListener(HubUiClient::screens); }
    static void screens(RegisterMenuScreensEvent event) {
        appeng.init.client.InitScreens.register(event, HubMenu.TYPE.get(), HubScreen::new, "/screens/ae2lpt_hub_members.json");
    }
}