package io.github.minecraftwithai.japi.client.gui;

import io.github.minecraftwithai.japi.api.NodeResult;
import io.github.minecraftwithai.japi.api.NodeView;
import io.github.minecraftwithai.japi.api.Nodes;
import io.github.minecraftwithai.japi.api.Progression;
import io.github.minecraftwithai.japi.api.client.FillScreenEvent;
import io.github.minecraftwithai.japi.api.client.Look;
import io.github.minecraftwithai.japi.client.ClientData;
import io.github.minecraftwithai.japi.client.gui.PowerBar.ShownCost;
import io.github.minecraftwithai.japi.data.Catalyst;
import io.github.minecraftwithai.japi.data.GuiScreen;
import io.github.minecraftwithai.japi.data.GuiScreen.Element;
import io.github.minecraftwithai.japi.data.GuiScreen.Rect;
import io.github.minecraftwithai.japi.data.Icon;
import io.github.minecraftwithai.japi.data.ItemList;
import io.github.minecraftwithai.japi.data.NodeDefinition;
import io.github.minecraftwithai.japi.data.PowerDefinition;
import io.github.minecraftwithai.japi.data.ReserveDefinition;
import io.github.minecraftwithai.japi.network.TreeActionMessage.Action;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.registries.ForgeRegistries;

/** The text of one node, made anew for each frame: what it is, what it takes, what is missing, and the button. */
final class NodeDetails {
    private static final Component UNKNOWN_NAME = Component.literal("???");
    /** Between a text and what comes after it. */
    private static final int EDGE = 6;
    /** How much a list of items may widen the panel. */
    private static final int MOST_WIDER = 70;

    private final GuiScreen screen;
    private final LocalPlayer player;
    private final NodeDefinition node;
    private final NodeView view;
    private final Map<String, Look> looks = new HashMap<>();
    /** What the button does. Null for no button. */
    private Action action;
    private Component actionName;
    private boolean possible;
    /** Why not, in red. */
    private final List<Component> reasons = new ArrayList<>();
    /** What learning would take. Null for nothing. */
    private ItemList catalyst;
    private boolean canPay = true;
    private Map<String, Rect> places = Map.of();

    /**
     * @param tree   the file of the tree, which may have the icon
     * @param change whether there is a button
     * @param answer what the server said of the last press, or null
     */
    NodeDetails(GuiScreen screen, GuiScreen tree, LocalPlayer player, NodeDefinition node, NodeView view, boolean change, Component answer) {
        this.screen = screen;
        this.player = player;
        this.node = node;
        this.view = view;
        for (Element element : screen.elements()) {
            looks.put(element.id(), new Look());
        }
        if (view.discovered()) {
            choose();
        } else {
            reasons.add(NodeResult.NOT_DISCOVERED.message());
        }
        if (answer != null && !reasons.contains(answer)) {
            reasons.add(answer);
        }
        boolean readOnly = !change && action != null;
        if (readOnly) {
            action = null;
        }
        fill(tree, readOnly);
        MinecraftForge.EVENT_BUS.post(new FillScreenEvent(screen.id(), node.id(), looks));
    }

    private Look look(String name) {
        return looks.computeIfAbsent(name, any -> new Look());
    }

    // What can be done

    private void choose() {
        if (view.learned() && !view.weak()) {
            chooseForLearned();
            return;
        }
        boolean free = player.getAbilities().instabuild;
        Optional<ItemList> whole = node.catalyst().flatMap(all -> all.affordable(player));
        Optional<ItemList> lesser = node.weak().flatMap(weak -> weak.catalyst().affordable(player));
        if (view.weak() && whole.isEmpty() && !free) {
            // It works as it is; the rest of the catalyst may come later.
            catalyst = node.catalyst().map(all -> all.ways().get(0)).orElse(null);
            canPay = false;
            chooseForLearned();
            return;
        }
        boolean weaker = !view.weak() && !free && whole.isEmpty() && lesser.isPresent();
        catalyst = weaker ? lesser.get() : whole.or(() -> node.catalyst().map(all -> all.ways().get(0))).orElse(null);
        canPay = free || node.catalyst().isEmpty() || whole.isPresent() || weaker;
        action = Action.LEARN;
        actionName = Component.translatable(view.weak() ? "japi.tree.complete" : weaker ? "japi.tree.learn_weak" : "japi.tree.learn");
        possible = Nodes.missing(player, node.id()).isEmpty();
        if (!view.learned()) {
            reasons.addAll(Nodes.missingNodes(player, node.id()));
        }
    }

    private void chooseForLearned() {
        if (view.prepared()) {
            action = Action.COLLECT;
            actionName = Component.translatable("japi.tree.collect");
            possible = true;
            return;
        }
        NodeResult result = Nodes.canPrepare(player, node.id());
        action = Action.PREPARE;
        actionName = Component.translatable("japi.tree.prepare");
        possible = result.done();
        // The level is already in red.
        if (!possible && result != NodeResult.LOW_LEVEL) {
            reasons.add(result.message());
        }
    }

    /** What the button asks for, if it can be pressed. */
    Optional<Action> action() {
        return possible ? Optional.ofNullable(action) : Optional.empty();
    }

    // What is shown

    private void fill(GuiScreen tree, boolean readOnly) {
        String state = NodeLooks.piece(view.state());
        look("details_title").state(state);
        look("details_node").state(state);
        look("details_icon").icon(NodeLooks.icon(node, view, tree));
        look("detail_name").text(view.discovered() ? node.name() : UNKNOWN_NAME);
        look("detail_level").text(red(Component.translatable("japi.tree.level", node.level()),
                Progression.activeLevel(player, node.mastery()) < node.level()));
        if (node.points() > 0) {
            look("detail_points").text(Component.translatable("japi.tree.points", node.points()));
        } else {
            look("detail_points").hide();
        }
        fillCosts();
        fillButton();
        if (catalyst != null) {
            fillCatalyst();
        }
        widen();
        // From here on, each thing that is not there takes its place away from the panel.
        int grown = fillText(readOnly);
        if (catalyst == null) {
            look("catalyst").hide();
            look("catalyst_name").hide();
            grown -= height("catalyst") + 2;
        }
        if (action == null) {
            look("learn").hide();
            grown -= height("learn") + 2;
        }
        look("details_body").grow(look("details_body").growX(), grown);
    }

    private void fillCosts() {
        List<ShownCost> costs = view.discovered() ? node.power().flatMap(ClientData.definitions()::power)
                .map((PowerDefinition power) -> PowerBar.costs(player, power)).orElse(List.of()) : List.of();
        if (costs.isEmpty()) {
            look("detail_cost").hide();
        } else {
            look("detail_cost").text(cost(costs.get(0)));
        }
        // By the name of the reserve, such as detail_heat.
        ClientData.definitions().reserves().stream().map(reserve -> reserve.id().getPath()).filter(name -> screen.element("detail_" + name).isPresent())
                .forEach(name -> costs.stream().filter(cost -> cost.reserve().id().getPath().equals(name)).findFirst()
                        .ifPresentOrElse(cost -> look("detail_" + name).text(cost(cost)), () -> look("detail_" + name).hide()));
    }

    private static Component cost(ShownCost cost) {
        return Component.translatable("japi.tree.cost", cost.amount(), cost.reserve().name());
    }

    private void fillButton() {
        if (action != null) {
            look("learn").state(possible ? "normal" : "disabled");
            look("learn_text").text(possible ? actionName : actionName.copy().withStyle(ChatFormatting.GRAY));
        }
    }

    /** Long names make the whole panel wider. */
    private void widen() {
        int wider = Math.max(0, Math.max(missingRoom("details_title", "detail_name", "detail_level"), missingRoom("details_body", "detail_points", "detail_cost")));
        for (ReserveDefinition reserve : ClientData.definitions().reserves()) {
            wider = Math.max(wider, missingRoom("details_body", "detail_points", "detail_" + reserve.id().getPath()));
        }
        Element name = screen.element("catalyst_name").orElse(null);
        if (name != null && catalyst != null) {
            int room = width("details_body") - name.atX() - EDGE;
            int wanted = Minecraft.getInstance().font.width(look("catalyst_name").text());
            wider = Math.max(wider, Math.min(MOST_WIDER, wanted - room));
            if (wanted > room + wider) {
                // The mouse over it shows all of it.
                look("catalyst_name").text(cut(look("catalyst_name").text(), room + wider));
            }
        }
        for (String piece : List.of("details_title", "details_body", "learn")) {
            look(piece).grow(wider, 0);
        }
    }

    /** How much a piece lacks to have a text at the left and another at the right. */
    private int missingRoom(String piece, String left, String right) {
        Element first = screen.element(left).orElse(null);
        Element last = screen.element(right).orElse(null);
        if (first == null || last == null || look(left).isHidden() || look(right).isHidden()
                || look(left).text() == null || look(right).text() == null) {
            return 0;
        }
        Font font = Minecraft.getInstance().font;
        return first.atX() + font.width(look(left).text()) + EDGE + font.width(look(right).text()) + Math.abs(last.atX()) - width(piece);
    }

    private int width(String element) {
        return screen.element(element).map(found -> found.size().width()).orElse(0);
    }

    private static Component cut(Component text, int width) {
        Font font = Minecraft.getInstance().font;
        String end = "...";
        return Component.literal(font.plainSubstrByWidth(text.getString(), width - font.width(end)) + end).withStyle(text.getStyle());
    }

    /** What the node does, and why it cannot be changed. @return how much taller it is than in the file */
    private int fillText(boolean readOnly) {
        Element text = screen.element("detail_text").orElse(null);
        if (text == null) {
            return 0;
        }
        List<Component> lines = new ArrayList<>();
        if (view.discovered() && I18n.exists(node.textKey())) {
            lines.add(Component.translatable(node.textKey()));
        }
        if (view.weak()) {
            lines.add(Component.translatable("japi.tree.weak").withStyle(ChatFormatting.GRAY));
        }
        reasons.forEach(reason -> lines.add(red(reason, true)));
        if (readOnly) {
            lines.add(Component.translatable("japi.tree.read_only").withStyle(ChatFormatting.GRAY));
        }
        int grown;
        if (lines.isEmpty()) {
            look("detail_text").hide();
            grown = -text.size().height() - 3;
        } else {
            MutableComponent all = Component.empty();
            for (int i = 0; i < lines.size(); i++) {
                all.append(i == 0 ? CommonComponents.EMPTY : CommonComponents.NEW_LINE).append(lines.get(i));
            }
            look("detail_text").text(all);
            grown = GuiPainter.textSize(all, text.wrap()).height() - text.size().height();
        }
        for (Element element : screen.elements()) {
            if (element.parent().equals(text.parent()) && element.anchor().isTop() && element.atY() > text.atY()) {
                look(element.id()).move(0, grown);
            }
        }
        return grown;
    }

    private void fillCatalyst() {
        ItemStack[] examples = catalyst.items().get(0).item().getItems();
        if (examples.length > 0) {
            look("catalyst").icon(new Icon(true, ForgeRegistries.ITEMS.getKey(examples[0].getItem())));
        }
        look("catalyst_name").text(red(describe(catalyst), !canPay));
    }

    private static Component describe(ItemList items) {
        return Component.literal(items.items().stream().map(item -> item.describe().getString()).collect(Collectors.joining(" + ")));
    }

    private static Component red(Component text, boolean red) {
        return red ? text.copy().withStyle(ChatFormatting.RED) : text;
    }

    private int height(String element) {
        return screen.element(element).map(found -> found.size().height()).orElse(0);
    }

    // On the screen

    /**
     * Puts it with its node over the one of the tree, but always whole.
     *
     * @param over   the node of the tree
     * @param inside what it should not leave, if it fits
     */
    void place(int width, int height, Rect over, Rect inside) {
        Map<String, Rect> still = GuiPainter.place(screen, width, height, looks);
        Rect all = bounds(still);
        Rect own = still.getOrDefault("details_node", all);
        Rect limits = all.width() <= inside.width() && all.height() <= inside.height() ? inside : new Rect(0, 0, width, height);
        int x = stay(all.x() + over.centerX() - own.centerX(), all.width(), limits.x(), limits.width()) - all.x();
        int y = stay(all.y() + over.centerY() - own.centerY(), all.height(), limits.y(), limits.height()) - all.y();
        screen.elements().stream().filter(element -> element.parent().isEmpty()).forEach(element -> look(element.id()).move(x, y));
        places = GuiPainter.place(screen, width, height, looks);
    }

    private static int stay(int at, int size, int from, int room) {
        return Math.max(from, Math.min(at, from + room - size));
    }

    private static Rect bounds(Map<String, Rect> places) {
        Rect title = places.get("details_title");
        Rect body = places.get("details_body");
        return title == null ? body == null ? new Rect(0, 0, 0, 0) : body : body == null ? title : title.with(body);
    }

    boolean contains(double x, double y) {
        return bounds(places).contains(x, y);
    }

    Optional<Rect> button() {
        return action == null ? Optional.empty() : Optional.ofNullable(places.get("learn"));
    }

    boolean isOnButton(double x, double y) {
        return button().filter(place -> place.contains(x, y)).isPresent();
    }

    void draw(GuiGraphics graphics, int mouseX, int mouseY) {
        if (possible && isOnButton(mouseX, mouseY)) {
            look("learn").state("hover");
        }
        GuiPainter.draw(graphics, screen, places, looks);
    }

    /** Every way of paying, for the mouse over the catalyst. */
    List<Component> tooltip(double x, double y) {
        Rect icon = places.get("catalyst");
        Rect name = places.get("catalyst_name");
        if (catalyst == null || icon == null || !(name == null ? icon : icon.with(name)).contains(x, y)) {
            return List.of();
        }
        List<Component> lines = new ArrayList<>();
        node.catalyst().ifPresent(all -> add(lines, "japi.tree.takes", all));
        if (!view.learned()) {
            node.weak().ifPresent(weak -> add(lines, "japi.tree.takes_weak", weak.catalyst()));
        }
        return lines;
    }

    private static void add(List<Component> lines, String title, Catalyst catalyst) {
        lines.add(Component.translatable(title));
        catalyst.ways().forEach(way -> lines.add(Component.literal("  ").append(describe(way)).withStyle(ChatFormatting.GRAY)));
    }
}
