package io.github.minecraftwithai.japi.api;

import net.minecraft.resources.ResourceLocation;

/**
 * A node of a player at one moment.
 *
 * @param state      what the tree shows
 * @param discovered whether its text may be shown
 * @param learned    a node may be learned and sealed: the level went down
 * @param weak       learned with the lesser catalyst
 * @param prepared   it holds its points; it may still be sealed
 * @param works      whether it counts now: prepared, not sealed, and its power too if it is an upgrade
 */
public record NodeView(ResourceLocation id, State state, boolean discovered, boolean learned, boolean weak,
                       boolean prepared, boolean works) {
    public enum State {
        /** Not in the tree. */
        HIDDEN,
        /** The level is too low, a node before it is missing, or it was not discovered. */
        SEALED,
        /** It can be learned, by who has the catalyst. */
        OPEN,
        LEARNED,
        PREPARED
    }
}
