package io.github.minecraftwithai.japi.client;

import io.github.minecraftwithai.japi.JapiMod;
import io.github.minecraftwithai.japi.client.effect.EffectFiles;
import io.github.minecraftwithai.japi.client.gui.GuiFiles;
import io.github.minecraftwithai.japi.client.gui.PowerBar;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = JapiMod.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
final class ClientSetup {
    private ClientSetup() {
    }

    @SubscribeEvent
    static void onKeys(RegisterKeyMappingsEvent event) {
        PowerKeys.all().forEach(event::register);
    }

    @SubscribeEvent
    static void onOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "power_bar", PowerBar::render);
    }

    @SubscribeEvent
    static void onReload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(new GuiFiles());
        event.registerReloadListener(new EffectFiles());
    }
}
