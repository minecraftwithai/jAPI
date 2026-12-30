package io.github.minecraftwithai.japi.data;

import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;

/**
 * A number of a power, that may change with the level: {@code 4}, or {@code {"1": 4, "8": 6}} for 4 up to level 7 and
 * 6 from there on.
 *
 * @param steps the number from each level on; at least one
 */
public record LevelValue(NavigableMap<Integer, Double> steps) {
    private static final double MAX = 1e9;

    static LevelValue read(Fields parent, String name) throws DataException {
        NavigableMap<Integer, Double> steps = new TreeMap<>();
        if (!parent.get(name).isJsonObject()) {
            steps.put(1, parent.number(name, -MAX, MAX));
            return new LevelValue(steps);
        }
        for (Map.Entry<String, Double> step : parent.object(name).numbersByName(-MAX, MAX).entrySet()) {
            if (!step.getKey().matches("[1-9][0-9]{0,3}")) {
                throw new DataException("'values." + name + "' must have levels such as \"8\", not \"" + step.getKey() + "\"");
            }
            steps.put(Integer.valueOf(step.getKey()), step.getValue());
        }
        if (steps.isEmpty()) {
            throw new DataException("'values." + name + "' must have at least one level");
        }
        return new LevelValue(steps);
    }

    /** Under the first step, the first one counts. */
    public double at(int level) {
        Map.Entry<Integer, Double> step = steps.floorEntry(level);
        return (step == null ? steps.firstEntry() : step).getValue();
    }
}
