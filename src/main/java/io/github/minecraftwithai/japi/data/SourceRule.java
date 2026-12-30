package io.github.minecraftwithai.japi.data;

/**
 * Something that gives experience: casting, brewing, forging.
 *
 * @param amount the experience of one use, when the mod does not say another
 * @param perDay the most it gives in one Minecraft day
 * @param repeat how it tires
 */
public record SourceRule(double amount, double perDay, RepeatRule repeat) {
    static SourceRule read(Fields fields, RepeatRule fallback) throws DataException {
        SourceRule rule = new SourceRule(fields.number("amount", 0, 0, LevelCurve.MAX_COST),
                fields.number("per_day", Double.POSITIVE_INFINITY, 0, LevelCurve.MAX_COST),
                fields.has("repeat") ? RepeatRule.read(fields.object("repeat")) : fallback);
        fields.end();
        return rule;
    }
}
