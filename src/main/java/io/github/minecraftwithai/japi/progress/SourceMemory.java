package io.github.minecraftwithai.japi.progress;

import io.github.minecraftwithai.japi.data.SourceRule;
import net.minecraft.nbt.CompoundTag;

/** What a mastery remembers of one source of experience. */
final class SourceMemory {
    private double tiredness;
    private long lastUse;
    private long day = Long.MIN_VALUE;
    private double givenToday;

    /** The part of the amount that counts now. It changes nothing. */
    double worth(SourceRule rule, double amount, Clock clock) {
        double left = rule.perDay() - (clock.day() == day ? givenToday : 0);
        return Math.max(0, Math.min(left, amount * (1 - rule.repeat().rest(tiredness, clock.ticks() - lastUse))));
    }

    boolean dayIsOver(SourceRule rule, Clock clock) {
        return clock.day() == day && givenToday >= rule.perDay();
    }

    void use(SourceRule rule, double given, Clock clock) {
        tiredness = rule.repeat().tire(rule.repeat().rest(tiredness, clock.ticks() - lastUse));
        lastUse = clock.ticks();
        givenToday = clock.day() == day ? givenToday + given : given;
        day = clock.day();
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putDouble("tiredness", tiredness);
        tag.putLong("last_use", lastUse);
        tag.putLong("day", day);
        tag.putDouble("given_today", givenToday);
        return tag;
    }

    static SourceMemory load(CompoundTag tag) {
        SourceMemory memory = new SourceMemory();
        memory.tiredness = tag.getDouble("tiredness");
        memory.lastUse = tag.getLong("last_use");
        memory.day = tag.getLong("day");
        memory.givenToday = tag.getDouble("given_today");
        return memory;
    }
}
