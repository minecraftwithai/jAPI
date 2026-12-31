package io.github.minecraftwithai.japi.client.gui;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.minecraftwithai.japi.api.MasteryView;
import io.github.minecraftwithai.japi.api.NodeView;
import io.github.minecraftwithai.japi.api.Nodes;
import io.github.minecraftwithai.japi.api.Progression;
import io.github.minecraftwithai.japi.api.client.FillScreenEvent;
import io.github.minecraftwithai.japi.api.client.Look;
import io.github.minecraftwithai.japi.client.ClientData;
import io.github.minecraftwithai.japi.client.PowerKeys;
import io.github.minecraftwithai.japi.client.gui.GuiFiles.Found;
import io.github.minecraftwithai.japi.client.gui.TreeLayout.Spot;
import io.github.minecraftwithai.japi.data.GuiScreen;
import io.github.minecraftwithai.japi.data.GuiScreen.Element;
import io.github.minecraftwithai.japi.data.GuiScreen.Rect;
import io.github.minecraftwithai.japi.data.GuiScreen.Type;
import io.github.minecraftwithai.japi.data.GuiSheet;
import io.github.minecraftwithai.japi.data.GuiSheet.Stretch;
import io.github.minecraftwithai.japi.data.NodeDefinition;
import io.github.minecraftwithai.japi.data.PathDefinition;
import io.github.minecraftwithai.japi.network.JapiNetwork;
import io.github.minecraftwithai.japi.network.TreeActionMessage;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraftforge.common.MinecraftForge;
import org.lwjgl.glfw.GLFW;

/**
 * The trees of a path, a tab for each mastery. The screen file says where everything is and jAPI fills it by the names:
 * {@code tab_1}, {@code title}, {@code background}. The nodes and the lines are not drawn from the file: a
 * {@code node_<name>} in it only says where that node goes.
 */
public final class TreeScreen extends Screen {
    private static final Pattern TAB = Pattern.compile("tab_([1-9][0-9]?)");
    private static final Pattern TAB_ICON = Pattern.compile("tab_([1-9][0-9]?)_icon");
    /** Around the nodes, when the tree is larger than its place. */
    private static final int MARGIN = 12;
    private static final int DARK = 0xff16161a;
    /** Each part of the screen over all of the one before, items included. */
    private static final int LAYER = 300;

    /** The parts of the file, from the back to the front. */
    private enum Part { TAB_BEHIND, TREE, FRONT, TAB_SELECTED }

    /** Everything as it is in this frame. */
    private record Frame(PathDefinition path, GuiScreen file, Map<String, Look> looks, Map<String, Rect> places,
                         Map<String, Part> parts, Found node, List<NodeView> nodes, Map<ResourceLocation, Rect> spots) {
    }

    private final boolean change;
    /** The path that the server opened to be changed; the others are to be read. */
    private final ResourceLocation opened;
    private ResourceLocation path;
    private ResourceLocation mastery;
    private ResourceLocation selected;
    private Component answer;
    private final TreeView view = new TreeView();
    private Frame frame;
    private NodeDetails details;
    private boolean pressed;
    private boolean replaced;
    private double dragged;

    /** @param change whether the server lets this path be changed from here */
    public TreeScreen(ResourceLocation path, boolean change) {
        super(Component.translatable("japi.tree.title"));
        this.path = path;
        this.opened = path;
        this.change = change;
    }

    /** What the server said of the last press. */
    public void answer(ResourceLocation node, Component why) {
        if (node.equals(selected)) {
            answer = why;
        }
    }

    public ResourceLocation mastery() {
        return mastery;
    }

    /** Null for none. */
    public ResourceLocation selected() {
        return selected;
    }

    /** Where a node is on the screen; empty before the first frame, and for one that is not in this tree. */
    public Optional<Rect> placeOf(ResourceLocation node) {
        return frame == null ? Optional.empty() : Optional.ofNullable(frame.spots().get(node)).map(view::onScreen);
    }

    /** Where an element of the file is. */
    public Optional<Rect> placeOf(String element) {
        return frame == null ? Optional.empty() : Optional.ofNullable(frame.places().get(element));
    }

    /** Where the button of the text of a node is, if it is there. */
    public Optional<Rect> detailsButton() {
        return details == null ? Optional.empty() : details.button();
    }

    private boolean canChange() {
        return change && path.equals(opened) || ClientData.definitions().path(path).filter(PathDefinition::treeAnywhere).isPresent();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** The server gave its place to another tree, which must not lose what lets it be changed. */
    public void replaced() {
        replaced = true;
    }

    @Override
    public void removed() {
        if (change && !replaced && minecraft != null && minecraft.getConnection() != null) {
            JapiNetwork.sendToServer(new TreeActionMessage(TreeActionMessage.Action.CLOSE, Optional.empty()));
        }
    }

    // Each frame

    /** @return false if there is nothing to show: the player left the path, or the files changed */
    private boolean prepare() {
        frame = null;
        PathDefinition found = ClientData.definitions().path(path).orElse(null);
        GuiScreen file = found == null ? null : GuiFiles.screenOr(found.tree(), "tree").orElse(null);
        if (minecraft == null || minecraft.player == null || file == null || !Progression.isIn(minecraft.player, path)) {
            return false;
        }
        if (mastery == null || !found.masteries().contains(mastery)) {
            mastery = found.masteries().get(0);
        }
        Map<String, Look> looks = new HashMap<>();
        Map<String, Part> parts = new HashMap<>();
        for (Element element : file.elements()) {
            Look look = new Look();
            looks.put(element.id(), look);
            parts.put(element.id(), part(found, element, parts, look));
            fill(look, element);
        }
        MinecraftForge.EVENT_BUS.post(new FillScreenEvent(file.id(), mastery, looks));
        Map<String, Rect> places = GuiPainter.place(file, width, height, looks);
        Rect window = places.getOrDefault("background", new Rect(0, 0, width, height));
        // The node of the same sheet as the background, or the plain one.
        Found piece = file.element("background").flatMap(Element::sheet).flatMap(sheet -> GuiFiles.piece(sheet, "node"))
                .or(() -> GuiFiles.plain("node")).orElse(null);
        if (piece == null) {
            return false;
        }
        List<NodeView> nodes = Nodes.tree(minecraft.player, mastery);
        frame = new Frame(found, file, looks, places, parts, piece, nodes, spots(file, places, window, piece, nodes));
        if (selected != null && nodes.stream().noneMatch(node -> node.id().equals(selected))) {
            select(null);
        }
        return true;
    }

    private Part part(PathDefinition path, Element element, Map<String, Part> parts, Look look) {
        Part parent = element.parent().map(parts::get).orElse(Part.FRONT);
        if (parent != Part.FRONT) {
            Matcher icon = TAB_ICON.matcher(element.id());
            ResourceLocation tab = icon.matches() ? numbered(path, icon.group(1))
                    : element.parent().map(tabOf -> masteryOf(path, tabOf)).orElse(null);
            if (tab != null && parent != Part.TREE) {
                ClientData.definitions().mastery(tab).orElseThrow().icon().ifPresent(look::icon);
            }
            return parent;
        }
        if (element.id().startsWith("tab_")) {
            ResourceLocation tab = masteryOf(path, element.id());
            if (tab == null) {
                look.hide();
            }
            look.state(mastery.equals(tab) ? "selected" : GuiSheet.NORMAL);
            return mastery.equals(tab) ? Part.TAB_SELECTED : Part.TAB_BEHIND;
        }
        return element.type() == Type.LINE || element.id().equals("background") || element.id().startsWith("node_") && !element.id().equals("node_points")
                ? Part.TREE : Part.FRONT;
    }

    /** {@code tab_2}, or {@code tab_magic}, or {@code tab_mastery_magic}. Null for one of no mastery of this path. */
    private static ResourceLocation masteryOf(PathDefinition path, String tab) {
        Matcher number = TAB.matcher(tab);
        if (number.matches()) {
            return numbered(path, number.group(1));
        }
        return path.masteries().stream().filter(mastery -> tab.equals("tab_" + mastery.getPath())
                || tab.equals("tab_mastery_" + mastery.getPath())).findFirst().orElse(null);
    }

    private static ResourceLocation numbered(PathDefinition path, String number) {
        int index = Integer.parseInt(number) - 1;
        return index < path.masteries().size() ? path.masteries().get(index) : null;
    }

    private void fill(Look look, Element element) {
        MasteryView now = masteryView();
        switch (element.id()) {
            case "title" -> look.text(ClientData.definitions().mastery(mastery).orElseThrow().name());
            case "level" -> look.text(Component.translatable("japi.tree.level", now.activeLevel()));
            case "node_points" -> look.text(Component.translatable("japi.tree.points", Nodes.points(minecraft.player, mastery).left()));
            case "experience_bar" -> look.value(now.needed() > 0 ? now.experience() / now.needed() : 1);
            default -> { }
        }
    }

    private MasteryView masteryView() {
        return Progression.mastery(minecraft.player, mastery).orElseThrow();
    }

    /** Where each node is in the tree: from the corner of the background, before it was dragged. */
    private Map<ResourceLocation, Rect> spots(GuiScreen file, Map<String, Rect> places, Rect window, Found piece, List<NodeView> nodes) {
        int across = piece.piece().width();
        int down = piece.piece().height();
        Map<ResourceLocation, Spot> written = new HashMap<>();
        for (NodeView node : nodes) {
            Rect place = places.get("node_" + node.id().getPath());
            if (place != null) {
                written.put(node.id(), new Spot(place.x() - window.x(), place.y() - window.y()));
            }
        }
        Map<ResourceLocation, Rect> spots = new HashMap<>();
        TreeLayout.of(nodes.stream().map(node -> definition(node.id())).toList(), written, across * 2, down + 6)
                .forEach((id, spot) -> spots.put(id, new Rect(spot.x(), spot.y(), across, down)));
        Rect all = spots.values().stream().reduce(Rect::with)
                .map(some -> new Rect(some.x() - MARGIN, some.y() - MARGIN, some.width() + 2 * MARGIN, some.height() + 2 * MARGIN))
                .orElse(new Rect(0, 0, 1, 1));
        // A tree drawn by hand stays where it was drawn.
        view.set(window, written.isEmpty() ? all : all.with(new Rect(0, 0, window.width(), window.height())));
        return spots;
    }

    private static NodeDefinition definition(ResourceLocation node) {
        return ClientData.definitions().node(node).orElseThrow();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (!prepare()) {
            onClose();
            return;
        }
        prepareDetails();
        renderBackground(graphics);
        PoseStack pose = graphics.pose();
        pose.pushPose();
        drawPart(graphics, Part.TAB_BEHIND);
        pose.translate(0, 0, LAYER);
        drawTree(graphics);
        pose.translate(0, 0, LAYER);
        drawPart(graphics, Part.FRONT);
        pose.translate(0, 0, LAYER);
        drawPart(graphics, Part.TAB_SELECTED);
        pose.translate(0, 0, LAYER);
        if (details != null) {
            details.draw(graphics, mouseX, mouseY);
        }
        pose.translate(0, 0, LAYER);
        graphics.renderComponentTooltip(font, tooltip(mouseX, mouseY), mouseX, mouseY);
        pose.popPose();
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void prepareDetails() {
        details = null;
        if (selected == null) {
            return;
        }
        NodeView node = frame.nodes().stream().filter(one -> one.id().equals(selected)).findFirst().orElseThrow();
        GuiFiles.screenOr(frame.path().treeDetails(), "tree_details").ifPresent(file -> {
            details = new NodeDetails(file, frame.file(), minecraft.player, definition(selected), node, canChange(), answer);
            details.place(width, height, view.onScreen(frame.spots().get(selected)), frame.places().getOrDefault("window", view.window()));
        });
    }

    private void drawPart(GuiGraphics graphics, Part part) {
        GuiPainter.draw(graphics, frame.file(), frame.places(), frame.looks(), element -> frame.parts().get(element.id()) == part);
    }

    private void drawTree(GuiGraphics graphics) {
        Rect window = view.window();
        graphics.enableScissor(window.x(), window.y(), window.x() + window.width(), window.y() + window.height());
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(window.x(), window.y(), 0);
        pose.scale(view.zoom(), view.zoom(), 1);
        pose.translate(-view.x(), -view.y(), 0);
        drawBackground(graphics);
        drawLines(graphics);
        for (NodeView node : frame.nodes()) {
            Rect at = frame.spots().get(node.id());
            GuiPainter.piece(graphics, frame.node(), NodeLooks.piece(node.state()), at);
            Rect icon = new Rect(at.x() + (at.width() - 16) / 2, at.y() + (at.height() - 16) / 2, 16, 16);
            GuiPainter.icon(graphics, NodeLooks.icon(definition(node.id()), node, frame.file()), icon, node.state() == NodeView.State.SEALED);
        }
        pose.popPose();
        graphics.disableScissor();
    }

    /** One that repeats goes with the tree, and has no end. */
    private void drawBackground(GuiGraphics graphics) {
        Element background = frame.file().element("background").orElse(null);
        Found found = background == null ? null : background.sheet().flatMap(sheet -> GuiFiles.piece(sheet, background.piece())).orElse(null);
        if (found == null) {
            return;
        }
        int left = (int) Math.floor(view.x());
        int top = (int) Math.floor(view.y());
        int wide = (int) Math.ceil(view.window().width() / view.zoom());
        int tall = (int) Math.ceil(view.window().height() / view.zoom());
        if (found.piece().stretch() == Stretch.TILE) {
            int x = Math.floorMod(left, found.piece().width());
            int y = Math.floorMod(top, found.piece().height());
            GuiPainter.piece(graphics, found, background.state(), new Rect(left - x, top - y, wide + x + 1, tall + y + 1));
        } else {
            GuiPainter.piece(graphics, found, background.state(), new Rect(left, top, wide + 1, tall + 1));
        }
    }

    /** From each node to those it asks for, as in the advancements of the game: dark ones under the ones with color. */
    private void drawLines(GuiGraphics graphics) {
        int dark = frame.file().elements().stream().filter(element -> element.type() == Type.LINE && element.thickness() > 1)
                .map(Element::color).findFirst().orElse(DARK);
        List<NodeView> nodes = new ArrayList<>(frame.nodes());
        // The brightest go last: they may share a part of the way.
        nodes.sort(Comparator.comparing(NodeView::state));
        for (boolean under : new boolean[] {true, false}) {
            for (NodeView node : nodes) {
                Rect to = frame.spots().get(node.id());
                for (ResourceLocation before : definition(node.id()).before()) {
                    Rect from = frame.spots().get(before);
                    if (from != null) {
                        line(graphics, from, to, under ? 1 : 0, under ? dark : NodeLooks.color(node.state()));
                    }
                }
            }
        }
    }

    private static void line(GuiGraphics graphics, Rect from, Rect to, int thick, int color) {
        int startX = from.centerX();
        int endX = to.centerX();
        // Half of the way between the two nodes, and not between their middles, which is the same for nodes of one size.
        int turn = Math.floorDiv(startX + endX, 2);
        int startY = from.centerY();
        int endY = to.centerY();
        fill(graphics, startX, startY, turn, startY, thick, color);
        fill(graphics, turn, startY, turn, endY, thick, color);
        fill(graphics, turn, endY, endX, endY, thick, color);
    }

    private static void fill(GuiGraphics graphics, int x1, int y1, int x2, int y2, int thick, int color) {
        graphics.fill(Math.min(x1, x2) - thick, Math.min(y1, y2) - thick, Math.max(x1, x2) + 1 + thick, Math.max(y1, y2) + 1 + thick, color);
    }

    private List<Component> tooltip(double x, double y) {
        if (details != null && details.contains(x, y)) {
            return details.tooltip(x, y);
        }
        ResourceLocation tab = tabAt(x, y);
        if (tab != null) {
            return List.of(ClientData.definitions().mastery(tab).orElseThrow().name());
        }
        if (isOver("level", x, y)) {
            MasteryView now = masteryView();
            return List.of(now.needed() > 0 ? Component.translatable("japi.tree.experience", (int) now.experience(), (int) now.needed())
                    : Component.translatable("japi.tree.highest"));
        }
        if (isOver("node_points", x, y) || isOver("point", x, y)) {
            Nodes.Budget points = Nodes.points(minecraft.player, mastery);
            Nodes.Budget slots = Nodes.slots(minecraft.player, path);
            List<Component> lines = new ArrayList<>(List.of(Component.translatable("japi.tree.points_used", points.used(), points.total())));
            if (slots.total() != Integer.MAX_VALUE) {
                lines.add(Component.translatable("japi.tree.slots_used", slots.used(), slots.total()));
            }
            return lines;
        }
        NodeView node = nodeAt(x, y);
        if (node == null) {
            return List.of();
        }
        return List.of(node.discovered() ? definition(node.id()).name() : Component.literal("???"),
                Component.translatable("japi.tree.state." + NodeLooks.piece(node.state())).withStyle(style -> style.withColor(NodeLooks.color(node.state()) & 0xffffff)));
    }

    // The mouse and the keys

    private boolean isOver(String element, double x, double y) {
        return frame.places().containsKey(element) && !frame.looks().get(element).isHidden() && frame.places().get(element).contains(x, y);
    }

    private ResourceLocation tabAt(double x, double y) {
        return frame.file().elements().stream().filter(element -> element.id().startsWith("tab_") && isOver(element.id(), x, y))
                .map(element -> masteryOf(frame.path(), element.id())).filter(Objects::nonNull).findFirst().orElse(null);
    }

    private NodeView nodeAt(double x, double y) {
        if (!view.window().contains(x, y)) {
            return null;
        }
        return frame.nodes().stream().filter(node -> frame.spots().get(node.id()).contains(view.treeX(x), view.treeY(y))).findFirst().orElse(null);
    }

    private void select(ResourceLocation node) {
        selected = node;
        answer = null;
        details = null;
    }

    private void showMastery(ResourceLocation next) {
        if (!next.equals(mastery)) {
            mastery = next;
            select(null);
            view.reset();
        }
    }

    private void click() {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (frame == null || button != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return super.mouseClicked(x, y, button);
        }
        if (details != null && details.contains(x, y)) {
            if (details.isOnButton(x, y)) {
                details.action().ifPresent(action -> {
                    click();
                    answer = null;
                    JapiNetwork.sendToServer(new TreeActionMessage(action, Optional.of(selected)));
                });
            }
            return true;
        }
        ResourceLocation tab = tabAt(x, y);
        if (tab != null) {
            click();
            showMastery(tab);
            return true;
        }
        pressed = view.window().contains(x, y);
        dragged = 0;
        return pressed;
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double movedX, double movedY) {
        if (!pressed || button != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return false;
        }
        dragged += Math.abs(movedX) + Math.abs(movedY);
        view.drag(movedX, movedY);
        return true;
    }

    /** A click is only one if the tree was not dragged with it. */
    @Override
    public boolean mouseReleased(double x, double y, int button) {
        if (!pressed || button != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return false;
        }
        pressed = false;
        if (dragged < 3 && frame != null) {
            NodeView node = nodeAt(x, y);
            if (node != null) {
                click();
            }
            select(node == null ? null : node.id());
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double steps) {
        if (!view.window().contains(x, y) || details != null && details.contains(x, y)) {
            return false;
        }
        view.zoom((int) Math.signum(steps), x, y);
        return true;
    }

    /** The key that opened it closes it; the one of the paths shows the tree of the next one, and Tab the next mastery. */
    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (PowerKeys.TREE.matches(key, scanCode)) {
            onClose();
            return true;
        }
        if (frame != null && PowerKeys.PATH.matches(key, scanCode)) {
            path = next(ClientData.player().progress().activePaths(ClientData.definitions()).stream().map(PathDefinition::id).toList(), path);
            mastery = null;
            select(null);
            view.reset();
            return true;
        }
        if (frame != null && key == GLFW.GLFW_KEY_TAB) {
            showMastery(next(frame.path().masteries(), mastery));
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    private static ResourceLocation next(List<ResourceLocation> all, ResourceLocation now) {
        return all.get((all.indexOf(now) + 1) % all.size());
    }
}
