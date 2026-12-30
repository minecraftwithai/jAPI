package io.github.minecraftwithai.japi.progress;

import io.github.minecraftwithai.japi.api.ExperienceResult;
import io.github.minecraftwithai.japi.api.ExperienceResult.Reason;
import io.github.minecraftwithai.japi.api.MasteryView;
import io.github.minecraftwithai.japi.api.PathResult;
import io.github.minecraftwithai.japi.data.Definitions;
import io.github.minecraftwithai.japi.data.MasteryDefinition;
import io.github.minecraftwithai.japi.data.PathDefinition;
import io.github.minecraftwithai.japi.data.SourceRule;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.BiConsumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;

/**
 * What one player became and how far they went. It only knows ids and numbers, and applies the rules of the
 * {@link Definitions} it is given; events and packets are of who calls it.
 *
 * <p>What is saved under an id stays there even when no data file has it: if the mod comes back, so does the progress.
 */
public final class PlayerProgress {
    /** Of the saved format. Add one when it changes, and convert the old one in {@link #load}. */
    private static final int VERSION = 1;
    /** Fractions of experience must not hold a level back because of how doubles add up. */
    private static final double EPSILON = 1e-6;

    private final Map<ResourceLocation, PathState> paths = new TreeMap<>();
    private final Map<ResourceLocation, MasteryState> masteries = new TreeMap<>();
    private boolean changed;

    private static final class PathState {
        private boolean active;
        private List<ResourceLocation> order = List.of();
    }

    private static final class MasteryState {
        private int level;
        private double experience;
        private final Map<ResourceLocation, SourceMemory> sources = new TreeMap<>();
    }

    // Reading

    public boolean isIn(Definitions definitions, ResourceLocation path) {
        PathState state = paths.get(path);
        return state != null && state.active && definitions.path(path).isPresent();
    }

    public List<PathDefinition> activePaths(Definitions definitions) {
        return definitions.paths().stream().filter(path -> isIn(definitions, path.id())).toList();
    }

    /** The masteries from the first position to the last. */
    public List<ResourceLocation> order(PathDefinition path) {
        PathState state = paths.get(path.id());
        if (state == null || state.order.isEmpty()) {
            return path.masteries();
        }
        // The path may have lost or gained a mastery since the player chose.
        List<ResourceLocation> order = new ArrayList<>(state.order);
        order.retainAll(path.masteries());
        path.masteries().stream().filter(mastery -> !order.contains(mastery)).forEach(order::add);
        return List.copyOf(order);
    }

    public Optional<MasteryView> mastery(Definitions definitions, ResourceLocation id) {
        MasteryDefinition mastery = definitions.mastery(id).orElse(null);
        PathDefinition path = definitions.pathOf(id).orElse(null);
        if (mastery == null || path == null) {
            return Optional.empty();
        }
        MasteryState state = masteries.get(id);
        boolean active = isIn(definitions, path.id());
        // A mastery the mod added later starts for who was already in the path.
        int level = state != null ? state.level : active ? mastery.startLevel() : 0;
        int position = order(path).indexOf(id);
        int cap = mastery.cap(position);
        return Optional.of(new MasteryView(id, position, level, active ? Math.min(level, cap) : 0, cap,
                state != null ? state.experience : 0, level < cap ? mastery.curve().cost(level) : 0));
    }

    // Changing

    /** @param order from the first position; empty keeps the last one the player had, or the one of the path */
    public PathResult canEnter(Definitions definitions, ResourceLocation id, List<ResourceLocation> order) {
        PathDefinition path = definitions.path(id).orElse(null);
        if (path == null) {
            return PathResult.UNKNOWN_PATH;
        }
        if (isIn(definitions, id)) {
            return PathResult.ALREADY_IN;
        }
        if (!order.isEmpty() && !isOrderOf(path, order)) {
            return PathResult.WRONG_ORDER;
        }
        List<PathDefinition> others = activePaths(definitions);
        if (!others.isEmpty() && (path.exclusive() || others.stream().anyMatch(PathDefinition::exclusive))) {
            return PathResult.CONFLICT;
        }
        return PathResult.DONE;
    }

    public PathResult enter(Definitions definitions, ResourceLocation id, List<ResourceLocation> order) {
        PathResult result = canEnter(definitions, id, order);
        if (result.done()) {
            PathDefinition path = definitions.path(id).orElseThrow();
            PathState state = paths.computeIfAbsent(id, key -> new PathState());
            state.active = true;
            if (!order.isEmpty()) {
                state.order = List.copyOf(order);
            }
            path.masteries().forEach(mastery -> state(definitions.mastery(mastery).orElseThrow()));
            changed = true;
        }
        return result;
    }

    /** The path sleeps: nothing is lost. */
    public PathResult leave(Definitions definitions, ResourceLocation id) {
        if (definitions.path(id).isEmpty()) {
            return PathResult.UNKNOWN_PATH;
        }
        if (!isIn(definitions, id)) {
            return PathResult.NOT_IN;
        }
        paths.get(id).active = false;
        changed = true;
        return PathResult.DONE;
    }

    public PathResult canReorder(Definitions definitions, ResourceLocation id, List<ResourceLocation> order) {
        PathDefinition path = definitions.path(id).orElse(null);
        if (path == null) {
            return PathResult.UNKNOWN_PATH;
        }
        if (!isIn(definitions, id)) {
            return PathResult.NOT_IN;
        }
        return isOrderOf(path, order) ? PathResult.DONE : PathResult.WRONG_ORDER;
    }

    public PathResult reorder(Definitions definitions, ResourceLocation id, List<ResourceLocation> order) {
        PathResult result = canReorder(definitions, id, order);
        if (result.done()) {
            paths.get(id).order = List.copyOf(order);
            changed = true;
        }
        return result;
    }

    /** Gives experience by the rules of the source: repeating it is worth less, and a day has a limit. */
    public ExperienceResult give(Definitions definitions, ResourceLocation id, ResourceLocation source, double amount,
                                 Clock clock) {
        if (!(amount >= 0) || amount > 1e12) {
            throw new IllegalArgumentException("experience must be a number from 0 up, not " + amount);
        }
        MasteryView before = mastery(definitions, id).orElse(null);
        if (before == null || !isIn(definitions, definitions.pathOf(id).orElseThrow().id())) {
            return nothing(Reason.NOT_IN_PATH, before);
        }
        if (before.storedLevel() >= before.cap()) {
            return nothing(Reason.AT_CAP, before);
        }
        MasteryDefinition mastery = definitions.mastery(id).orElseThrow();
        MasteryState state = state(mastery);
        SourceRule rule = mastery.source(source);
        SourceMemory memory = state.sources.getOrDefault(source, new SourceMemory());
        if (memory.dayIsOver(rule, clock)) {
            return nothing(Reason.DAY_LIMIT, before);
        }
        double worth = memory.worth(rule, amount, clock);
        if (worth <= 0) {
            return nothing(Reason.WORTH_NOTHING, before);
        }
        memory.use(rule, worth, clock);
        state.sources.put(source, memory);
        state.experience += worth;
        while (state.level < before.cap() && state.experience + EPSILON >= mastery.curve().cost(state.level)) {
            state.experience = Math.max(0, state.experience - mastery.curve().cost(state.level));
            state.level++;
        }
        if (state.level >= before.cap()) {
            state.experience = 0;
        }
        changed = true;
        return new ExperienceResult(Reason.GIVEN, worth, before.storedLevel(), state.level);
    }

    /**
     * Puts the stored level at a number, whatever the position is.
     *
     * @return the level before, or empty if the player is not in the path of the mastery
     */
    public Optional<Integer> setLevel(Definitions definitions, ResourceLocation id, int level) {
        MasteryView before = mastery(definitions, id).orElse(null);
        if (before == null || !isIn(definitions, definitions.pathOf(id).orElseThrow().id())) {
            return Optional.empty();
        }
        MasteryDefinition mastery = definitions.mastery(id).orElseThrow();
        int highest = mastery.caps().stream().mapToInt(Integer::intValue).max().orElseThrow();
        MasteryState state = state(mastery);
        state.level = Math.max(0, Math.min(level, highest));
        state.experience = 0;
        changed = true;
        return Optional.of(before.storedLevel());
    }

    private MasteryState state(MasteryDefinition mastery) {
        return masteries.computeIfAbsent(mastery.id(), key -> {
            MasteryState state = new MasteryState();
            state.level = mastery.startLevel();
            return state;
        });
    }

    private static boolean isOrderOf(PathDefinition path, List<ResourceLocation> order) {
        return order.size() == path.masteries().size() && new HashSet<>(order).equals(new HashSet<>(path.masteries()));
    }

    private static ExperienceResult nothing(Reason reason, MasteryView mastery) {
        int level = mastery == null ? 0 : mastery.storedLevel();
        return new ExperienceResult(reason, 0, level, level);
    }

    // Saving and sending

    /** Whether something changed since the last call: then the client must hear about it. */
    public boolean takeChanged() {
        boolean was = changed;
        changed = false;
        return was;
    }

    public void markChanged() {
        changed = true;
    }

    public CompoundTag save() {
        return write(true);
    }

    /** What the client needs to show. The memory of the sources stays in the server. */
    public CompoundTag saveForClient() {
        return write(false);
    }

    private CompoundTag write(boolean sources) {
        CompoundTag pathsTag = new CompoundTag();
        paths.forEach((id, state) -> {
            CompoundTag tag = new CompoundTag();
            tag.putBoolean("active", state.active);
            ListTag order = new ListTag();
            state.order.forEach(mastery -> order.add(StringTag.valueOf(mastery.toString())));
            tag.put("order", order);
            pathsTag.put(id.toString(), tag);
        });
        CompoundTag masteriesTag = new CompoundTag();
        masteries.forEach((id, state) -> {
            CompoundTag tag = new CompoundTag();
            tag.putInt("level", state.level);
            tag.putDouble("experience", state.experience);
            if (sources && !state.sources.isEmpty()) {
                CompoundTag sourcesTag = new CompoundTag();
                state.sources.forEach((source, memory) -> sourcesTag.put(source.toString(), memory.save()));
                tag.put("sources", sourcesTag);
            }
            masteriesTag.put(id.toString(), tag);
        });
        CompoundTag tag = new CompoundTag();
        tag.putInt("version", VERSION);
        tag.put("paths", pathsTag);
        tag.put("masteries", masteriesTag);
        return tag;
    }

    /** Replaces everything here with what was saved. */
    public void load(CompoundTag tag) {
        paths.clear();
        masteries.clear();
        each(tag.getCompound("paths"), (id, saved) -> {
            PathState state = new PathState();
            state.active = saved.getBoolean("active");
            state.order = saved.getList("order", Tag.TAG_STRING).stream()
                    .map(mastery -> ResourceLocation.tryParse(mastery.getAsString())).filter(Objects::nonNull)
                    .distinct().toList();
            paths.put(id, state);
        });
        each(tag.getCompound("masteries"), (id, saved) -> {
            MasteryState state = new MasteryState();
            state.level = saved.getInt("level");
            state.experience = saved.getDouble("experience");
            each(saved.getCompound("sources"), (source, memory) -> state.sources.put(source, SourceMemory.load(memory)));
            masteries.put(id, state);
        });
        changed = true;
    }

    private static void each(CompoundTag tag, BiConsumer<ResourceLocation, CompoundTag> action) {
        for (String key : tag.getAllKeys()) {
            ResourceLocation id = ResourceLocation.tryParse(key);
            if (id != null) {
                action.accept(id, tag.getCompound(key));
            }
        }
    }
}
