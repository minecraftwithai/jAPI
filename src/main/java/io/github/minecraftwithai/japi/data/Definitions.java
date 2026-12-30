package io.github.minecraftwithai.japi.data;

import com.google.gson.JsonElement;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import net.minecraft.resources.ResourceLocation;

/** Every path and mastery of the data packs. It never changes: a reload makes another one. */
public final class Definitions {
    public static final Definitions EMPTY = read(Map.of(), Map.of(), (file, problem) -> { });

    private final Map<ResourceLocation, PathDefinition> paths = new TreeMap<>();
    private final Map<ResourceLocation, MasteryDefinition> masteries = new TreeMap<>();
    private final Map<ResourceLocation, PathDefinition> pathOfMastery = new HashMap<>();
    private final Map<ResourceLocation, JsonElement> pathFiles = new TreeMap<>();
    private final Map<ResourceLocation, JsonElement> masteryFiles = new TreeMap<>();

    /** Hears about each file that was left out, or that is useless as it is. */
    @FunctionalInterface
    public interface Problems {
        /** @param file such as {@code magi:japi/path/wizard.json} */
        void report(String file, String problem);
    }

    private Definitions() {
    }

    /** Reads what it can. A wrong file is reported and left out; the others still work. */
    public static Definitions read(Map<ResourceLocation, JsonElement> paths, Map<ResourceLocation, JsonElement> masteries,
                                   Problems problems) {
        Definitions all = new Definitions();
        new TreeMap<>(masteries).forEach((id, json) -> {
            try {
                all.masteries.put(id, MasteryDefinition.read(id, json));
                all.masteryFiles.put(id, json);
            } catch (DataException e) {
                problems.report(file("mastery", id), e.getMessage());
            }
        });
        new TreeMap<>(paths).forEach((id, json) -> {
            try {
                PathDefinition path = PathDefinition.read(id, json);
                for (ResourceLocation mastery : path.masteries()) {
                    if (!all.masteries.containsKey(mastery)) {
                        throw new DataException("the mastery " + mastery + " does not exist, or its file has a problem");
                    }
                    if (all.pathOfMastery.containsKey(mastery)) {
                        throw new DataException("the mastery " + mastery + " is already in the path "
                                + all.pathOfMastery.get(mastery).id() + "; a mastery belongs to one path");
                    }
                }
                path.masteries().forEach(mastery -> all.pathOfMastery.put(mastery, path));
                all.paths.put(id, path);
                all.pathFiles.put(id, json);
            } catch (DataException e) {
                problems.report(file("path", id), e.getMessage());
            }
        });
        for (ResourceLocation mastery : all.masteries.keySet()) {
            if (!all.pathOfMastery.containsKey(mastery)) {
                problems.report(file("mastery", mastery), "no path uses this mastery, so nobody can have it");
            }
        }
        return all;
    }

    private static String file(String folder, ResourceLocation id) {
        return id.getNamespace() + ":japi/" + folder + "/" + id.getPath() + ".json";
    }

    public Optional<PathDefinition> path(ResourceLocation id) {
        return Optional.ofNullable(paths.get(id));
    }

    public Optional<MasteryDefinition> mastery(ResourceLocation id) {
        return Optional.ofNullable(masteries.get(id));
    }

    public Optional<PathDefinition> pathOf(ResourceLocation mastery) {
        return Optional.ofNullable(pathOfMastery.get(mastery));
    }

    public Collection<PathDefinition> paths() {
        return Collections.unmodifiableCollection(paths.values());
    }

    public Collection<MasteryDefinition> masteries() {
        return Collections.unmodifiableCollection(masteries.values());
    }

    /** The files that were accepted, to send to the clients: they read them with the same rules. */
    public Map<ResourceLocation, JsonElement> pathFiles() {
        return Collections.unmodifiableMap(pathFiles);
    }

    public Map<ResourceLocation, JsonElement> masteryFiles() {
        return Collections.unmodifiableMap(masteryFiles);
    }
}
