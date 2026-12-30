package io.github.minecraftwithai.japi.progress;

import io.github.minecraftwithai.japi.api.PowerUse;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;

/** The powers that are going on, by node. They are not saved: leaving the world ends them. */
public final class PlayerPowers {
    private final Map<ResourceLocation, PowerUse> running = new LinkedHashMap<>();
    /** What a client heard: it only knows which ones. */
    private Set<ResourceLocation> heard = Set.of();
    private boolean changed;

    public boolean isOn(ResourceLocation node) {
        return running.containsKey(node) || heard.contains(node);
    }

    public PowerUse get(ResourceLocation node) {
        return running.get(node);
    }

    /** A copy: what goes on may end while it is read. */
    public List<PowerUse> all() {
        return List.copyOf(running.values());
    }

    public void add(PowerUse use) {
        running.put(use.node(), use);
        changed = true;
    }

    /** @return false if it had already ended */
    public boolean remove(PowerUse use) {
        boolean had = running.remove(use.node(), use);
        changed |= had;
        return had;
    }

    void markChanged() {
        changed = true;
    }

    boolean takeChanged() {
        boolean was = changed;
        changed = false;
        return was;
    }

    ListTag saveForClient() {
        return Tags.list(running.keySet());
    }

    void loadForClient(List<ResourceLocation> on) {
        heard = Set.copyOf(on);
    }
}
