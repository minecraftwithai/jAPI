package io.github.minecraftwithai.japi.client.gui;

import io.github.minecraftwithai.japi.JapiMod;
import io.github.minecraftwithai.japi.api.Cooldowns;
import io.github.minecraftwithai.japi.api.CostContext;
import io.github.minecraftwithai.japi.api.Nodes;
import io.github.minecraftwithai.japi.api.Powers;
import io.github.minecraftwithai.japi.api.ReserveView;
import io.github.minecraftwithai.japi.api.Reserves;
import io.github.minecraftwithai.japi.api.client.FillScreenEvent;
import io.github.minecraftwithai.japi.api.client.Look;
import io.github.minecraftwithai.japi.client.ClientData;
import io.github.minecraftwithai.japi.data.Cost.ReserveCost;
import io.github.minecraftwithai.japi.api.CostPart;
import io.github.minecraftwithai.japi.data.Definitions;
import io.github.minecraftwithai.japi.data.GuiScreen;
import io.github.minecraftwithai.japi.data.GuiScreen.Element;
import io.github.minecraftwithai.japi.data.GuiScreen.Rect;
import io.github.minecraftwithai.japi.data.GuiSheet;
import io.github.minecraftwithai.japi.data.NodeDefinition;
import io.github.minecraftwithai.japi.data.PathDefinition;
import io.github.minecraftwithai.japi.data.PowerDefinition;
import io.github.minecraftwithai.japi.data.PowerDefinition.Cast;
import io.github.minecraftwithai.japi.data.Icon;
import io.github.minecraftwithai.japi.data.ReserveDefinition;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.common.MinecraftForge;

/**
 * The powers and the reserves of the path, over the game. It fills the elements of the screen file by their names:
 * {@code power_1}, {@code power_1_icon}, {@code reserve_1_bar} or, by the name of the reserve, {@code heat_bar}.
 */
public final class PowerBar {
    static final Icon UNKNOWN = new Icon(false, ResourceLocation.fromNamespaceAndPath(JapiMod.ID, "japi_gui/unknown"));
    private static final Pattern POWER = Pattern.compile("power_([1-9][0-9]?)(_icon|_cooldown|_on)?");
    private static final Pattern RESERVE = Pattern.compile("(.+)_(bar|text|name|plate)");
    private static final Pattern NUMBERED = Pattern.compile("reserve_[1-9][0-9]?");
    /** They stay beside the selected power. */
    private static final Set<String> BESIDE = Set.of("selector", "power_plate", "power_name", "cost_plate", "power_cost");

    private PowerBar() {
    }

    public static void render(ForgeGui gui, GuiGraphics graphics, float partialTick, int width, int height) {
        Minecraft game = Minecraft.getInstance();
        LocalPlayer player = game.player;
        if (player == null || game.options.hideGui || player.isSpectator()) {
            return;
        }
        Powers.shownPath(player).flatMap(ClientData.definitions()::path)
                .ifPresent(path -> GuiFiles.screenOr(path.bar(), "bar")
                        .ifPresent(screen -> draw(graphics, screen, player, path, width, height)));
    }

    private static void draw(GuiGraphics graphics, GuiScreen screen, LocalPlayer player, PathDefinition path, int width, int height) {
        List<Optional<ResourceLocation>> bar = Powers.bar(player, path.id());
        Map<String, Look> looks = looks(screen, player, path, bar);
        OptionalInt selected = Powers.selectedSlot(player, path.id());
        if (selected.isPresent()) {
            moveBeside(screen, GuiPainter.place(screen, width, height, looks), "power_" + (selected.getAsInt() + 1), looks);
        }
        MinecraftForge.EVENT_BUS.post(new FillScreenEvent(screen.id(), path.id(), looks));
        Map<String, Rect> places = GuiPainter.place(screen, width, height, looks);
        GuiPainter.draw(graphics, screen, places, looks);
        for (int slot = 0; slot < bar.size(); slot++) {
            String name = "power_" + (slot + 1);
            if (places.containsKey(name) && bar.get(slot).isPresent()) {
                complete(graphics, player, bar.get(slot).get(), name, places);
            }
        }
    }

    /** What the file does not have for a place, with the plain pieces: a power is never without its icon. */
    private static void complete(GuiGraphics graphics, LocalPlayer player, ResourceLocation node, String name, Map<String, Rect> places) {
        PowerDefinition power = power(node).orElseThrow();
        Rect place = places.get(name);
        Rect inside = new Rect(place.x() + (place.width() - 16) / 2, place.y() + (place.height() - 16) / 2, 16, 16);
        if (!places.containsKey(name + "_icon")) {
            GuiPainter.icon(graphics, power.icon().orElse(UNKNOWN), inside, !Nodes.works(player, node));
        }
        float left = Cooldowns.part(player, power.waits());
        if (left > 0 && !places.containsKey(name + "_cooldown")) {
            GuiFiles.plain("cooldown").ifPresent(found -> GuiPainter.bar(graphics, found, GuiSheet.NORMAL, inside, left));
        }
        if (Powers.isOn(player, node) && !places.containsKey(name + "_on")) {
            GuiFiles.plain("on").ifPresent(found -> GuiPainter.piece(graphics, found, GuiSheet.NORMAL, place));
        }
    }

    /** What jAPI knows of each element of the file. */
    static Map<String, Look> looks(GuiScreen screen, LocalPlayer player, PathDefinition path, List<Optional<ResourceLocation>> bar) {
        Map<String, ReserveView> reserves = reserves(player, path);
        Optional<ResourceLocation> selected = Powers.selected(player, path.id());
        Map<String, Look> looks = new HashMap<>();
        for (Element element : screen.elements()) {
            Look look = new Look();
            Matcher power = POWER.matcher(element.id());
            Matcher reserve = RESERVE.matcher(element.id());
            if (power.matches()) {
                int slot = Integer.parseInt(power.group(1)) - 1;
                if (slot >= bar.size()) {
                    look.hide();
                } else {
                    fillPower(look, player, bar.get(slot), power.group(2) == null ? "" : power.group(2));
                }
            } else if (BESIDE.contains(element.id())) {
                fillSelected(look, player, selected, element.id());
            } else if (reserve.matches() && reserves.containsKey(reserve.group(1))) {
                fillReserve(look, reserves.get(reserve.group(1)), reserve.group(2));
            } else if (reserve.matches() && NUMBERED.matcher(reserve.group(1)).matches()) {
                look.hide();
            }
            looks.put(element.id(), look);
        }
        return looks;
    }

    private static void fillPower(Look look, LocalPlayer player, Optional<ResourceLocation> node, String what) {
        PowerDefinition power = node.flatMap(PowerBar::power).orElse(null);
        if (power == null) {
            // The place itself stays: it is empty.
            if (!what.isEmpty()) {
                look.hide();
            }
            return;
        }
        boolean on = Powers.isOn(player, node.get());
        boolean works = Nodes.works(player, node.get());
        switch (what) {
            case "_icon" -> {
                look.icon(power.icon().orElse(UNKNOWN));
                if (!works) {
                    look.dim();
                }
            }
            case "_cooldown" -> {
                float left = Cooldowns.part(player, power.waits());
                if (left > 0) {
                    look.value(left);
                } else {
                    look.hide();
                }
            }
            case "_on" -> {
                if (!on) {
                    look.hide();
                }
            }
            default -> look.state(on ? "on" : works ? GuiSheet.NORMAL : "sealed");
        }
    }

    private static void fillSelected(Look look, LocalPlayer player, Optional<ResourceLocation> selected, String what) {
        NodeDefinition node = selected.flatMap(ClientData.definitions()::node).orElse(null);
        if (node == null) {
            look.hide();
            return;
        }
        if (what.equals("power_name")) {
            look.text(node.name());
        } else if (what.equals("cost_plate") || what.equals("power_cost")) {
            Component cost = cost(player, power(node.id()).orElseThrow()).orElse(null);
            if (cost == null) {
                look.hide();
            } else if (what.equals("power_cost")) {
                look.text(cost);
            }
        }
    }

    /** What the power takes from a reserve, with the modifiers of now. Items and health are in the text of the node. */
    private static Optional<Component> cost(LocalPlayer player, PowerDefinition power) {
        return costs(player, power).stream().findFirst().map(ShownCost::amount);
    }

    /** @param amount as it is written, such as 25 or 5/s */
    record ShownCost(ReserveDefinition reserve, Component amount) {
    }

    static List<ShownCost> costs(LocalPlayer player, PowerDefinition power) {
        CostContext context = new CostContext(power.id(), power.tags(), Map.of(), Optional.empty());
        List<ShownCost> costs = new ArrayList<>();
        for (CostPart part : power.cost().parts()) {
            if (part instanceof ReserveCost cost && cost.amount(player, context) > 0) {
                String amount = number(cost.amount(player, context));
                costs.add(new ShownCost(cost.reserve(), power.cast() == Cast.INSTANT ? Component.literal(amount)
                        : Component.translatable("japi.bar.per_second", amount)));
            }
        }
        return costs;
    }

    private static void fillReserve(Look look, ReserveView reserve, String what) {
        switch (what) {
            case "bar" -> look.value(reserve.max() > 0 ? reserve.value() / reserve.max() : 0);
            case "text" -> look.text(Component.literal(Integer.toString((int) reserve.value())));
            case "name" -> look.text(ClientData.definitions().reserve(reserve.id()).orElseThrow().name());
            default -> { }
        }
    }

    /** By number, in the order of their ids, and by name. A keyed reserve has no single number to show. */
    private static Map<String, ReserveView> reserves(LocalPlayer player, PathDefinition path) {
        Definitions definitions = ClientData.definitions();
        List<ReserveDefinition> own = definitions.reserves().stream()
                .filter(reserve -> reserve.path().equals(path.id()) && !reserve.keyed()).toList();
        Map<String, ReserveView> reserves = new HashMap<>();
        for (ReserveDefinition reserve : own) {
            int number = own.indexOf(reserve) + 1;
            Reserves.get(player, reserve.id()).ifPresent(view -> {
                reserves.put("reserve_" + number, view);
                reserves.put(reserve.id().getPath(), view);
            });
        }
        return reserves;
    }

    /** The file has the selector on some place: it goes to the selected one, and what is beside it goes the same way. */
    private static void moveBeside(GuiScreen screen, Map<String, Rect> places, String slot, Map<String, Look> looks) {
        Rect to = places.get(slot);
        Rect from = places.get("selector");
        if (from == null) {
            return;
        }
        if (to == null) {
            // More powers than the file has places: nothing to point at.
            looks.get("selector").hide();
            return;
        }
        Set<String> moved = new HashSet<>();
        for (Element element : screen.elements()) {
            // What is inside one that moved already moves with it.
            if (element.parent().filter(moved::contains).isPresent()) {
                moved.add(element.id());
            } else if (BESIDE.contains(element.id())) {
                looks.get(element.id()).move(to.centerX() - from.centerX(), to.centerY() - from.centerY());
                moved.add(element.id());
            }
        }
    }

    private static Optional<PowerDefinition> power(ResourceLocation node) {
        return ClientData.definitions().node(node).flatMap(NodeDefinition::power).flatMap(ClientData.definitions()::power);
    }

    private static String number(double value) {
        double rounded = Math.round(value * 10) / 10.0;
        return rounded == Math.rint(rounded) ? Long.toString((long) rounded) : Double.toString(rounded);
    }
}
