package io.github.minecraftwithai.japi.data;

import java.util.List;

/** How much experience each level asks for. */
public sealed interface LevelCurve {
    double MAX_COST = 1e9;

    /** The experience that takes a player from {@code level} to the next one. Always more than 0. */
    double cost(int level);

    /** {@code [100, 150, 250]}: from level 1 to 2, from 2 to 3... The last value repeats. */
    record Listed(List<Integer> costs) implements LevelCurve {
        public Listed {
            costs = List.copyOf(costs);
        }

        @Override
        public double cost(int level) {
            return costs.get(Math.min(step(level), costs.size() - 1));
        }
    }

    /** {@code base * growth^step + add * step}, rounded; step is 0 from level 1 to 2. */
    record Formula(double base, double growth, double add) implements LevelCurve {
        @Override
        public double cost(int level) {
            int step = step(level);
            return Math.max(1, Math.rint(base * Math.pow(growth, step) + add * step));
        }
    }

    private static int step(int level) {
        return Math.max(0, level - 1);
    }

    static LevelCurve read(Fields parent, String name, int maxLevel) throws DataException {
        if (parent.has(name) && parent.get(name).isJsonArray()) {
            return new Listed(parent.integers(name, 1, (int) MAX_COST));
        }
        Fields fields = parent.object(name);
        Formula curve = new Formula(fields.number("base", 1, MAX_COST), fields.number("growth", 1, 1, 10),
                fields.number("add", 0, 0, MAX_COST));
        fields.end();
        if (curve.cost(maxLevel) > MAX_COST) {
            throw new DataException("'" + name + "' asks for more than a billion of experience at level " + maxLevel);
        }
        return curve;
    }
}
