package io.github.minecraftwithai.japi.data;

import com.google.gson.JsonElement;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import net.minecraft.resources.ResourceLocation;

/** Everything the data packs say. It never changes: a reload makes another one. */
public final class Definitions {
    /** The kinds of file, in the order they are read: each one may only point to those before it. */
    public enum Kind {
        MASTERY, PATH, RESERVE;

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

    /** The files that were accepted, to send to the clients: they read them with the same rules. */
    public Map<Kind, Map<ResourceLocation, JsonElement>> files() {
        return Collections.unmodifiableMap(files);
    }
}
