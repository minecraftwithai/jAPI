package io.github.minecraftwithai.japi.api;

/** What a {@link Modifier} changes. */
public enum Stat {
    /** What a power takes from a reserve. Items, health and food in a cost do not change. */
    COST,
    STRENGTH,
    RANGE,
    DURATION,
    COOLDOWN,
    /** The maximum of a reserve. The target is the reserve. */
    RESERVE_MAX,
    /** How fast a reserve comes back. The target is the reserve. */
    RESERVE_RECOVERY
}
