package io.github.minecraftwithai.japi.api;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;

/** What the powers of the mods do. Register in the constructor of the main class, on both sides. */
public final class PowerTypes {
    private static final Map<ResourceLocation, PowerType> ALL = new ConcurrentHashMap<>();

    private PowerTypes() {
    }

    public static void register(ResourceLocation id, PowerType type) {
        if (ALL.putIfAbsent(id, type) != null) {
            throw new IllegalArgumentException("the power type " + id + " already exists");
        }
    }

    public static Optional<PowerType> get(ResourceLocation id) {
        return Optional.ofNullable(ALL.get(id));
    }

    public static Set<ResourceLocation> names() {
        return new TreeSet<>(ALL.keySet());
    }
}
