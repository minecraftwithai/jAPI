package io.github.minecraftwithai.japi.client;

import io.github.minecraftwithai.japi.JapiMod;
import io.github.minecraftwithai.japi.client.effect.EffectPlayer;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = JapiMod.ID, value = Dist.CLIENT)
final class ClientEvents {
    private ClientEvents() {
    }

    @SubscribeEvent
    static void onLeave(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientData.clear();
        PowerKeys.forget();
        EffectPlayer.clear();
    }

    /** The server does not send each tick of a cooldown. */
    @SubscribeEvent
    static void onTick(TickEvent.ClientTickEvent event) {
        Minecraft game = Minecraft.getInstance();
        if (event.phase == TickEvent.Phase.END && game.level != null && !game.isPaused()) {
            ClientData.player().timers().tick();
            EffectPlayer.tick();
            if (game.player != null) {
                PowerKeys.tick(game.player);
            }
        }
    }
}
