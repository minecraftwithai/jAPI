package io.github.minecraftwithai.japi.api;

/**
 * What came out of giving experience.
 *
 * @param given    the experience that counted, after the rules of the source
 * @param oldLevel the stored level before
 * @param newLevel the stored level after
 */
public record ExperienceResult(Reason reason, double given, int oldLevel, int newLevel) {
    public enum Reason {
        GIVEN,
        /** The player is not in the path of this mastery, or no data file has it. */
        NOT_IN_PATH,
        /** The level is at the cap of the position. */
        AT_CAP,
        /** The source gave all it can today. */
        DAY_LIMIT,
        /** The source is worth nothing: no amount was given, or it was repeated down to zero. */
        WORTH_NOTHING
    }

    public boolean leveledUp() {
        return newLevel > oldLevel;
    }
}
