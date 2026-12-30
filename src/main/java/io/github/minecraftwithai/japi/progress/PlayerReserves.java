package io.github.minecraftwithai.japi.progress;

import io.github.minecraftwithai.japi.data.ReserveDefinition;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Predicate;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

/**
 * How much a player has in each reserve. The maximum depends on levels and equipment, so who calls says it.
 *
 * <p>A reserve that is not keyed keeps its number under its own id. One at its start is not kept at all: a full mana
 * stays full when the maximum grows.
 */
public final class PlayerReserves {
    /** So that three uses of a third fit in one. */
    private static final double EPSILON = 1e-6;

    private final Map<ResourceLocation, Map<ResourceLocation, Double>> values = new TreeMap<>();
    private final Map<ResourceLocation, Map<ResourceLocation, Double>> bonuses = new TreeMap<>();
    private boolean changed;

    /** What a change did to the reserve. */
    public enum Change {
        NONE,
        CHANGED,
        /** It reached the limit: empty for mana, full for heat. */
        EXHAUSTED,
        /** It came back to rest: full for mana, empty for heat. */
        RESTED
    }

    public double value(ReserveDefinition reserve, ResourceLocation key, double max) {
        Double value = values.getOrDefault(reserve.id(), Map.of()).get(key);
        return value == null ? reserve.start() * max : Math.min(value, max);
    }

    /** What can still be used. */
    public double left(ReserveDefinition reserve, ResourceLocation key, double max) {
        double value = value(reserve, key, max);
        return reserve.fills() ? max - value : value;
    }

    public boolean canUse(ReserveDefinition reserve, ResourceLocation key, double max, double amount) {
        double left = left(reserve, key, max);
        return amount <= left + EPSILON || !reserve.blocks() && left > EPSILON;
    }

    /** Uses up to what is left. Ask {@link #canUse} first. */
    public Change use(ReserveDefinition reserve, ResourceLocation key, double max, double amount) {
        return set(reserve, key, max, value(reserve, key, max) + (reserve.fills() ? amount : -amount));
    }

    /** The opposite of using: gives mana, takes heat. */
    public Change restore(ReserveDefinition reserve, ResourceLocation key, double max, double amount) {
        return use(reserve, key, max, -amount);
    }

    public Change set(ReserveDefinition reserve, ResourceLocation key, double max, double wanted) {
        double before = value(reserve, key, max);
        double after = Math.max(0, Math.min(max, wanted));
        double rest = reserve.rest(max);
        double limit = max - rest;
        if (Math.abs(after - rest) < EPSILON) {
            after = rest;
        } else if (Math.abs(after - limit) < EPSILON) {
            after = limit;
        }
        if (after == rest && reserve.start() * max == rest && !reserve.keyed()) {
            values.remove(reserve.id());
        } else {
            values.computeIfAbsent(reserve.id(), id -> new TreeMap<>()).put(key, after);
        }
        if (after == before) {
            return Change.NONE;
        }
        changed = true;
        return after == limit ? Change.EXHAUSTED : after == rest ? Change.RESTED : Change.CHANGED;
    }

    /** What comes back in one second. */
    public static double recovery(ReserveDefinition reserve, Predicate<ResourceLocation> conditions) {
        double sum = 0;
        double highest = 0;
        for (ReserveDefinition.Recovery recovery : reserve.recoveries()) {
            if (conditions.test(recovery.when())) {
                sum += recovery.amount();
                highest = Math.max(highest, recovery.amount());
            }
        }
        return reserve.sumRecovery() ? sum : highest;
    }

    /** The things a keyed reserve has a number for. */
    public Set<ResourceLocation> keys(ResourceLocation reserve) {
        return new TreeSet<>(values.getOrDefault(reserve, Map.of()).keySet());
    }

    public double bonus(ResourceLocation reserve) {
        return bonuses.getOrDefault(reserve, Map.of()).values().stream().mapToDouble(Double::doubleValue).sum();
    }

    /** @return false if this origin already gave its bonus: then nothing changes */
    public boolean grantBonus(ResourceLocation reserve, ResourceLocation origin, double amount) {
        if (bonuses.computeIfAbsent(reserve, id -> new TreeMap<>()).putIfAbsent(origin, amount) != null) {
            return false;
        }
        changed = true;
        return true;
    }

    void markChanged() {
        changed = true;
    }

    boolean takeChanged() {
        boolean was = changed;
        changed = false;
        return was;
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.put("values", write(values));
        tag.put("bonuses", write(bonuses));
        return tag;
    }

    void load(CompoundTag tag) {
        read(tag.getCompound("values"), values);
        read(tag.getCompound("bonuses"), bonuses);
        changed = true;
    }

    private static CompoundTag write(Map<ResourceLocation, Map<ResourceLocation, Double>> from) {
        CompoundTag tag = new CompoundTag();
        from.forEach((reserve, numbers) -> {
            CompoundTag inside = new CompoundTag();
            numbers.forEach((key, number) -> inside.putDouble(key.toString(), number));
            tag.put(reserve.toString(), inside);
        });
        return tag;
    }

    private static void read(CompoundTag tag, Map<ResourceLocation, Map<ResourceLocation, Double>> to) {
        to.clear();
        Tags.each(tag, (reserve, inside) -> {
            Map<ResourceLocation, Double> numbers = new TreeMap<>();
            for (String key : inside.getAllKeys()) {
                ResourceLocation id = ResourceLocation.tryParse(key);
                double number = inside.getDouble(key);
                if (id != null && number >= 0 && number < Double.POSITIVE_INFINITY) {
                    numbers.put(id, number);
                }
            }
            to.put(reserve, numbers);
        });
    }
}
