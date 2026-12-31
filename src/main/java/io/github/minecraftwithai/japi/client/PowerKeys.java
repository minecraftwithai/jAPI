package io.github.minecraftwithai.japi.client;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.minecraftwithai.japi.api.Powers;
import io.github.minecraftwithai.japi.client.gui.TreeScreen;
import io.github.minecraftwithai.japi.data.PathDefinition;
import io.github.minecraftwithai.japi.network.BarMessage;
import io.github.minecraftwithai.japi.network.BarMessage.Action;
import io.github.minecraftwithai.japi.network.JapiNetwork;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

/** The keys of the bar, in the controls of the game. They only ask: the server decides. */
public final class PowerKeys {
    public static final KeyMapping USE = key("use", GLFW.GLFW_KEY_R);
    public static final KeyMapping PREVIOUS = key("previous", GLFW.GLFW_KEY_UP);
    public static final KeyMapping NEXT = key("next", GLFW.GLFW_KEY_DOWN);
    public static final KeyMapping PATH = key("path", GLFW.GLFW_KEY_RIGHT);
    public static final KeyMapping TREE = key("tree", GLFW.GLFW_KEY_K);
    /** One for each place of the bar, for who wants it. */
    public static final List<KeyMapping> SLOTS = new ArrayList<>();
    /** What each key that is down began. */
    private static final Map<KeyMapping, ResourceLocation> HELD = new HashMap<>();

    static {
        for (int slot = 1; slot <= 9; slot++) {
            SLOTS.add(key("slot_" + slot, InputConstants.UNKNOWN.getValue()));
        }
    }

    private PowerKeys() {
    }

    private static KeyMapping key(String name, int code) {
        return new KeyMapping("key.japi." + name, KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, code, "key.categories.japi");
    }

    static List<KeyMapping> all() {
        List<KeyMapping> all = new ArrayList<>(List.of(USE, PREVIOUS, NEXT, PATH, TREE));
        all.addAll(SLOTS);
        return all;
    }

    static void forget() {
        HELD.clear();
    }

    static void tick(LocalPlayer player) {
        // A screen that opens lets every key go.
        HELD.entrySet().removeIf(held -> {
            if (held.getKey().isDown()) {
                return false;
            }
            JapiNetwork.sendToServer(new BarMessage(Action.RELEASE, held.getValue(), 0));
            return true;
        });
        if (pressed(TREE)) {
            openTree(player);
        }
        ResourceLocation path = Powers.shownPath(player).orElse(null);
        if (path == null) {
            all().forEach(PowerKeys::pressed);
            return;
        }
        if (pressed(PATH)) {
            showNext(player, path);
            return;
        }
        if (pressed(PREVIOUS)) {
            select(player, path, -1);
        }
        if (pressed(NEXT)) {
            select(player, path, 1);
        }
        use(USE, Powers.selected(player, path));
        List<Optional<ResourceLocation>> bar = Powers.bar(player, path);
        for (int slot = 0; slot < SLOTS.size(); slot++) {
            use(SLOTS.get(slot), slot < bar.size() ? bar.get(slot) : Optional.empty());
        }
    }

    /** The tree needs nothing in the hand: only what is done with it may be of a place. */
    private static void openTree(LocalPlayer player) {
        ClientData.player().bars().shown(ClientData.definitions(), path -> true).ifPresentOrElse(
                path -> Minecraft.getInstance().setScreen(new TreeScreen(path.id(), path.treeAnywhere())),
                () -> player.displayClientMessage(Component.translatable("japi.tree.no_path"), true));
    }

    private static void use(KeyMapping key, Optional<ResourceLocation> node) {
        if (pressed(key) && node.isPresent()) {
            HELD.put(key, node.get());
            JapiNetwork.sendToServer(new BarMessage(Action.PRESS, node.get(), 0));
        }
    }

    /** To the next place that has a power, around the ends. */
    private static void select(LocalPlayer player, ResourceLocation path, int step) {
        List<Optional<ResourceLocation>> bar = Powers.bar(player, path);
        OptionalInt selected = Powers.selectedSlot(player, path);
        if (selected.isEmpty()) {
            return;
        }
        int slot = selected.getAsInt();
        do {
            slot = Math.floorMod(slot + step, bar.size());
        } while (bar.get(slot).isEmpty());
        // Shown at once; the server hears it and does not answer.
        ClientData.player().bars().select(ClientData.definitions(), ClientData.definitions().path(path).orElseThrow(), slot);
        JapiNetwork.sendToServer(new BarMessage(Action.SELECT, path, slot));
    }

    /** To the next path that can be used with what is in the hand. */
    private static void showNext(LocalPlayer player, ResourceLocation path) {
        List<ResourceLocation> paths = ClientData.player().progress().activePaths(ClientData.definitions()).stream()
                .map(PathDefinition::id).filter(one -> Powers.hasFocus(player, one)).toList();
        ResourceLocation next = paths.get((paths.indexOf(path) + 1) % paths.size());
        if (!next.equals(path)) {
            ClientData.player().bars().show(ClientData.definitions(), next);
            JapiNetwork.sendToServer(new BarMessage(Action.SHOW, next, 0));
        }
    }

    /** However many times it was pressed in the tick. */
    private static boolean pressed(KeyMapping key) {
        boolean pressed = false;
        while (key.consumeClick()) {
            pressed = true;
        }
        return pressed;
    }
}
