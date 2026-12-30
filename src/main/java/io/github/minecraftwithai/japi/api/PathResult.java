package io.github.minecraftwithai.japi.api;

/** What came out of entering a path, leaving it or changing its order. */
public enum PathResult {
    DONE,
    UNKNOWN_PATH,
    ALREADY_IN,
    NOT_IN,
    /** The path, or one the player is already in, is exclusive. */
    CONFLICT,
    /** The order must have each mastery of the path once. */
    WRONG_ORDER,
    /** A mod canceled the event. */
    CANCELED;

    public boolean done() {
        return this == DONE;
    }
}
