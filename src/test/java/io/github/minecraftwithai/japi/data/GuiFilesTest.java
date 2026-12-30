package io.github.minecraftwithai.japi.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import io.github.minecraftwithai.japi.data.GuiScreen.Element;
import io.github.minecraftwithai.japi.data.GuiScreen.Rect;
import io.github.minecraftwithai.japi.data.GuiScreen.Size;
import io.github.minecraftwithai.japi.data.GuiSheet.Fill;
import io.github.minecraftwithai.japi.data.GuiSheet.Place;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Objects;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class GuiFilesTest {
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("t", "x");
    private static final Size STILL = new Size(0, 0);

    private static JsonElement json(String text) {
        return JsonParser.parseString(text.replace('\'', '"'));
    }

    private static JsonElement own(String file) throws IOException {
        try (Reader reader = new InputStreamReader(Objects.requireNonNull(
                GuiFilesTest.class.getResourceAsStream("/assets/japi/" + file)), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader);
        }
    }

    private static GuiScreen screen(String elements) throws DataException {
        return GuiScreen.read(ID, json("{'format': 1, 'elements': [" + elements + "]}"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"bar", "tree", "tree_details"})
    void theScreensOfJapiArePlacedAsTheToolPlacedThem(String name) throws Exception {
        JsonElement file = own("gui_screens/" + name + ".json");
        GuiScreen screen = GuiScreen.read(ID, file);
        Map<String, Rect> places = screen.place(427, 240, Element::size, element -> STILL);
        file.getAsJsonObject().getAsJsonArray("elements").forEach(one -> {
            var element = one.getAsJsonObject();
            assertEquals(new Rect(element.get("x").getAsInt(), element.get("y").getAsInt(), element.get("width").getAsInt(),
                    element.get("height").getAsInt()), places.get(element.get("id").getAsString()), element.get("id").getAsString());
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"bar", "tree", "tree_details"})
    void everyPieceOfTheScreensIsInTheSheet(String name) throws Exception {
        GuiSheet sheet = GuiSheet.read(ID, own("gui_sheets/japi_gui.json"));
        for (Element element : GuiScreen.read(ID, own("gui_screens/" + name + ".json")).elements()) {
            assertTrue(element.sheet().isEmpty() || sheet.piece(element.piece()).isPresent(), element.piece());
        }
        assertEquals(Fill.UP, sheet.piece("cooldown").orElseThrow().fill());
    }

    @Test
    void whatIsInsideMovesAndGrowsWithItsParent() throws Exception {
        GuiScreen screen = screen("{'id': 'plate', 'type': 'group', 'anchor': 'right', 'at': [-10, 0], 'width': 20, 'height': 11},"
                + "{'id': 'text', 'type': 'text', 'parent': 'plate', 'anchor': 'center', 'width': 7, 'height': 8}");
        Map<String, Rect> places = screen.place(100, 50, Element::size, element -> element.id().equals("plate") ? new Size(1, 2) : STILL);
        assertEquals(new Rect(71, 21, 20, 11), places.get("plate"));
        assertEquals(new Rect(77, 22, 7, 8), places.get("text"));
        places = screen.place(100, 50, element -> element.id().equals("plate") ? new Size(30, 11) : element.size(), element -> STILL);
        assertEquals(new Rect(60, 19, 30, 11), places.get("plate"));
    }

    @Test
    void aStateThatIsMissingShowsTheNormalOne() throws Exception {
        GuiSheet sheet = GuiSheet.read(ID, json("{'format': 1, 'sheet': [32, 32], 'new': 1, 'pieces': {'a': {'size': [4, 4], 'at': {'normal': [1, 2], 'on': [8, 0]}}}}"));
        assertEquals(new Place(8, 0), sheet.piece("a").orElseThrow().look("on"));
        assertEquals(new Place(1, 2), sheet.piece("a").orElseThrow().look("sealed"));
    }

    @Test
    void whatIsWrongIsSaid() {
        for (String[] wrong : new String[][] {
                {"{'format': 2, 'sheet': [1, 1], 'pieces': {}}", "in the format 2"},
                {"{'format': 1, 'sheet': [8, 8], 'pieces': {'a': {'size': [4, 4], 'at': {'normal': [5, 0]}}}}", "outside of the sheet"},
                {"{'format': 1, 'sheet': [8, 8], 'pieces': {'a': {'size': [4, 4], 'at': {'on': [0, 0]}}}}", "at.normal' is missing"},
                {"{'format': 1, 'sheet': [8, 8], 'pieces': {'a': {'size': [4, 4], 'at': {'normal': [0, 0]}, 'stretch': {'type': 'nine_slice', 'border': [2, 0, 2, 0]}}}}", "leave a middle"}}) {
            String message = assertThrows(DataException.class, () -> GuiSheet.read(ID, json(wrong[0]))).getMessage();
            assertTrue(message.contains(wrong[1]), message);
        }
        for (String[] wrong : new String[][] {
                {"{'id': 'a', 'type': 'piece'}", "such as \"sheet/piece\""},
                {"{'id': 'a', 'type': 'group', 'parent': 'b'}, {'id': 'b', 'type': 'group'}", "before its parent"},
                {"{'id': 'a', 'type': 'group'}, {'id': 'a', 'type': 'group'}", "two elements"},
                {"{'id': 'a', 'type': 'text', 'color': 'red'}", "such as \"#ffcc00\""}}) {
            String message = assertThrows(DataException.class, () -> screen(wrong[0])).getMessage();
            assertTrue(message.contains(wrong[1]), message);
        }
    }
}
