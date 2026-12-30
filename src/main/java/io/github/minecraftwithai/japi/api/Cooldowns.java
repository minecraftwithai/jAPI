package io.github.minecraftwithai.japi.api;

import io.github.minecraftwithai.japi.JapiConfig;
import io.github.minecraftwithai.japi.progress.PlayerData;
import io.github.minecraftwithai.japi.progress.Side;
import java.util.Collection;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * How long until something can be used again. The id is of a power, or of a group of powers that wait together. It is
 * saved with the player, and only runs while the player is in the game.
 */
public final class Cooldowns {
    private Cooldowns() {
    }

    public static boolean ready(Player player, ResourceLocation id) {
        return left(player, id) == 0;
    }

    /** In ticks. */
    public static int left(Player player, ResourceLocation id) {
        return Side.read(player, (data, definitions) -> data.timers().left(id)).orElse(0);
    }

    /** What is left, from 1 to 0, for a bar. */
    public static float part(Player player, ResourceLocation id) {
        return Side.read(player, (data, definitions) -> data.timers().part(id)).orElse(0f);
    }

    /**
     * Starts it with the modifiers of the player and the configuration of the server. One that is running and has more
     * left stays.
     *
     * @param about the power and its tags, for the modifiers
     */
    public static void start(ServerPlayer player, ResourceLocation id, int ticks, Collection<ResourceLocation> about) {
        double time = Modifiers.of(player).apply(Stat.COOLDOWN, ticks, about) * JapiConfig.cooldown();
        PlayerData.require(player).timers().start(id, (int) Math.min(Integer.MAX_VALUE, Math.round(time)));
    }

    public static boolean clear(ServerPlayer player, ResourceLocation id) {
        return PlayerData.require(player).timers().clear(id);
    }

    /** @return how many were running */
    public static int clearAll(ServerPlayer player) {
        return PlayerData.require(player).timers().clearAll();
    }
}
