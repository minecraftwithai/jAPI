package io.github.minecraftwithai.japi.client.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import io.github.minecraftwithai.japi.client.gui.TreeLayout.Spot;
import io.github.minecraftwithai.japi.data.DataException;
import io.github.minecraftwithai.japi.data.Definitions;
import io.github.minecraftwithai.japi.data.Definitions.Kind;
import io.github.minecraftwithai.japi.data.GuiScreen.Rect;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class TreeLayoutTest {
    private static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath("t", name);
    }

    /** @param nodes such as "b:a,c", b after a and c, with 10 from one place to the next */
    private static Map<String, Spot> layout(Map<ResourceLocation, Spot> written, String... nodes) throws DataException {
        Map<ResourceLocation, JsonElement> files = new HashMap<>();
        for (String node : nodes) {
            String[] parts = node.split(":");
            String before = parts.length == 1 ? "" : List.of(parts[1].split(",")).stream().map(name -> "\"t:" + name + "\"").collect(Collectors.joining(","));
            files.put(id(parts[0]), JsonParser.parseString("{\"mastery\": \"t:m\"" + (before.isEmpty() ? "" : ", \"requires\": [" + before + "]") + "}"));
        }
        Definitions definitions = Definitions.read(Map.of(
                Kind.PATH, Map.of(id("p"), JsonParser.parseString("{\"masteries\": [\"t:m\"]}")),
                Kind.MASTERY, Map.of(id("m"), JsonParser.parseString("{\"cap\": 5, \"curve\": [10]}")),
                Kind.NODE, files), (file, problem) -> { throw new AssertionError(file + ": " + problem); });
        return TreeLayout.of(new ArrayList<>(definitions.nodesOf(id("m"))), written, 10, 10).entrySet().stream()
                .collect(Collectors.toMap(entry -> entry.getKey().getPath(), Map.Entry::getValue));
    }

    @Test
    void whatComesAfterIsToTheRight() throws DataException {
        Map<String, Spot> spots = layout(Map.of(), "a", "b:a", "c:b", "d:a,c");
        assertEquals(new Spot(0, 0), spots.get("a"));
        assertEquals(10, spots.get("b").x());
        assertEquals(20, spots.get("c").x());
        assertEquals(30, spots.get("d").x(), "after all that it asks for");
    }

    @Test
    void aNodeIsInTheMiddleOfItsBranches() throws DataException {
        Map<String, Spot> spots = layout(Map.of(), "a", "b:a", "c:a", "d");
        assertEquals(new Spot(10, 0), spots.get("b"));
        assertEquals(new Spot(10, 10), spots.get("c"));
        assertEquals(new Spot(0, 5), spots.get("a"));
        assertEquals(new Spot(0, 20), spots.get("d"), "another branch goes under it");
    }

    @Test
    void noTwoAreInTheSamePlace() throws DataException {
        Map<String, Spot> spots = layout(Map.of(), "a", "b", "c:a,b", "d:b", "e:c,d", "f:a", "g:e", "h:e", "i:f,b", "j");
        assertEquals(10, spots.values().stream().distinct().count());
    }

    @Test
    void whatTheFilePlacesStaysThere() throws DataException {
        Map<String, Spot> spots = layout(Map.of(id("a"), new Spot(37, 12)), "a", "b:a", "c");
        assertEquals(new Spot(37, 12), spots.get("a"));
        assertEquals(47, spots.get("b").x(), "still to the right of what it asks for");
        assertTrue(spots.get("b").y() >= 22 && spots.get("c").y() >= 22, "the others go under it");
    }

    @Test
    void theViewShowsWhatFitsInTheMiddleAndKeepsTheRestNear() {
        TreeView view = new TreeView();
        view.set(new Rect(100, 50, 200, 100), new Rect(0, 0, 100, 400));
        assertEquals(-50, view.x());
        assertEquals(0, view.y());
        view.drag(0, -1000);
        assertEquals(300, view.y(), "not past the end");
        double under = view.treeY(120);
        view.zoom(1, 150, 120);
        assertEquals(2, view.zoom());
        assertEquals(under, view.treeY(120), 0.5, "what is under the mouse stays there");
        assertEquals(new Rect(100, 50, 200, 100), view.onScreen(new Rect((int) view.x(), (int) view.y(), 100, 50)));
    }
}
