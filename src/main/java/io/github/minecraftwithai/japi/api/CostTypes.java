package io.github.minecraftwithai.japi.api;

import com.google.gson.JsonElement;
import io.github.minecraftwithai.japi.data.DataException;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;

/** The kinds of cost of the mods, beside those of jAPI. Register in the constructor of the main class, on both sides. */
public final class CostTypes {
    @FunctionalInterface
    public interface Reader {
        /** @throws DataException with a message for who wrote the file */
        CostPart read(JsonElement json) throws DataException;
    }

    private static final Map<ResourceLocation, Reader> ALL = new ConcurrentHashMap<>();

    private CostTypes() {
    }

    public static void register(ResourceLocation id, Reader reader) {
        if (ALL.putIfAbsent(id, reader) != null) {
            throw new IllegalArgumentException("the cost " + id + " already exists");
        }
    }

    public static Optional<Reader> get(ResourceLocation id) {
        return Optional.ofNullable(ALL.get(id));
    }
}
