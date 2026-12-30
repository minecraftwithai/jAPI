package io.github.minecraftwithai.japi.data;

/**
 * The same source, repeated, is worth less.
 *
 * @param drop    how much each use takes from the next one: 0.2 is 20%
 * @param minimum the least a use is worth: 0.1 is 10%
 * @param recover ticks to go from the minimum back to the full value
 */
public record RepeatRule(double drop, double minimum, int recover) {
    public static final RepeatRule NONE = new RepeatRule(0, 1, 1);

    static RepeatRule read(Fields fields) throws DataException {
        RepeatRule rule = new RepeatRule(fields.number("drop", 0, 1), fields.number("minimum", 0, 0, 1),
                fields.integer("recover", 1200, 1, Integer.MAX_VALUE));
        fields.end();
        return rule;
    }

    /** The tiredness left after some ticks. Tiredness is what a use loses: 0 is worth all, 0.3 is worth 70%. */
    public double rest(double tiredness, long ticks) {
        // A clock that went back (a restored world) must not tire anyone.
        double rested = Math.max(0, ticks) * (1 - minimum) / recover;
        return Math.max(0, Math.min(tiredness, 1 - minimum) - rested);
    }

    public double tire(double tiredness) {
        return Math.min(1 - minimum, tiredness + drop);
    }
}
