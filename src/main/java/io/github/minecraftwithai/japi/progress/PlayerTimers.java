package io.github.minecraftwithai.japi.progress;

import java.util.Map;
import java.util.TreeMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

/**
 * What runs out by itself: cooldowns and the fight. Time only passes while the player is in the game, so leaving and
 * coming back does not end a cooldown.
 */
public final class PlayerTimers {
    private final Map<ResourceLocation, Cooldown> cooldowns = new TreeMap<>();
    private int combat;
    private boolean changed;

    /** In ticks. */
    public record Cooldown(int left, int total) {
    }

    /** One tick, on both sides: the client counts by itself between messages. */
    public void tick() {
        if (combat > 0 && --combat == 0) {
            changed = true;
        }
        if (!cooldowns.isEmpty()) {
            cooldowns.replaceAll((id, cooldown) -> new Cooldown(cooldown.left() - 1, cooldown.total()));
            cooldowns.values().removeIf(cooldown -> cooldown.left() <= 0);
        }
    }

    /** Never shortens one that is running. */
    public void start(ResourceLocation id, int ticks) {
        if (ticks > left(id)) {
            cooldowns.put(id, new Cooldown(ticks, ticks));
            changed = true;
        }
    }

    public boolean clear(ResourceLocation id) {
        boolean had = cooldowns.remove(id) != null;
        changed |= had;
        return had;
    }

    public int clearAll() {
        int had = cooldowns.size();
        cooldowns.clear();
        changed |= had > 0;
        return had;
    }

    public int left(ResourceLocation id) {
        Cooldown cooldown = cooldowns.get(id);
        return cooldown == null ? 0 : cooldown.left();
    }

    /** What is left, from 1 to 0, for a bar. */
    public float part(ResourceLocation id) {
        Cooldown cooldown = cooldowns.get(id);
        return cooldown == null ? 0 : (float) cooldown.left() / cooldown.total();
    }

    public boolean fighting() {
        return combat > 0;
    }

    public void fight(int ticks) {
        changed |= combat <= 0;
        combat = Math.max(combat, ticks);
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
        return write(combat);
    }

    /** The client hears when a fight begins and when it ends, not each hit: until then it does not count it. */
    CompoundTag saveForClient() {
        return write(combat > 0 ? Integer.MAX_VALUE : 0);
    }

    private CompoundTag write(int combat) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("combat", combat);
        CompoundTag inside = new CompoundTag();
        cooldowns.forEach((id, cooldown) -> {
            CompoundTag one = new CompoundTag();
            one.putInt("left", cooldown.left());
            one.putInt("total", cooldown.total());
            inside.put(id.toString(), one);
        });
        tag.put("cooldowns", inside);
        return tag;
    }

    void load(CompoundTag tag) {
        combat = tag.getInt("combat");
        cooldowns.clear();
        Tags.each(tag.getCompound("cooldowns"), (id, one) -> {
            if (one.getInt("left") > 0) {
                cooldowns.put(id, new Cooldown(one.getInt("left"), Math.max(one.getInt("left"), one.getInt("total"))));
            }
        });
        changed = true;
    }
}
