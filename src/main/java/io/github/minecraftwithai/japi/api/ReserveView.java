package io.github.minecraftwithai.japi.api;

import net.minecraft.resources.ResourceLocation;

/**
 * A reserve of a player at one moment.
 *
 * @param key   the thing it is for, in a keyed reserve; in the others, the reserve itself
 * @param value from 0 to {@code max}
 * @param fills whether using it adds to the value (heat) instead of taking from it (mana)
 */
public record ReserveView(ResourceLocation id, ResourceLocation key, double value, double max, boolean fills) {
    /** What can still be used. */
    public double left() {
        return fills ? max - value : value;
    }

    /** How full a bar of it is, from 0 to 1. */
    public float part() {
        return max <= 0 ? 0 : (float) (value / max);
    }
}
