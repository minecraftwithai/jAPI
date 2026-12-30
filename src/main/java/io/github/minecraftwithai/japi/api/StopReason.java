package io.github.minecraftwithai.japi.api;

/** Why a power that was going on ended. */
public enum StopReason {
    /** The player let the key go, pressed it again, or a mod stopped it. */
    CHOICE,
    /** The power itself was over. */
    OVER,
    /** The next second could not be paid. */
    COST,
    /** A condition of the file is no longer true, or the item it needs left the hand. */
    CONDITION,
    /** The node no longer works: it was collected or sealed, or the player left the path. */
    NODE,
    DEATH,
    /** The player left the world. */
    LEFT
}
