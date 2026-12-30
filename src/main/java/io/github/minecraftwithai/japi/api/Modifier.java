package io.github.minecraftwithai.japi.api;

import java.util.Objects;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/**
 * Something that changes a number of a power or of a reserve: a crystal, an armor, a passive.
 *
 * @param origin   who gives it
 * @param group    only one modifier of each group counts; different groups add up
 * @param percent  whether the amount is a part of the base number: -0.15 is 15% less
 * @param target   the power, a tag of the power, or the reserve it is for; empty is for all
 * @param priority in a group the highest priority wins, and then the one that changes more
 */
public record Modifier(ResourceLocation origin, ResourceLocation group, Stat stat, boolean percent, double amount,
                       Optional<ResourceLocation> target, int priority) {
    public Modifier {
        Objects.requireNonNull(origin);
        Objects.requireNonNull(group);
        Objects.requireNonNull(stat);
        if (!Double.isFinite(amount)) {
            throw new IllegalArgumentException("the modifier of " + origin + " is not a number: " + amount);
        }
    }

    /** {@code percent(id, Stat.COST, -0.15)} takes 15% of the cost. Its group is its origin. */
    public static Modifier percent(ResourceLocation origin, Stat stat, double part) {
        return new Modifier(origin, origin, stat, true, part, Optional.empty(), 0);
    }

    /** {@code flat(id, Stat.RANGE, 4)} adds 4 to the range. Its group is its origin. */
    public static Modifier flat(ResourceLocation origin, Stat stat, double amount) {
        return new Modifier(origin, origin, stat, false, amount, Optional.empty(), 0);
    }

    public Modifier inGroup(ResourceLocation group) {
        return new Modifier(origin, group, stat, percent, amount, target, priority);
    }

    public Modifier onlyFor(ResourceLocation target) {
        return new Modifier(origin, group, stat, percent, amount, Optional.of(target), priority);
    }

    public Modifier withPriority(int priority) {
        return new Modifier(origin, group, stat, percent, amount, target, priority);
    }

    /** What it adds to a base number. */
    double effectOn(double base) {
        return percent ? base * amount : amount;
    }
}
