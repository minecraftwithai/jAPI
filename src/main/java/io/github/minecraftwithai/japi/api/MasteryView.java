package io.github.minecraftwithai.japi.api;

import net.minecraft.resources.ResourceLocation;

/**
 * A mastery of a player at one moment.
 *
 * @param position    0 is the first position
 * @param storedLevel what the player earned; it is never lost
 * @param activeLevel what counts for every rule: the stored level, up to the cap; 0 while the path sleeps
 * @param cap         the highest active level in this position
 * @param experience  what the player has towards the next level
 * @param needed      what the next level asks for; 0 when the mastery cannot grow in this position
 */
public record MasteryView(ResourceLocation id, int position, int storedLevel, int activeLevel, int cap,
                          double experience, double needed) {
}
