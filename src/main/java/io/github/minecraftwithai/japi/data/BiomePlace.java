package io.github.minecraftwithai.japi.data;

import com.google.gson.JsonElement;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.function.ToLongFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Climate.Parameter;
import net.minecraft.world.level.biome.Climate.ParameterPoint;
import net.minecraft.world.level.biome.Climate.TargetPoint;

/**
 * Where a biome of a mod is born: in a part of the land that the game gives to other biomes. All the rest of the land stays
 * as it was.
 *
 * @param world the list of biomes it goes into, such as that of the Overworld
 * @param where the part of each measure of the climate; one that is not there is taken whole
 */
public record BiomePlace(ResourceLocation biome, ResourceLocation world, List<ResourceLocation> inside, Map<Measure, Parameter> where) {
    private static final ResourceLocation OVERWORLD = ResourceLocation.withDefaultNamespace("overworld");

    /** The measures by which the game chooses a biome, with the names of its own files. */
    public enum Measure {
        TEMPERATURE(ParameterPoint::temperature, TargetPoint::temperature),
        HUMIDITY(ParameterPoint::humidity, TargetPoint::humidity),
        CONTINENTALNESS(ParameterPoint::continentalness, TargetPoint::continentalness),
        EROSION(ParameterPoint::erosion, TargetPoint::erosion),
        DEPTH(ParameterPoint::depth, TargetPoint::depth),
        WEIRDNESS(ParameterPoint::weirdness, TargetPoint::weirdness);

        private final Function<ParameterPoint, Parameter> land;
        private final ToLongFunction<TargetPoint> point;

        Measure(Function<ParameterPoint, Parameter> land, ToLongFunction<TargetPoint> point) {
            this.land = land;
            this.point = point;
        }

        private Parameter of(ParameterPoint place) {
            return land.apply(place);
        }

        private long of(TargetPoint place) {
            return point.applyAsLong(place);
        }
    }

    public static BiomePlace read(JsonElement json) throws DataException {
        Fields fields = Fields.of(json, "");
        Map<Measure, Parameter> where = new EnumMap<>(Measure.class);
        if (fields.has("where")) {
            Fields parts = fields.object("where");
            for (Measure measure : Measure.values()) {
                String name = measure.name().toLowerCase(Locale.ROOT);
                if (parts.has(name)) {
                    List<Double> ends = parts.numbers(name, -2, 2);
                    if (ends.size() != 2 || ends.get(0) >= ends.get(1)) {
                        throw new DataException("'" + parts.path(name) + "' must be from the lower to the higher, such as [-1, -0.5]");
                    }
                    where.put(measure, Parameter.span(ends.get(0).floatValue(), ends.get(1).floatValue()));
                }
            }
            parts.end();
        }
        BiomePlace place = new BiomePlace(fields.id("biome"), fields.has("world") ? fields.id("world") : OVERWORLD, fields.ids("inside"), Map.copyOf(where));
        fields.end();
        if (place.inside.contains(place.biome)) {
            throw new DataException("'inside' cannot have the biome itself");
        }
        return place;
    }

    /** Whether this climate is the one it asks for. */
    public boolean has(TargetPoint climate) {
        return where.entrySet().stream().allMatch(part -> part.getValue().distance(part.getKey().of(climate)) == 0);
    }

    /** Whether some of this land has the climate it asks for. */
    public boolean touches(ParameterPoint land) {
        return where.entrySet().stream().allMatch(part -> part.getValue().distance(part.getKey().of(land)) == 0);
    }
}
