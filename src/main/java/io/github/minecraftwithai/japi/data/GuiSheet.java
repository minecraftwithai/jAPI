package io.github.minecraftwithai.japi.data;

import com.google.gson.JsonElement;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/**
 * {@code assets/<mod>/gui_sheets/<name>.json}: where each piece is in {@code textures/gui/<name>.png}. The drawing
 * tools write it. A field this version does not know is left alone; what changes the meaning changes the format.
 */
public record GuiSheet(ResourceLocation id, int width, int height, Map<String, Piece> pieces) {
    static final int FORMAT = 1;
    public static final String NORMAL = "normal";
    public static final String FULL = "full";

    public enum Stretch { NONE, NINE_SLICE, TILE, STRETCH }

    /** Where a bar grows to. */
    public enum Fill { NONE, RIGHT, LEFT, UP, DOWN }

    /** The top left corner of a drawing in the sheet. */
    public record Place(int u, int v) {
    }

    /**
     * @param looks  a place for each state; "normal" is always there
     * @param border left, top, right and bottom: what never stretches
     */
    public record Piece(int width, int height, Map<String, Place> looks, Stretch stretch, List<Integer> border, Fill fill) {
        public Place look(String state) {
            return looks.getOrDefault(state, looks.get(NORMAL));
        }
    }

    public static GuiSheet read(ResourceLocation id, JsonElement json) throws DataException {
        Fields fields = Fields.of(json, "");
        checkFormat(fields);
        List<Integer> sheet = pair(fields, "sheet", 1, 4096);
        Map<String, Piece> pieces = new HashMap<>();
        Fields all = fields.object("pieces");
        for (String name : all.keys()) {
            pieces.put(name, piece(all.object(name), sheet));
        }
        return new GuiSheet(id, sheet.get(0), sheet.get(1), Map.copyOf(pieces));
    }

    private static Piece piece(Fields fields, List<Integer> sheet) throws DataException {
        List<Integer> size = pair(fields, "size", 1, 4096);
        Map<String, Place> looks = new HashMap<>();
        Fields at = fields.object("at");
        for (String state : at.keys()) {
            List<Integer> place = pair(at, state, 0, 4096);
            if (place.get(0) + size.get(0) > sheet.get(0) || place.get(1) + size.get(1) > sheet.get(1)) {
                throw new DataException("'" + at.path(state) + "' is outside of the sheet");
            }
            looks.put(state, new Place(place.get(0), place.get(1)));
        }
        if (!looks.containsKey(NORMAL)) {
            throw new DataException("'" + at.path(NORMAL) + "' is missing");
        }
        Stretch stretch = Stretch.NONE;
        List<Integer> border = List.of(0, 0, 0, 0);
        if (fields.has("stretch")) {
            Fields how = fields.object("stretch");
            stretch = how.constant("type", null, Stretch.class);
            if (how.has("border")) {
                border = how.integers("border", 0, 4096);
            }
            if (border.size() != 4 || border.get(0) + border.get(2) >= size.get(0) || border.get(1) + border.get(3) >= size.get(1)) {
                throw new DataException("'" + how.path("border") + "' must have 4 numbers and leave a middle to repeat");
            }
        }
        return new Piece(size.get(0), size.get(1), Map.copyOf(looks), stretch, border, fields.constant("fill", Fill.NONE, Fill.class));
    }

    public Optional<Piece> piece(String name) {
        return Optional.ofNullable(pieces.get(name));
    }

    static void checkFormat(Fields fields) throws DataException {
        int format = fields.integer("format", 0, 0, Integer.MAX_VALUE);
        if (format != FORMAT) {
            throw new DataException("it is in the format " + format + ", and this jAPI reads the format " + FORMAT);
        }
    }

    static List<Integer> pair(Fields fields, String name, int min, int max) throws DataException {
        List<Integer> pair = fields.integers(name, min, max);
        if (pair.size() != 2) {
            throw new DataException("'" + fields.path(name) + "' must have 2 numbers");
        }
        return pair;
    }
}
