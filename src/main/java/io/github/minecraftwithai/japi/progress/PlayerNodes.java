package io.github.minecraftwithai.japi.progress;

import io.github.minecraftwithai.japi.api.MasteryView;
import io.github.minecraftwithai.japi.api.NodeResult;
import io.github.minecraftwithai.japi.api.NodeView;
import io.github.minecraftwithai.japi.data.Definitions;
import io.github.minecraftwithai.japi.data.NodeDefinition;
import io.github.minecraftwithai.japi.data.NodeDefinition.Discovery;
import io.github.minecraftwithai.japi.data.PathDefinition;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.ToIntFunction;
import java.util.stream.Stream;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;

/**
 * What a player discovered, learned and prepared. The catalyst is of who calls; the other rules are here.
 *
 * <p>A node that no data file has stays saved and holds no points.
 */
public final class PlayerNodes {
    /** The highest first: what goes when the points no longer fit. */
    private static final Comparator<NodeDefinition> HIGHEST = Comparator.comparingInt(NodeDefinition::level)
            .thenComparingInt(NodeDefinition::points).thenComparing(NodeDefinition::id).reversed();

    private final PlayerProgress progress;
    private final Set<ResourceLocation> discovered = new TreeSet<>();
    /** Whether each one is weak. */
    private final Map<ResourceLocation, Boolean> learned = new TreeMap<>();
    private final Set<ResourceLocation> prepared = new TreeSet<>();
    private final Map<ResourceLocation, Collected> collected = new TreeMap<>();
    private boolean changed;

    private record Collected(long day, int count) {
    }

    PlayerNodes(PlayerProgress progress) {
        this.progress = progress;
    }

    // Reading

    public boolean isLearned(ResourceLocation node) {
        return learned.containsKey(node);
    }

    public boolean isWeak(ResourceLocation node) {
        return learned.getOrDefault(node, false);
    }

    public boolean isPrepared(ResourceLocation node) {
        return prepared.contains(node);
    }

    /** Who learned it knows what it is. */
    public boolean isDiscovered(NodeDefinition node) {
        return node.discovery() == Discovery.NONE || discovered.contains(node.id()) || isLearned(node.id());
    }

    private int level(Definitions definitions, NodeDefinition node) {
        return progress.mastery(definitions, node.mastery()).map(MasteryView::activeLevel).orElse(0);
    }

    public boolean works(Definitions definitions, NodeDefinition node) {
        return isPrepared(node.id()) && isLearned(node.id()) && level(definitions, node) >= node.level()
                && node.upgrades().map(base -> works(definitions, definitions.node(base).orElseThrow())).orElse(true);
    }

    public NodeView view(Definitions definitions, NodeDefinition node) {
        ResourceLocation id = node.id();
        boolean known = isDiscovered(node);
        NodeView.State state;
        if (!known && node.discovery() == Discovery.SECRET) {
            state = NodeView.State.HIDDEN;
        } else if (!known || level(definitions, node) < node.level()) {
            state = NodeView.State.SEALED;
        } else if (isPrepared(id)) {
            state = NodeView.State.PREPARED;
        } else if (isLearned(id)) {
            state = NodeView.State.LEARNED;
        } else {
            state = learned.keySet().containsAll(node.before()) ? NodeView.State.OPEN : NodeView.State.SEALED;
        }
        return new NodeView(id, state, known, isLearned(id), isWeak(id), isPrepared(id), works(definitions, node));
    }

    /** The points the active level gives in a mastery. */
    public int points(Definitions definitions, ResourceLocation mastery) {
        return progress.mastery(definitions, mastery)
                .map(view -> view.activeLevel() * definitions.mastery(mastery).orElseThrow().points()).orElse(0);
    }

    public int usedPoints(Definitions definitions, ResourceLocation mastery) {
        return prepared(definitions).filter(node -> node.mastery().equals(mastery)).mapToInt(NodeDefinition::points).sum();
    }

    public int usedSlots(Definitions definitions, PathDefinition path) {
        return prepared(definitions).filter(node -> path.masteries().contains(node.mastery())).mapToInt(NodeDefinition::slots).sum();
    }

    private Stream<NodeDefinition> prepared(Definitions definitions) {
        return prepared.stream().flatMap(id -> definitions.node(id).stream());
    }

    // Changing

    /** @return false if it was already discovered, or needs no discovery */
    public boolean discover(NodeDefinition node) {
        if (isDiscovered(node)) {
            return false;
        }
        changed = true;
        return discovered.add(node.id());
    }

    /** Everything but the catalyst. One that is weak may be learned again, to be whole. */
    public NodeResult canLearn(Definitions definitions, NodeDefinition node) {
        if (!isAwake(definitions, node)) {
            return NodeResult.NOT_IN_PATH;
        }
        if (isLearned(node.id())) {
            return isWeak(node.id()) ? NodeResult.DONE : NodeResult.ALREADY;
        }
        if (!isDiscovered(node)) {
            return NodeResult.NOT_DISCOVERED;
        }
        if (level(definitions, node) < node.level()) {
            return NodeResult.LOW_LEVEL;
        }
        return learned.keySet().containsAll(node.before()) ? NodeResult.DONE : NodeResult.MISSING_NODE;
    }

    /** With no question asked. */
    public void learn(ResourceLocation node, boolean weak) {
        learned.put(node, weak);
        changed = true;
    }

    public NodeResult prepare(Definitions definitions, NodeDefinition node) {
        PathDefinition path = definitions.pathOf(node.mastery()).orElseThrow();
        if (!isAwake(definitions, node)) {
            return NodeResult.NOT_IN_PATH;
        }
        if (!isLearned(node.id())) {
            return NodeResult.NOT_LEARNED;
        }
        if (isPrepared(node.id())) {
            return NodeResult.ALREADY;
        }
        if (level(definitions, node) < node.level()) {
            return NodeResult.LOW_LEVEL;
        }
        if (node.upgrades().filter(base -> !isPrepared(base)).isPresent()) {
            return NodeResult.BASE_NOT_PREPARED;
        }
        if (usedPoints(definitions, node.mastery()) + node.points() > points(definitions, node.mastery())) {
            return NodeResult.NO_POINTS;
        }
        if (node.slots() > 0 && path.slots().isPresent()
                && usedSlots(definitions, path) + node.slots() > path.slots().getAsInt()) {
            return NodeResult.NO_SLOT;
        }
        prepared.add(node.id());
        changed = true;
        return NodeResult.DONE;
    }

    /** What the player may still collect today. */
    public int collectsLeft(PathDefinition path, long day) {
        if (path.collects().isEmpty()) {
            return Integer.MAX_VALUE;
        }
        Collected today = collected.get(path.id());
        return Math.max(0, path.collects().getAsInt() - (today != null && today.day() == day ? today.count() : 0));
    }

    public NodeResult canCollect(Definitions definitions, NodeDefinition node, long day) {
        if (!isAwake(definitions, node)) {
            return NodeResult.NOT_IN_PATH;
        }
        if (!isPrepared(node.id())) {
            return NodeResult.NOT_PREPARED;
        }
        return collectsLeft(definitions.pathOf(node.mastery()).orElseThrow(), day) > 0 ? NodeResult.DONE : NodeResult.DAY_LIMIT;
    }

    /**
     * Gives the points back. The upgrades of the node go with it, and count as the same time.
     *
     * @return everything that was collected; ask {@link #canCollect} first
     */
    public List<ResourceLocation> collect(Definitions definitions, NodeDefinition node, long day) {
        ResourceLocation path = definitions.pathOf(node.mastery()).orElseThrow().id();
        Collected today = collected.get(path);
        collected.put(path, new Collected(day, today != null && today.day() == day ? today.count() + 1 : 1));
        return remove(definitions, node);
    }

    private List<ResourceLocation> remove(Definitions definitions, NodeDefinition node) {
        List<ResourceLocation> removed = new ArrayList<>(prepared(definitions)
                .filter(other -> other.upgrades().filter(node.id()::equals).isPresent()).map(NodeDefinition::id).toList());
        removed.add(node.id());
        removed.forEach(prepared::remove);
        changed = true;
        return removed;
    }

    /** Forgets it: not learned, not prepared, not discovered. */
    public List<ResourceLocation> forget(Definitions definitions, NodeDefinition node) {
        List<ResourceLocation> removed = isPrepared(node.id()) ? remove(definitions, node) : List.of();
        changed |= learned.remove(node.id()) != null | discovered.remove(node.id());
        return removed;
    }

    /**
     * Collects the highest nodes until the points and the bar fit: a level or a file went down. A path that sleeps is
     * left alone, since nothing of it works and all of it comes back.
     *
     * @return what was collected
     */
    public List<ResourceLocation> fit(Definitions definitions) {
        List<ResourceLocation> removed = new ArrayList<>();
        for (PathDefinition path : progress.activePaths(definitions)) {
            for (ResourceLocation mastery : path.masteries()) {
                while (usedPoints(definitions, mastery) > points(definitions, mastery)) {
                    removed.addAll(removeHighest(definitions, node -> node.mastery().equals(mastery) ? node.points() : 0));
                }
            }
            while (path.slots().isPresent() && usedSlots(definitions, path) > path.slots().getAsInt()) {
                removed.addAll(removeHighest(definitions, node -> path.masteries().contains(node.mastery()) ? node.slots() : 0));
            }
        }
        return removed;
    }

    private List<ResourceLocation> removeHighest(Definitions definitions, ToIntFunction<NodeDefinition> weight) {
        return remove(definitions, prepared(definitions).filter(node -> weight.applyAsInt(node) > 0).min(HIGHEST).orElseThrow());
    }

    private boolean isAwake(Definitions definitions, NodeDefinition node) {
        return progress.isIn(definitions, definitions.pathOf(node.mastery()).orElseThrow().id());
    }

    // Saving and sending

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
        tag.put("discovered", list(discovered));
        tag.put("learned", list(learned.keySet()));
        tag.put("weak", list(learned.keySet().stream().filter(this::isWeak).toList()));
        tag.put("prepared", list(prepared));
        CompoundTag days = new CompoundTag();
        collected.forEach((path, times) -> {
            CompoundTag one = new CompoundTag();
            one.putLong("day", times.day());
            one.putInt("count", times.count());
            days.put(path.toString(), one);
        });
        tag.put("collected", days);
        return tag;
    }

    void load(CompoundTag tag) {
        discovered.clear();
        discovered.addAll(ids(tag, "discovered"));
        List<ResourceLocation> weak = ids(tag, "weak");
        learned.clear();
        ids(tag, "learned").forEach(node -> learned.put(node, weak.contains(node)));
        prepared.clear();
        prepared.addAll(ids(tag, "prepared"));
        collected.clear();
        Tags.each(tag.getCompound("collected"), (path, one) ->
                collected.put(path, new Collected(one.getLong("day"), one.getInt("count"))));
        changed = true;
    }

    private static ListTag list(Iterable<ResourceLocation> ids) {
        ListTag list = new ListTag();
        ids.forEach(id -> list.add(StringTag.valueOf(id.toString())));
        return list;
    }

    private static List<ResourceLocation> ids(CompoundTag tag, String name) {
        return tag.getList(name, Tag.TAG_STRING).stream().map(id -> ResourceLocation.tryParse(id.getAsString()))
                .filter(Objects::nonNull).toList();
    }
}
