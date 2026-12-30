package io.github.minecraftwithai.japi.progress;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/**
 * The time the rules use, the same in every dimension.
 *
 * @param ticks how long the world has been running; it does not jump when players sleep
 * @param day   the day of the sun; sleeping starts another one
 */
public record Clock(long ticks, long day) {
    public static Clock of(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        return new Clock(overworld.getGameTime(), Math.floorDiv(overworld.getDayTime(), 24000L));
    }
}
