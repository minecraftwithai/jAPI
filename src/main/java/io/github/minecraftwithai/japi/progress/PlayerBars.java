package io.github.minecraftwithai.japi.progress;

import io.github.minecraftwithai.japi.data.Definitions;
import io.github.minecraftwithai.japi.data.NodeDefinition;
import io.github.minecraftwithai.japi.data.PathDefinition;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;

/**
 * The bar of each path: in which place each prepared power is, which one is selected, and which path is shown.
 *
 * <p>Only the places are kept. What is in the bar comes from the prepared nodes, so the two never disagree.
 */
public final class PlayerBars {
    private final PlayerProgress progress;
    private final PlayerNodes nodes;
    /** The node in each place, or null. One that is no longer prepared keeps its place until another takes it. */
    private final Map<ResourceLocation, List<ResourceLocation>> places = new TreeMap<>();
    private final Map<ResourceLocation, Integer> selected = new TreeMap<>();
    private ResourceLocation shown;
    private boolean changed;

    PlayerBars(PlayerProgress progress, PlayerNodes nodes) {
        this.progress = progress;
        this.nodes = nodes;
    }

    // Reading

    /** Every place, from the first. Without a limit of slots, as many as there are powers. */
    public List<Optional<ResourceLocation>> bar(Definitions definitions, PathDefinition path) {
        return places(definitions, path).stream().map(Optional::ofNullable).toList();
    }

    private List<ResourceLocation> places(Definitions definitions, PathDefinition path) {
        Set<ResourceLocation> powers = new LinkedHashSet<>();
        nodes.prepared(definitions).filter(node -> node.kind() == NodeDefinition.Kind.POWER && node.slots() > 0
                && path.masteries().contains(node.mastery())).forEach(node -> powers.add(node.id()));
        int size = path.slots().orElse(powers.size());
        List<ResourceLocation> bar = new ArrayList<>(Collections.nCopies(size, null));
        List<ResourceLocation> kept = places.getOrDefault(path.id(), List.of());
        for (int slot = 0; slot < Math.min(size, kept.size()); slot++) {
            if (powers.remove(kept.get(slot))) {
                bar.set(slot, kept.get(slot));
            }
        }
        for (ResourceLocation power : powers) {
            int free = bar.indexOf(null);
            if (free >= 0) {
                bar.set(free, power);
            }
        }
        return bar;
    }

    /** The selected place, or the first one with a power if that one is empty; -1 for an empty bar. */
    public int selected(Definitions definitions, PathDefinition path) {
        List<ResourceLocation> bar = places(definitions, path);
        int slot = selected.getOrDefault(path.id(), 0);
        if (slot < bar.size() && bar.get(slot) != null) {
            return slot;
        }
        for (int other = 0; other < bar.size(); other++) {
            if (bar.get(other) != null) {
                return other;
            }
        }
        return -1;
    }

    /**
     * The path the screen shows: the one the player chose, or the first of the others that can be used now.
     *
     * @param usable whether the item of the path is in the hand
     */
    public Optional<PathDefinition> shown(Definitions definitions, Predicate<PathDefinition> usable) {
        List<PathDefinition> paths = progress.activePaths(definitions).stream().filter(usable).toList();
        return paths.stream().filter(path -> path.id().equals(shown)).findFirst().or(() -> paths.stream().findFirst());
    }

    // Changing

    /** Keeps the places as they are now: call it when a power comes in, so that the next one goes after it. */
    public void settle(Definitions definitions, PathDefinition path) {
        places.put(path.id(), places(definitions, path));
        changed = true;
    }

    /** Puts a power in a place; the one that was there goes to its old place. @return false if either is not in the bar */
    public boolean move(Definitions definitions, PathDefinition path, ResourceLocation node, int slot) {
        List<ResourceLocation> bar = places(definitions, path);
        int from = bar.indexOf(node);
        if (from < 0 || slot < 0 || slot >= bar.size()) {
            return false;
        }
        Collections.swap(bar, from, slot);
        places.put(path.id(), bar);
        changed = true;
        return true;
    }

    /** @return false if there is no power there */
    public boolean select(Definitions definitions, PathDefinition path, int slot) {
        List<ResourceLocation> bar = places(definitions, path);
        if (slot < 0 || slot >= bar.size() || bar.get(slot) == null) {
            return false;
        }
        selected.put(path.id(), slot);
        return true;
    }

    /** @return false if the player is not in it */
    public boolean show(Definitions definitions, ResourceLocation path) {
        if (!progress.isIn(definitions, path)) {
            return false;
        }
        shown = path;
        return true;
    }

    // Saving and sending

    /** The client already knows what it chose itself, so selecting and showing do not mark it by themselves. */
    public void markChanged() {
        changed = true;
    }

    boolean takeChanged() {
        boolean was = changed;
        changed = false;
        return was;
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        CompoundTag paths = new CompoundTag();
        places.forEach((path, bar) -> {
            ListTag list = new ListTag();
            bar.forEach(node -> list.add(StringTag.valueOf(node == null ? "" : node.toString())));
            paths.put(path.toString(), list);
        });
        tag.put("places", paths);
        CompoundTag slots = new CompoundTag();
        selected.forEach((path, slot) -> slots.putInt(path.toString(), slot));
        tag.put("selected", slots);
        if (shown != null) {
            tag.putString("shown", shown.toString());
        }
        return tag;
    }

    void load(CompoundTag tag) {
        places.clear();
        CompoundTag paths = tag.getCompound("places");
        for (String key : paths.getAllKeys()) {
            ResourceLocation path = ResourceLocation.tryParse(key);
            if (path != null) {
                List<ResourceLocation> bar = new ArrayList<>();
                paths.getList(key, Tag.TAG_STRING).forEach(node -> bar.add(
                        node.getAsString().isEmpty() ? null : ResourceLocation.tryParse(node.getAsString())));
                places.put(path, bar);
            }
        }
        selected.clear();
        CompoundTag slots = tag.getCompound("selected");
        for (String key : slots.getAllKeys()) {
            ResourceLocation path = ResourceLocation.tryParse(key);
            if (path != null) {
                selected.put(path, Math.max(0, slots.getInt(key)));
            }
        }
        shown = tag.contains("shown") ? ResourceLocation.tryParse(tag.getString("shown")) : null;
        changed = true;
    }
}
