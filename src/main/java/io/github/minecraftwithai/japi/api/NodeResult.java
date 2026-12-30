package io.github.minecraftwithai.japi.api;

import java.util.Locale;
import net.minecraft.network.chat.Component;

/** What came out of learning, preparing or collecting a node. */
public enum NodeResult {
    DONE,
    /** No data file has it. */
    UNKNOWN_NODE,
    NOT_IN_PATH,
    NOT_DISCOVERED,
    /** The active level is too low. */
    LOW_LEVEL,
    /** A node that comes before was not learned. */
    MISSING_NODE,
    MISSING_CATALYST,
    ALREADY,
    NOT_LEARNED,
    /** The points of the level are in other nodes. */
    NO_POINTS,
    /** The bar is full. */
    NO_SLOT,
    /** An upgrade needs its power prepared. */
    BASE_NOT_PREPARED,
    NOT_PREPARED,
    /** The player collected all that a day allows. */
    DAY_LIMIT,
    /** A mod canceled the event. */
    CANCELED;

    public boolean done() {
        return this == DONE;
    }

    /** To show to the player. */
    public Component message() {
        return Component.translatable("japi.node." + name().toLowerCase(Locale.ROOT));
    }
}
