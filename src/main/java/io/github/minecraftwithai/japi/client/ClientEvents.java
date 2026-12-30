package io.github.minecraftwithai.japi.client;

import io.github.minecraftwithai.japi.JapiMod;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = JapiMod.ID, value = Dist.CLIENT)
final class ClientEvents {
    private ClientEvents() {
    }

    @SubscribeEvent
    static void onLeave(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientProgress.clear();
    }
}
