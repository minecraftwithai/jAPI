package io.github.minecraftwithai.japi;

import io.github.minecraftwithai.japi.api.Nodes;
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
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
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
