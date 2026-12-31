package io.github.minecraftwithai.japi.data;

import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;

/**
 * {@code assets/<mod>/gui_screens/<name>.json}: where each element of a screen is. The drawing tools write it. What
 * fills the elements, by their names, is code.
 *
 * @param elements in the order they are drawn; a parent comes before what is inside it
 */
public record GuiScreen(ResourceLocation id, List<Element> elements) {
    public enum Type { PIECE, BAR, TEXT, GROUP, ICON, LINE, SLOTS }

    /** Which point of the parent the place is counted from: the same point of the element goes there. */
    public enum Anchor {
        TOP_LEFT(0, 0), TOP(1, 0), TOP_RIGHT(2, 0), LEFT(0, 1), CENTER(1, 1), RIGHT(2, 1), BOTTOM_LEFT(0, 2), BOTTOM(1, 2),
        BOTTOM_RIGHT(2, 2);

        final int across;
        final int down;

        Anchor(int across, int down) {
            this.across = across;
            this.down = down;
        }

        /** Whether what is above it pushes it down. */
        public boolean isTop() {
            return down == 0;
        }
    }

    public record Rect(int x, int y, int width, int height) {
        public int centerX() {
            return x + width / 2;
        }

        public int centerY() {
            return y + height / 2;
        }

        public boolean contains(double pointX, double pointY) {
            return pointX >= x && pointX < x + width && pointY >= y && pointY < y + height;
        }

        /** The smallest one with both inside. */
        public Rect with(Rect other) {
            int left = Math.min(x, other.x);
            int top = Math.min(y, other.y);
            return new Rect(left, top, Math.max(x + width, other.x + other.width) - left, Math.max(y + height, other.y + other.height) - top);
        }
    }

    public record Size(int width, int height) {
    }

    /**
     * @param parent empty for one measured from the window
     * @param sheet  with {@code piece}, for a piece or a bar
     * @param value  of a bar, from 0 to 1
     * @param text   the example in the file, for who has nothing else to write
     * @param wrap   how wide a text may be before it goes on in another line; 0 for one line
     * @param thickness of a line
     */
    public record Element(String id, Type type, Optional<String> parent, Anchor anchor, int atX, int atY, Size size,
                          Optional<ResourceLocation> sheet, String piece, String state, double value, String text,
                          int color, boolean shadow, int wrap, int thickness) {
    }

    public static GuiScreen read(ResourceLocation id, JsonElement json) throws DataException {
        Fields fields = Fields.of(json, "");
        GuiSheet.checkFormat(fields);
        List<Element> elements = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (Fields one : fields.objects("elements")) {
            Element element = element(id, one);
            if (!seen.add(element.id())) {
                throw new DataException("two elements are called '" + element.id() + "'");
            }
            if (element.parent().filter(parent -> !seen.contains(parent)).isPresent()) {
                throw new DataException("the element '" + element.id() + "' comes before its parent, or the parent does not exist");
            }
            elements.add(element);
        }
        return new GuiScreen(id, List.copyOf(elements));
    }

    private static Element element(ResourceLocation screen, Fields fields) throws DataException {
        Type type = fields.constant("type", null, Type.class);
        List<Integer> at = fields.has("at") ? GuiSheet.pair(fields, "at", -10_000, 10_000) : List.of(0, 0);
        Optional<ResourceLocation> sheet = Optional.empty();
        String piece = "";
        if (type == Type.PIECE || type == Type.BAR) {
            String[] names = fields.text("piece", "").split("/");
            if (names.length != 2 || ResourceLocation.tryBuild(screen.getNamespace(), names[0]) == null) {
                throw new DataException("'" + fields.path("piece") + "' must be such as \"sheet/piece\"");
            }
            sheet = Optional.of(ResourceLocation.fromNamespaceAndPath(screen.getNamespace(), names[0]));
            piece = names[1];
        }
        return new Element(fields.text("id", null), type,
                fields.has("parent") ? Optional.of(fields.text("parent", null)) : Optional.empty(),
                fields.constant("anchor", Anchor.TOP_LEFT, Anchor.class), at.get(0), at.get(1),
                new Size(fields.integer("width", 0, 0, 10_000), fields.integer("height", 0, 0, 10_000)), sheet, piece,
                fields.text("state", GuiSheet.NORMAL), fields.number("value", 1, 0, 1), fields.text("text", ""),
                fields.has("color") ? Fields.color(fields.get("color"), fields.path("color")) : 0xffffffff, fields.bool("shadow", true),
                fields.integer("wrap", 0, 0, 10_000), fields.integer("thickness", 1, 1, 100));
    }

    public Optional<Element> element(String name) {
        return elements.stream().filter(element -> element.id().equals(name)).findFirst();
    }

    /**
     * Where every element goes in a window of this size.
     *
     * @param sizes the size of an element now, which may not be the one of the file: a longer text
     * @param moves how far an element is from where the file puts it, with all that is inside it
     */
    public Map<String, Rect> place(int width, int height, Function<Element, Size> sizes, Function<Element, Size> moves) {
        Rect window = new Rect(0, 0, width, height);
        Map<String, Rect> places = new HashMap<>();
        for (Element element : elements) {
            Rect parent = element.parent().map(places::get).orElse(window);
            Size size = sizes.apply(element);
            Size move = moves.apply(element);
            places.put(element.id(), new Rect(
                    parent.x() + Math.floorDiv((parent.width() - size.width()) * element.anchor().across, 2) + element.atX() + move.width(),
                    parent.y() + Math.floorDiv((parent.height() - size.height()) * element.anchor().down, 2) + element.atY() + move.height(),
                    size.width(), size.height()));
        }
        return places;
    }
}
