package io.github.minecraftwithai.japi.api;

import io.github.minecraftwithai.japi.JapiConfig;
import io.github.minecraftwithai.japi.data.DefinitionLoader;
import io.github.minecraftwithai.japi.progress.PlayerData;
import io.github.minecraftwithai.japi.progress.Side;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** Whether a player is fighting: from the first hit given or taken until some seconds after the last one. */
public final class Combat {
    private Combat() {
    }

    public static boolean isFighting(Player player) {
        return Side.read(player, (data, definitions) -> data.timers().fighting()).orElse(false);
    }

    /** Starts the fight or makes it last. jAPI does it on each hit; a mod may do it for other reasons. */
    public static void fight(ServerPlayer player) {
        PlayerData data = PlayerData.require(player);
        int seconds = data.progress().activePaths(DefinitionLoader.current()).stream()
                .flatMapToInt(path -> path.combatSeconds().stream()).max().orElseGet(JapiConfig::combatSeconds);
        data.timers().fight(seconds * 20);
    }
}
