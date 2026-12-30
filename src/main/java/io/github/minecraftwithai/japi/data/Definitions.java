package io.github.minecraftwithai.japi.data;

import com.google.gson.JsonElement;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.resources.ResourceLocation;

/** Everything the data packs say. It never changes: a reload makes another one. */
public final class Definitions {
    /** The kinds of file, in the order they are read: each one may only point to those before it, and nodes to nodes. */
    public enum Kind {
        MASTERY, PATH, RESERVE, POWER, NODE;

        /** Under {@code data/<mod>/}. */
        public String folder() {
            return "japi/" + name().toLowerCase(Locale.ROOT);
        }
    }

    /** Hears about each file that was left out, or that is useless as it is. */
    @FunctionalInterface
    public interface Problems {
        /** @param file such as {@code magi:japi/path/wizard.json} */
        void report(String file, String problem);
    }

    @FunctionalInterface
    private interface Reader {
        void read(ResourceLocation id, JsonElement json) throws DataException;
    }

    public static final Definitions EMPTY = read(Map.of(), (file, problem) -> { });

    private final Map<ResourceLocation, PathDefinition> paths = new TreeMap<>();
    private final Map<ResourceLocation, MasteryDefinition> masteries = new TreeMap<>();
    private final Map<ResourceLocation, ReserveDefinition> reserves = new TreeMap<>();
    private final Map<ResourceLocation, PowerDefinition> powers = new TreeMap<>();
    private final Map<ResourceLocation, NodeDefinition> nodes = new TreeMap<>();
    private final Map<ResourceLocation, PathDefinition> pathOfMastery = new HashMap<>();
    private final Map<Kind, Map<ResourceLocation, JsonElement>> files = new EnumMap<>(Kind.class);

    private Definitions() {
    }

    /** Reads what it can. A wrong file is reported and left out; the others still work. */
    public static Definitions read(Map<Kind, Map<ResourceLocation, JsonElement>> files, Problems problems) {
        Definitions all = new Definitions();
        for (Kind kind : Kind.values()) {
            Reader reader = switch (kind) {
                case MASTERY -> (id, json) -> all.masteries.put(id, MasteryDefinition.read(id, json));
                case PATH -> all::readPath;
                case RESERVE -> all::readReserve;
                case POWER -> (id, json) -> all.powers.put(id, PowerDefinition.read(id, json, all));
                case NODE -> all::readNode;
            };
            Map<ResourceLocation, JsonElement> accepted = new TreeMap<>();
            new TreeMap<>(files.getOrDefault(kind, Map.of())).forEach((id, json) -> {
                try {
                    reader.read(id, json);
                    accepted.put(id, json);
                } catch (DataException e) {
                    problems.report(file(kind, id), e.getMessage());
                }
            });
            if (kind == Kind.NODE) {
                all.dropLostNodes(problems);
                accepted.keySet().retainAll(all.nodes.keySet());
            }
            all.files.put(kind, Collections.unmodifiableMap(accepted));
        }
        for (ResourceLocation mastery : all.masteries.keySet()) {
            if (!all.pathOfMastery.containsKey(mastery)) {
                problems.report(file(Kind.MASTERY, mastery), "no path uses this mastery, so nobody can have it");
            }
        }
        return all;
    }

    private void readPath(ResourceLocation id, JsonElement json) throws DataException {
        PathDefinition path = PathDefinition.read(id, json);
        for (ResourceLocation mastery : path.masteries()) {
            if (!masteries.containsKey(mastery)) {
                throw new DataException("the mastery " + mastery + " does not exist, or its file has a problem");
            }
            if (pathOfMastery.containsKey(mastery)) {
                throw new DataException("the mastery " + mastery + " is already in the path "
                        + pathOfMastery.get(mastery).id() + "; a mastery belongs to one path");
            }
        }
        path.masteries().forEach(mastery -> pathOfMastery.put(mastery, path));
        paths.put(id, path);
    }

    private void readReserve(ResourceLocation id, JsonElement json) throws DataException {
        ReserveDefinition reserve = ReserveDefinition.read(id, json);
        PathDefinition path = paths.get(reserve.path());
        if (path == null) {
            throw new DataException("the path " + reserve.path() + " does not exist, or its file has a problem");
        }
        for (ResourceLocation mastery : reserve.perLevel().keySet()) {
            if (!path.masteries().contains(mastery)) {
                throw new DataException("the mastery " + mastery + " is not in the path " + path.id());
            }
        }
        reserves.put(id, reserve);
    }

    private void readNode(ResourceLocation id, JsonElement json) throws DataException {
        NodeDefinition node = NodeDefinition.read(id, json);
        MasteryDefinition mastery = masteries.get(node.mastery());
        if (mastery == null || !pathOfMastery.containsKey(node.mastery())) {
            throw new DataException("the mastery " + node.mastery() + " does not exist, has a problem or is in no path");
        }
        if (node.level() > mastery.highest()) {
            throw new DataException("it asks for level " + node.level() + ", and " + mastery.id() + " stops at " + mastery.highest());
        }
        if (node.points() > mastery.highest() * mastery.points()) {
            throw new DataException("it asks for " + node.points() + " points, and " + mastery.id() + " gives at most "
                    + mastery.highest() * mastery.points());
        }
        ResourceLocation power = node.power().orElse(null);
        if (power != null && !powers.containsKey(power)) {
            throw new DataException("the power " + power + " does not exist, or its file has a problem");
        }
        nodes.put(id, node);
    }

    /** Nodes point to each other, so they are checked together: leaving one out may leave out others. */
    private void dropLostNodes(Problems problems) {
        boolean again = true;
        while (again) {
            Map<ResourceLocation, String> lost = new TreeMap<>();
            nodes.values().forEach(node -> lostReason(node).ifPresent(reason -> lost.put(node.id(), reason)));
            if (lost.isEmpty()) {
                nodes.values().stream().filter(node -> leadsTo(node.id(), node.id(), new HashSet<>()))
                        .forEach(node -> lost.put(node.id(), "it asks for itself, through the nodes it requires"));
            }
            lost.forEach((id, reason) -> {
                nodes.remove(id);
                problems.report(file(Kind.NODE, id), reason);
            });
            again = !lost.isEmpty();
        }
    }

    private Optional<String> lostReason(NodeDefinition node) {
        for (ResourceLocation id : node.before()) {
            NodeDefinition before = nodes.get(id);
            if (before == null) {
                return Optional.of("the node " + id + " does not exist, or its file has a problem");
            }
            if (pathOfMastery.get(before.mastery()) != pathOfMastery.get(node.mastery())) {
                return Optional.of("the node " + id + " is of another path");
            }
            if (node.upgrades().filter(id::equals).isPresent() && before.kind() == NodeDefinition.Kind.UPGRADE) {
                return Optional.of("the node " + id + " is an upgrade too: point 'upgrades' to the power, and 'requires' to it");
            }
        }
        return Optional.empty();
    }

    private boolean leadsTo(ResourceLocation from, ResourceLocation to, Set<ResourceLocation> seen) {
        for (ResourceLocation before : nodes.get(from).before()) {
            if (before.equals(to) || seen.add(before) && leadsTo(before, to, seen)) {
                return true;
            }
        }
        return false;
    }

    private static String file(Kind kind, ResourceLocation id) {
        return id.getNamespace() + ":" + kind.folder() + "/" + id.getPath() + ".json";
    }

    public Optional<PathDefinition> path(ResourceLocation id) {
        return Optional.ofNullable(paths.get(id));
    }

    public Optional<MasteryDefinition> mastery(ResourceLocation id) {
        return Optional.ofNullable(masteries.get(id));
    }

    public Optional<ReserveDefinition> reserve(ResourceLocation id) {
        return Optional.ofNullable(reserves.get(id));
    }

    public Optional<PowerDefinition> power(ResourceLocation id) {
        return Optional.ofNullable(powers.get(id));
    }

    public Collection<PowerDefinition> powers() {
        return Collections.unmodifiableCollection(powers.values());
    }

    public Optional<NodeDefinition> node(ResourceLocation id) {
        return Optional.ofNullable(nodes.get(id));
    }

    public Optional<PathDefinition> pathOf(ResourceLocation mastery) {
        return Optional.ofNullable(pathOfMastery.get(mastery));
    }

    public List<ReserveDefinition> reservesOf(ResourceLocation path) {
        return reserves.values().stream().filter(reserve -> reserve.path().equals(path)).toList();
    }

    public Collection<PathDefinition> paths() {
        return Collections.unmodifiableCollection(paths.values());
    }

    public Collection<MasteryDefinition> masteries() {
        return Collections.unmodifiableCollection(masteries.values());
    }

    public Collection<ReserveDefinition> reserves() {
        return Collections.unmodifiableCollection(reserves.values());
    }

    public Collection<NodeDefinition> nodes() {
        return Collections.unmodifiableCollection(nodes.values());
    }

    /** The nodes of a mastery, from the lowest level. */
    public List<NodeDefinition> nodesOf(ResourceLocation mastery) {
        return nodes.values().stream().filter(node -> node.mastery().equals(mastery))
                .sorted(Comparator.comparingInt(NodeDefinition::level)).toList();
    }

    /** The files that were accepted, to send to the clients: they read them with the same rules. */
    public Map<Kind, Map<ResourceLocation, JsonElement>> files() {
        return Collections.unmodifiableMap(files);
    }
}
