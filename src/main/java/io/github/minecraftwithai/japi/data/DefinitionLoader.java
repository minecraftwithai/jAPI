package io.github.minecraftwithai.japi.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.Reader;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.slf4j.Logger;

/** Reads the definitions when the world opens and on /reload. */
public final class DefinitionLoader extends SimplePreparableReloadListener<Definitions> {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static volatile Definitions current = Definitions.EMPTY;

    /** What the server uses now. The client has its own copy, in ClientData. */
    public static Definitions current() {
        return current;
    }

    @Override
    protected Definitions prepare(ResourceManager manager, ProfilerFiller profiler) {
        Map<Definitions.Kind, Map<ResourceLocation, JsonElement>> files = new EnumMap<>(Definitions.Kind.class);
        for (Definitions.Kind kind : Definitions.Kind.values()) {
            files.put(kind, files(manager, kind.folder()));
        }
        return Definitions.read(files, (file, problem) -> LOGGER.error("Problem in {}: {}", file, problem));
    }

    @Override
    protected void apply(Definitions read, ResourceManager manager, ProfilerFiller profiler) {
        current = read;
        LOGGER.info("Loaded {} paths, {} masteries, {} reserves, {} powers and {} nodes", read.paths().size(), read.masteries().size(),
                read.reserves().size(), read.powers().size(), read.nodes().size());
    }

    /** Every JSON of a folder of the data packs, by its id. */
    public static Map<ResourceLocation, JsonElement> files(ResourceManager manager, String folder) {
        FileToIdConverter converter = FileToIdConverter.json(folder);
        Map<ResourceLocation, JsonElement> files = new HashMap<>();
        for (Map.Entry<ResourceLocation, Resource> file : converter.listMatchingResources(manager).entrySet()) {
            try (Reader reader = file.getValue().openAsReader()) {
                files.put(converter.fileToId(file.getKey()), JsonParser.parseReader(reader));
            } catch (IOException | JsonParseException e) {
                LOGGER.error("Problem in {}: it is not valid JSON: {}", file.getKey(), e.getMessage());
            }
        }
        return files;
    }
}
