package io.github.minecraftwithai.japi;

import io.github.minecraftwithai.japi.api.Nodes;
import io.github.minecraftwithai.japi.api.Powers;
import io.github.minecraftwithai.japi.api.StopReason;
import io.github.minecraftwithai.japi.command.JapiCommand;
import io.github.minecraftwithai.japi.data.DefinitionLoader;
import io.github.minecraftwithai.japi.network.JapiNetwork;
import io.github.minecraftwithai.japi.progress.DataCapability;
import io.github.minecraftwithai.japi.progress.PlayerData;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.EntityTravelToDimensionEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Where jAPI listens to the game, in the server. */
@Mod.EventBusSubscriber(modid = JapiMod.ID)
final class ServerEvents {
    private ServerEvents() {
    }

    @SubscribeEvent
    static void onReload(AddReloadListenerEvent event) {
        event.addListener(new DefinitionLoader());
    }

    @SubscribeEvent
    static void onCommands(RegisterCommandsEvent event) {
        JapiCommand.register(event.getDispatcher());
    }

    @SubscribeEvent
    static void onAttach(AttachCapabilitiesEvent<Entity> event) {
        if (event.getObject() instanceof ServerPlayer) {
            event.addCapability(ResourceLocation.fromNamespaceAndPath(JapiMod.ID, "progress"), new DataCapability());
        }
    }

    /** Someone came in, or the data packs were reloaded for everyone. */
    @SubscribeEvent
    static void onDataSync(OnDatapackSyncEvent event) {
        List<ServerPlayer> players = event.getPlayer() != null ? List.of(event.getPlayer()) : event.getPlayerList().getPlayers();
        for (ServerPlayer player : players) {
            JapiNetwork.sendDefinitions(player);
            PlayerData.of(player).ifPresent(data -> {
                // The files may ask for more points than before.
                Nodes.fit(player);
                data.markChanged();
            });
        }
    }

    /** Before the player is another one, so that each power undoes what it did to this one. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDeath(LivingDeathEvent event) {
        stopPowers(event.getEntity(), StopReason.DEATH);
    }

    @SubscribeEvent
    static void onLeave(PlayerEvent.PlayerLoggedOutEvent event) {
        stopPowers(event.getEntity(), StopReason.LEFT);
    }

    /** Powers go on in the other dimensions, but coming back from the End makes another player. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onTravel(EntityTravelToDimensionEvent event) {
        if (event.getEntity().level().dimension() == Level.END && event.getDimension() == Level.OVERWORLD) {
            stopPowers(event.getEntity(), StopReason.LEFT);
        }
    }

    private static void stopPowers(Entity entity, StopReason reason) {
        if (entity instanceof ServerPlayer player && PlayerData.of(player).isPresent()) {
            Powers.stopAll(player, reason);
        }
    }

    /**
     * The game makes another player after a death and on coming back from the End. It goes first, so that every mod
     * that hears the same event already finds the data there.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onClone(PlayerEvent.Clone event) {
        Player old = event.getOriginal();
        old.reviveCaps();
        old.getCapability(DataCapability.CAPABILITY).ifPresent(from ->
                event.getEntity().getCapability(DataCapability.CAPABILITY).ifPresent(to -> to.load(from.save())));
        old.invalidateCaps();
    }
}
