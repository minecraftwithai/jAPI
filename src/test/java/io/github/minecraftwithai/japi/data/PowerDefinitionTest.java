package io.github.minecraftwithai.japi.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import io.github.minecraftwithai.japi.api.PowerTypes;
import io.github.minecraftwithai.japi.data.PowerDefinition.Cast;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class PowerDefinitionTest {
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("p", "x");

    static {
        PowerTypes.register(ID, use -> { });
    }

    private static PowerDefinition read(String fields) throws DataException {
        return PowerDefinition.read(ID, JsonParser.parseString(("{'type': 'p:x'" + fields + "}").replace('\'', '"')), Definitions.EMPTY);
    }

    @Test
    void onlyTheTypeIsNeeded() throws DataException {
        PowerDefinition power = read("");
        assertEquals(Cast.INSTANT, power.cast());
        assertEquals(ID, power.waits(), "it waits alone");
        assertTrue(power.cost().parts().isEmpty() && power.icon().isEmpty() && !power.griefing());
        assertEquals(new Icon(false, ResourceLocation.fromNamespaceAndPath("p", "icons/fire")),
                read(", 'icon': 'p:icons/fire'").icon().orElseThrow());
        assertEquals(Optional.empty(), power.icon());
    }

    @Test
    void aValueMayChangeWithTheLevel() throws DataException {
        PowerDefinition power = read(", 'values': {'strength': {'8': 6, '1': 4, '12': 9.5}, 'range': 10, 'late': {'5': 2}}");
        LevelValue strength = power.values().get("strength");
        assertEquals(4, strength.at(1));
        assertEquals(4, strength.at(7));
        assertEquals(6, strength.at(8));
        assertEquals(9.5, strength.at(20));
        assertEquals(10, power.values().get("range").at(3));
        assertEquals(2, power.values().get("late").at(1), "under the first step");
    }

    @Test
    void theEffectsAreOnlyNames() throws DataException {
        PowerDefinition power = read(", 'cast': 'toggle', 'effects': {'during': 'p:halo', 'hit': 'p:sparks'}");
        assertEquals(new PowerDefinition.Effects(Optional.empty(), Optional.of(ResourceLocation.fromNamespaceAndPath("p", "halo")),
                Optional.of(ResourceLocation.fromNamespaceAndPath("p", "sparks"))), power.effects());
        assertEquals(PowerDefinition.Effects.NONE, read("").effects());
    }

    @Test
    void whatIsWrongIsSaid() {
        for (String[] wrong : new String[][] {
                {", 'cast': 'charged'", "must be one of [instant, continuous, toggle]"},
                {", 'values': {'a': {'one': 1}}", "levels such as \"8\""},
                {", 'values': {'a': {}}", "at least one level"},
                {", 'when': ['p:never']", "the condition p:never does not exist"},
                {", 'icon': 'p:fire'", "must be a piece"},
                {", 'cost': {'p:mana': 1}", "is not a reserve that exists"},
                {", 'effects': {'during': 'p:halo'}", "is for a power that goes on"},
                {", 'effects': {'end': 'p:halo'}", "unknown field 'effects.end'"},
                {", 'speed': 1", "unknown field 'speed'"}}) {
            String message = assertThrows(DataException.class, () -> read(wrong[0])).getMessage();
            assertTrue(message.contains(wrong[1]), message);
        }
        String message = assertThrows(DataException.class, () -> PowerDefinition.read(ID,
                JsonParser.parseString("{\"type\": \"p:other\"}"), Definitions.EMPTY)).getMessage();
        assertTrue(message.contains("no mod registered the power type p:other"), message);
    }
}
