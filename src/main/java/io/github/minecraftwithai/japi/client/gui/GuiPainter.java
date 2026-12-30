package io.github.minecraftwithai.japi.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import io.github.minecraftwithai.japi.api.client.Look;
import io.github.minecraftwithai.japi.client.gui.GuiFiles.Found;
import io.github.minecraftwithai.japi.data.GuiScreen;
import io.github.minecraftwithai.japi.data.GuiScreen.Element;
import io.github.minecraftwithai.japi.data.GuiScreen.Rect;
import io.github.minecraftwithai.japi.data.GuiScreen.Size;
import io.github.minecraftwithai.japi.data.GuiScreen.Type;
import io.github.minecraftwithai.japi.data.GuiSheet;
import io.github.minecraftwithai.japi.data.GuiSheet.Fill;
import io.github.minecraftwithai.japi.data.GuiSheet.Piece;
import io.github.minecraftwithai.japi.data.GuiSheet.Place;
import io.github.minecraftwithai.japi.data.GuiSheet.Stretch;
import io.github.minecraftwithai.japi.data.Icon;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

/** Draws the pieces of a sheet and the screens made of them, the same way as the preview of the drawing tools. */
public final class GuiPainter {
    private static final Look AS_IN_THE_FILE = new Look();
    private static final Size STILL = new Size(0, 0);

    private GuiPainter() {
    }

    /** Where everything goes, with these looks. */
    public static Map<String, Rect> place(GuiScreen screen, int width, int height, Map<String, Look> looks) {
        Map<String, Size> sizes = sizes(screen, looks);
        return screen.place(width, height, element -> sizes.get(element.id()), element -> {
            Look look = looks.get(element.id());
            return look == null ? STILL : new Size(look.moveX(), look.moveY());
        });
    }

    /** What the look says, with the new size of each text. A plate grows or shrinks by the same as its text. */
    private static Map<String, Size> sizes(GuiScreen screen, Map<String, Look> looks) {
        Map<String, Size> sizes = new HashMap<>();
        for (Element element : screen.elements()) {
            Look look = looks.getOrDefault(element.id(), AS_IN_THE_FILE);
            Size size = element.size();
            if (element.type() == Type.TEXT && look.text() != null) {
                Size text = textSize(look.text(), element.wrap());
                element.parent().filter(parent -> parent.endsWith("_plate")).ifPresent(plate -> sizes.computeIfPresent(plate,
                        (name, old) -> new Size(Math.max(1, old.width() + text.width() - element.size().width()), old.height())));
                size = text;
            }
            sizes.put(element.id(), new Size(size.width() + look.growX(), size.height() + look.growY()));
        }
        return sizes;
    }

    /** As the drawing tools measure it: the last line has no space under it. */
    static Size textSize(Component text, int wrap) {
        Font font = Minecraft.getInstance().font;
        return wrap == 0 ? new Size(font.width(text), font.lineHeight - 1)
                : new Size(wrap, font.split(text, wrap).size() * font.lineHeight - 1);
    }

    public static void draw(GuiGraphics graphics, GuiScreen screen, Map<String, Rect> places, Map<String, Look> looks) {
        draw(graphics, screen, places, looks, element -> true);
    }

    /** @param which the elements to draw now, for a screen that has something in the middle of them */
    static void draw(GuiGraphics graphics, GuiScreen screen, Map<String, Rect> places, Map<String, Look> looks,
                     Predicate<Element> which) {
        Set<String> hidden = new HashSet<>();
        for (Element element : screen.elements()) {
            Look look = looks.getOrDefault(element.id(), AS_IN_THE_FILE);
            if (look.isHidden() || element.parent().filter(hidden::contains).isPresent()) {
                hidden.add(element.id());
            } else if (which.test(element)) {
                draw(graphics, element, places.get(element.id()), look);
            }
        }
    }

    private static void draw(GuiGraphics graphics, Element element, Rect at, Look look) {
        if (element.type() == Type.TEXT) {
            Component text = look.text() != null ? look.text() : Component.literal(element.text());
            Font font = Minecraft.getInstance().font;
            int y = at.y();
            for (FormattedCharSequence line : font.split(text, element.wrap() == 0 ? Integer.MAX_VALUE : element.wrap())) {
                graphics.drawString(font, line, at.x(), y, element.color(), element.shadow());
                y += font.lineHeight;
            }
        } else if (look.icon() != null) {
            icon(graphics, look.icon(), at, look.isDim());
        } else if (element.sheet().isPresent()) {
            GuiFiles.piece(element.sheet().get(), element.piece()).ifPresent(found -> {
                String state = look.stateOr(element.state());
                shade(look.isDim());
                if (element.type() == Type.BAR && found.piece().fill() != Fill.NONE) {
                    bar(graphics, found, state, at, look.valueOr(element.value()));
                } else {
                    piece(graphics, found, state, at);
                }
                shade(false);
            });
        }
    }

    static void icon(GuiGraphics graphics, Icon icon, Rect at, boolean dim) {
        shade(dim);
        if (icon.item()) {
            graphics.renderItem(new ItemStack(ForgeRegistries.ITEMS.getValue(icon.id())), at.x(), at.y());
        } else {
            int cut = icon.id().getPath().lastIndexOf('/');
            GuiFiles.piece(icon.id().withPath(path -> path.substring(0, cut)), icon.id().getPath().substring(cut + 1))
                    .ifPresent(found -> piece(graphics, found, GuiSheet.NORMAL, at));
        }
        shade(false);
    }

    static void shade(boolean dim) {
        float light = dim ? 0.35f : 1;
        RenderSystem.setShaderColor(light, light, light, 1);
    }

    /** The empty bar, and the full one over its part. */
    static void bar(GuiGraphics graphics, Found found, String state, Rect at, double value) {
        piece(graphics, found, state, at);
        Fill fill = found.piece().fill();
        int across = fill == Fill.LEFT || fill == Fill.RIGHT ? (int) Math.rint(value * at.width()) : at.width();
        int down = fill == Fill.UP || fill == Fill.DOWN ? (int) Math.rint(value * at.height()) : at.height();
        if (across > 0 && down > 0) {
            int x = fill == Fill.LEFT ? at.x() + at.width() - across : at.x();
            int y = fill == Fill.UP ? at.y() + at.height() - down : at.y();
            graphics.enableScissor(x, y, x + across, y + down);
            piece(graphics, found, GuiSheet.FULL, at);
            graphics.disableScissor();
        }
    }

    public static void piece(GuiGraphics graphics, Found found, String state, Rect at) {
        Piece piece = found.piece();
        Place look = piece.look(state);
        RenderSystem.enableBlend();
        if (piece.stretch() == Stretch.STRETCH) {
            graphics.blit(found.texture(), at.x(), at.y(), at.width(), at.height(), look.u(), look.v(), piece.width(),
                    piece.height(), found.sheet().width(), found.sheet().height());
            return;
        }
        boolean grows = piece.stretch() != Stretch.NONE;
        int width = grows ? at.width() : piece.width();
        int height = grows ? at.height() : piece.height();
        int left = piece.border().get(0);
        int right = piece.border().get(2);
        int top = piece.border().get(1);
        int bottom = piece.border().get(3);
        // From the corners to the middle, which repeats.
        for (int y = 0; y < height; ) {
            Part row = part(y, height, piece.height(), top, bottom);
            for (int x = 0; x < width; ) {
                Part column = part(x, width, piece.width(), left, right);
                graphics.blit(found.texture(), at.x() + x, at.y() + y, look.u() + column.from(), look.v() + row.from(),
                        column.length(), row.length(), found.sheet().width(), found.sheet().height());
                x += column.length();
            }
            y += row.length();
        }
    }

    /** A run of pixels of the piece. */
    record Part(int from, int length) {
    }

    /** What the piece shows from {@code at} on, in one direction, until something else begins. */
    static Part part(int at, int wanted, int size, int before, int after) {
        int end = wanted - after;
        if (at < before) {
            return new Part(at, Math.min(before, wanted) - at);
        }
        if (at >= end) {
            return new Part(at - wanted + size, wanted - at);
        }
        int middle = size - before - after;
        int into = (at - before) % middle;
        return new Part(before + into, Math.min(middle - into, end - at));
    }
}
