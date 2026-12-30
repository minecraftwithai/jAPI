package io.github.minecraftwithai.japi.api;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/**
 * What a cost needs to know of the use.
 *
 * @param power   what is being paid for
 * @param tags    the groups the power is in, such as fire; modifiers may be for one of them
 * @param numbers what only the mod knows, by the names the cost asks for: the distance, the size
 * @param key     the thing, for a keyed reserve that does not say it in the file
 */
public record CostContext(ResourceLocation power, Set<ResourceLocation> tags, Map<String, Double> numbers,
                          Optional<ResourceLocation> key) {
    public CostContext {
        tags = Set.copyOf(tags);
        numbers = Map.copyOf(numbers);
    }

    public static CostContext of(ResourceLocation power, ResourceLocation... tags) {
        return new CostContext(power, Set.of(tags), Map.of(), Optional.empty());
    }

    public CostContext with(String name, double number) {
        Map<String, Double> more = new HashMap<>(numbers);
        more.put(name, number);
        return new CostContext(power, tags, more, key);
    }

    public CostContext forKey(ResourceLocation key) {
        return new CostContext(power, tags, numbers, Optional.of(key));
    }

    /** The power and its tags: what a modifier may be for. */
    public Set<ResourceLocation> about() {
        Set<ResourceLocation> about = new HashSet<>(tags);
        about.add(power);
        return about;
    }
}
