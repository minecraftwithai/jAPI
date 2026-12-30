package io.github.minecraftwithai.japi.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import io.github.minecraftwithai.japi.data.Definitions.Kind;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DefinitionsTest {
    private static final ResourceLocation ID = ResourceLocation.parse("mod:thing");

    private static JsonElement json(String text) {
        return JsonParser.parseString(text.replace('\'', '"'));
    }

    private static MasteryDefinition mastery(String text) throws DataException {
        return MasteryDefinition.read(ID, json(text));
    }

    @Test
    void readsAMasteryWithEverything() throws DataException {
        MasteryDefinition mastery = mastery("""
                {'caps': [20, 14, 7], 'start_level': 2, 'curve': {'base': 100, 'growth': 1.5, 'add': 10},
                 'repeat': {'drop': 0.2, 'minimum': 0.1, 'recover': 600},
                 'sources': {'mod:cast': {'amount': 5, 'per_day': 50}, 'mod:brew': {'repeat': {'drop': 0}}}}""");
        assertEquals(List.of(20, 14, 7), mastery.caps());
        assertEquals(7, mastery.cap(2));
        assertEquals(7, mastery.cap(9), "a position after the last uses the last cap");
        assertEquals(2, mastery.startLevel());
        assertEquals(100, mastery.curve().cost(1));
        assertEquals(160, mastery.curve().cost(2));
        assertEquals(new SourceRule(5, 50, new RepeatRule(0.2, 0.1, 600)), mastery.source(ResourceLocation.parse("mod:cast")));
        assertEquals(0, mastery.source(ResourceLocation.parse("mod:brew")).repeat().drop());
        assertEquals(0.2, mastery.source(ResourceLocation.parse("mod:other")).repeat().drop(), "a source not listed uses the rule of the mastery");
    }

    @Test
    void aListOfCostsRepeatsTheLast() throws DataException {
        LevelCurve curve = mastery("{'cap': 5, 'curve': [10, 30]}").curve();
        assertEquals(List.of(10.0, 10.0, 30.0, 30.0), List.of(curve.cost(0), curve.cost(1), curve.cost(2), curve.cost(4)));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
        "{'curve': [10]}                                              | write 'cap'",
        "{'cap': 5, 'caps': [5], 'curve': [10]}                       | write 'cap'",
        "{'cap': 5}                                                   | 'curve' is missing",
        "{'cap': 0, 'curve': [10]}                                    | 'cap' must be a number from 1 to 1000, not 0",
        "{'cap': 2.5, 'curve': [10]}                                  | 'cap' must be a whole number",
        "{'cap': 5, 'curve': []}                                      | at least one value",
        "{'cap': 5, 'curve': [10, 0]}                                 | 'curve' must be a number from 1",
        "{'cap': 5, 'curve': {'base': 10, 'grow': 2}}                 | unknown field 'curve.grow'",
        "{'cap': 1000, 'curve': {'base': 10, 'growth': 2}}            | more than a billion",
        "{'cap': 5, 'start_level': 6, 'curve': [10]}                  | 'start_level' must be a number from 0 to 5",
        "{'cap': 5, 'curve': [10], 'sources': {'cast': {}}}           | not \"cast\"",
        "{'cap': 5, 'curve': [10], 'sources': {'a:b': {'amount': -1}}}| 'sources.a:b.amount' must be a number from 0",
        "{'cap': 5, 'curve': [10], 'repeat': {'drop': 2}}             | 'repeat.drop' must be a number from 0 to 1",
        "{'cap': '5', 'curve': [10]}                                  | 'cap' must be a number",
        "[1]                                                          | the file must be an object",
    })
    void saysWhatIsWrongInAMastery(String text, String expected) {
        String message = assertThrows(DataException.class, () -> mastery(text)).getMessage();
        assertTrue(message.contains(expected), message);
    }

    @Test
    void oneWrongFileDoesNotTakeTheOthers() {
        Map<String, String> problems = new TreeMap<>();
        Definitions all = Definitions.read(Map.of(
                Kind.PATH, Map.of(ResourceLocation.parse("a:good"), json("{'masteries': ['a:one']}"),
                        ResourceLocation.parse("a:lost"), json("{'masteries': ['a:nobody']}"),
                        ResourceLocation.parse("b:thief"), json("{'masteries': ['a:one']}"),
                        ResourceLocation.parse("b:twice"), json("{'masteries': ['a:two', 'a:two']}"),
                        ResourceLocation.parse("b:typo"), json("{'masteries': ['a:two'], 'exclusiv': true}")),
                Kind.MASTERY, Map.of(ResourceLocation.parse("a:one"), json("{'cap': 5, 'curve': [10]}"),
                        ResourceLocation.parse("a:two"), json("{'cap': 5, 'curve': [10]}"),
                        ResourceLocation.parse("a:bad"), json("{'cap': 5}"))),
                problems::put);
        assertEquals(List.of(ResourceLocation.parse("a:good")), all.paths().stream().map(PathDefinition::id).toList());
        assertEquals(2, all.masteries().size());
        assertEquals("a:good", all.pathOf(ResourceLocation.parse("a:one")).orElseThrow().id().toString());
        assertEquals(List.of("a:japi/mastery/bad.json", "a:japi/mastery/two.json", "a:japi/path/lost.json",
                "b:japi/path/thief.json", "b:japi/path/twice.json", "b:japi/path/typo.json"), List.copyOf(problems.keySet()));
        assertTrue(problems.get("a:japi/path/lost.json").contains("a:nobody does not exist"));
        assertTrue(problems.get("b:japi/path/thief.json").contains("already in the path a:good"));
        assertTrue(problems.get("b:japi/path/typo.json").contains("unknown field 'exclusiv'"));

        // What goes to the client gives the same result there, with no complaint.
        Definitions client = Definitions.read(all.files(),
                (file, problem) -> assertTrue(problem.contains("no path uses"), file + ": " + problem));
        assertEquals(List.copyOf(all.paths()), List.copyOf(client.paths()));
        assertEquals(List.copyOf(all.masteries()), List.copyOf(client.masteries()));
    }
}
