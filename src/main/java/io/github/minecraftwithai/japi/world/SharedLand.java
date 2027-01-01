package io.github.minecraftwithai.japi.world;

import com.mojang.datafixers.util.Pair;
import io.github.minecraftwithai.japi.data.BiomePlace;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.world.level.biome.Climate;

/**
 * The biomes of a world with one more. The game chooses as it always did, and only then the new biome takes its part. To
 * change the lands themselves would also move the borders of biomes that have nothing to do with it: many of them overlap,
 * and which one wins depends on the whole list.
 */
final class SharedLand<T> extends Climate.ParameterList<T> {
    private final Climate.ParameterList<T> before;
    private final BiomePlace place;
    private final Predicate<T> givesLand;
    private final T biome;

    private SharedLand(Climate.ParameterList<T> before, List<Pair<Climate.ParameterPoint, T>> added, BiomePlace place, Predicate<T> givesLand, T biome) {
        super(Stream.concat(before.values().stream(), added.stream()).toList());
        this.before = before;
        this.place = place;
        this.givesLand = givesLand;
        this.biome = biome;
    }

    /** The same list, if none of those lands has the climate that the biome asks for. */
    static <T> Climate.ParameterList<T> of(Climate.ParameterList<T> before, BiomePlace place, Predicate<T> givesLand, T biome) {
        List<Pair<Climate.ParameterPoint, T>> added = before.values().stream().filter(land -> givesLand.test(land.getSecond()) && place.touches(land.getFirst()))
                .map(land -> Pair.of(land.getFirst(), biome)).toList();
        return added.isEmpty() ? before : new SharedLand<>(before, added, place, givesLand, biome);
    }

    @Override
    public T findValue(Climate.TargetPoint climate) {
        T chosen = before.findValue(climate);
        return givesLand.test(chosen) && place.has(climate) ? biome : chosen;
    }
}
