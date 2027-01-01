package io.github.minecraftwithai.japi.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import java.util.List;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.Climate.Parameter;
import net.minecraft.world.level.biome.Climate.ParameterPoint;
import org.junit.jupiter.api.Test;

class BiomePlaceTest {
    private static BiomePlace read(String fields) throws DataException {
        return BiomePlace.read(JsonParser.parseString(("{'biome': 'a:new'" + fields + "}").replace('\'', '"')));
    }

    private static Climate.TargetPoint at(float temperature, float humidity, float weirdness) {
        return Climate.target(temperature, humidity, 0.3F, -0.2F, 0, weirdness);
    }

    @Test
    void itAsksForEveryMeasure() throws DataException {
        BiomePlace place = read(", 'inside': ['a:field'], 'where': {'temperature': [-0.5, 2], 'weirdness': [0, 0.5]}");
        assertTrue(place.has(at(0, -1, 0.2F)));
        assertTrue(place.has(at(-0.5F, 1, 0.5F)), "the ends count");
        assertFalse(place.has(at(-0.6F, 0, 0.2F)), "too cold");
        assertFalse(place.has(at(0, 0, 0.6F)), "too strange");
        Parameter all = Parameter.span(-1, 1);
        assertTrue(place.touches(new ParameterPoint(Parameter.span(-1, 0), all, all, all, Parameter.point(0), all, 0)));
        assertFalse(place.touches(new ParameterPoint(Parameter.span(-1, -0.6F), all, all, all, Parameter.point(0), all, 0)));
    }

    @Test
    void withNoClimateItTakesAllOfThem() throws DataException {
        BiomePlace place = read(", 'inside': ['a:field']");
        assertTrue(place.has(at(1, -1, 1)));
        assertEquals("minecraft:overworld", place.world().toString());
    }

    @Test
    void wrongFilesSayWhatIsWrong() {
        for (String fields : List.of("", ", 'inside': []", ", 'inside': ['a:new']", ", 'inside': ['a:field'], 'where': {'heat': [0, 1]}",
                ", 'inside': ['a:field'], 'where': {'humidity': [1, 0]}", ", 'inside': ['a:field'], 'where': {'humidity': [0]}", ", 'inside': ['a:field'], 'size': 2")) {
            assertThrows(DataException.class, () -> read(fields), fields);
        }
    }
}
