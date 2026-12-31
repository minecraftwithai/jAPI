package io.github.minecraftwithai.japi.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import io.github.minecraftwithai.japi.data.DataException;
import java.io.IOException;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.ResourceLocationException;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.slf4j.Logger;

/** Reads the files of the drawing tools in the assets of every mod. */
public final class ClientFiles {
    private static final Logger LOGGER = LogUtils.getLogger();

    @FunctionalInterface
    public interface FileReader<T> {
        T read(ResourceLocation id, JsonElement json) throws DataException;
    }

    private ClientFiles() {
    }

    /** Every file of a folder that can be read. The others are in the log. */
    public static <T> Map<ResourceLocation, T> read(ResourceManager manager, String folder, FileReader<T> reader) {
        FileToIdConverter converter = FileToIdConverter.json(folder);
        Map<ResourceLocation, T> files = new HashMap<>();
        converter.listMatchingResources(manager).forEach((name, file) -> {
            ResourceLocation id = converter.fileToId(name);
            readOne(name, id, file, reader).ifPresent(read -> files.put(id, read));
        });
        return files;
    }

    /** @param where the whole name of the file, for the log */
    public static <T> Optional<T> readOne(ResourceLocation where, ResourceLocation id, Resource file, FileReader<T> reader) {
        try (Reader text = file.openAsReader()) {
            return Optional.of(reader.read(id, JsonParser.parseReader(text)));
        } catch (IOException | JsonParseException | IllegalStateException | ResourceLocationException | DataException e) {
            LOGGER.error("Problem in {}: {}", where, e.getMessage());
            return Optional.empty();
        }
    }
}
