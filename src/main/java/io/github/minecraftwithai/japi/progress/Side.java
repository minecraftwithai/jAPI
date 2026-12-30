package io.github.minecraftwithai.japi.progress;

import io.github.minecraftwithai.japi.client.ClientData;
import io.github.minecraftwithai.japi.data.DefinitionLoader;
import io.github.minecraftwithai.japi.data.Definitions;
import java.util.Optional;
import java.util.function.BiFunction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** Reads the data of a player on the side the player is in. */
public final class Side {
    private Side() {
    }

    /** Empty for the other players in a client, and for one that was removed. */
    public static <T> Optional<T> read(Player player, BiFunction<PlayerData, Definitions, T> question) {
        if (player instanceof ServerPlayer server) {
            return PlayerData.of(server).map(data -> question.apply(data, DefinitionLoader.current()));
        }
        return player.isLocalPlayer()
                ? Optional.of(question.apply(ClientData.player(), ClientData.definitions()))
                : Optional.empty();
    }
}
