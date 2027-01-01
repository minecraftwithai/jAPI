package io.github.minecraftwithai.japi.testmod;

import static io.github.minecraftwithai.japi.testmod.TestMod.*;
import static io.github.minecraftwithai.japi.testmod.TestPlayers.learned;
import static io.github.minecraftwithai.japi.testmod.TestPlayers.run;

import com.mojang.logging.LogUtils;
import io.github.minecraftwithai.japi.api.Combat;
import io.github.minecraftwithai.japi.api.Cooldowns;
import io.github.minecraftwithai.japi.api.MasteryView;
import io.github.minecraftwithai.japi.api.Modifiers;
import io.github.minecraftwithai.japi.api.NodeView;
import io.github.minecraftwithai.japi.api.Nodes;
import io.github.minecraftwithai.japi.api.Powers;
import io.github.minecraftwithai.japi.api.Progression;
import io.github.minecraftwithai.japi.api.ReserveView;
import io.github.minecraftwithai.japi.api.Reserves;
import io.github.minecraftwithai.japi.api.Stat;
import io.github.minecraftwithai.japi.api.Trees;
import io.github.minecraftwithai.japi.client.ClientData;
import io.github.minecraftwithai.japi.client.PowerKeys;
import io.github.minecraftwithai.japi.client.effect.EffectPlayer;
import io.github.minecraftwithai.japi.client.gui.TreeScreen;
import io.github.minecraftwithai.japi.data.Definitions;
import io.github.minecraftwithai.japi.data.GuiScreen.Rect;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderArmEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;

/**
 * Plays by itself in a real client, to see that it hears everything the server decides: {@code runClientSelfTest}.
 * The log ends with SELF TEST PASSED or SELF TEST FAILED.
 */
@Mod.EventBusSubscriber(modid = ID, value = Dist.CLIENT)
final class ClientSelfTest {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final boolean ON = Boolean.getBoolean("japi.selftest");
    private static final String WORLD = "japi_selftest_" + System.currentTimeMillis();
    private static final List<ResourceLocation> ORDER = List.of(BREWS, SPELLS, SHAPES);
    private static final long PATIENCE = 45_000;
    /** Fewer than in a burst of the file. */
    private static final int SPARKS = 8;

    private record Step(String name, Runnable action, BooleanSupplier done) {
    }

    private static final Deque<Step> STEPS = new ArrayDeque<>();
    /** How many frames until each one is taken. */
    private static final Map<String, Integer> PICTURES = new HashMap<>();
    private static int armsDrawn;
    private static Step current;
    private static long started;
    private static LocalPlayer before;
    private static Definitions oldDefinitions;
    private static Screen oldScreen;
    private static int oldParticles;

    private ClientSelfTest() {
    }

    static {
        Minecraft game = Minecraft.getInstance();
        // Whoever is at the computer may be in another window.
        step("the title screen", () -> game.options.pauseOnLostFocus = false, () -> game.screen instanceof TitleScreen && game.getOverlay() == null);
        step("a new world, with the data and no path", ClientSelfTest::createWorld,
                () -> playing() && ClientData.definitions().paths().size() == 2 && Progression.paths(game.player).isEmpty());
        step("entering a path", server(player -> Progression.enter(player, MAGE, ORDER)),
                () -> Progression.isIn(game.player, MAGE) && Progression.order(game.player, MAGE).equals(ORDER));
        step("experience", server(player -> Progression.giveExperience(player, SPELLS, CAST)),
                () -> view().experience() == 10 && view().needed() == 100);
        step("levels", server(player -> Progression.setLevel(player, SPELLS, 18)),
                () -> view().equals(new MasteryView(SPELLS, 1, 18, 14, 14, 0, 0)));
        step("a node that can be learned", () -> { }, () -> node(LEVITATE).state() == NodeView.State.OPEN
                && node(FIREBALL).state() == NodeView.State.SEALED && node(FORBIDDEN).state() == NodeView.State.HIDDEN
                && Nodes.missing(game.player, FIREBALL).size() == 2);
        step("the catalyst in the inventory", server(player -> player.getInventory().add(new ItemStack(Items.FEATHER))),
                () -> Nodes.missing(game.player, LEVITATE).isEmpty());
        step("learning takes it", server(player -> Nodes.learn(player, LEVITATE)), () -> node(LEVITATE).state() == NodeView.State.LEARNED
                && game.player.getInventory().countItem(Items.FEATHER) == 0);
        step("preparing", server(player -> Nodes.prepare(player, LEVITATE)), () -> Nodes.works(game.player, LEVITATE)
                && Nodes.points(game.player, SPELLS).equals(new Nodes.Budget(14, 1)) && Nodes.slots(game.player, MAGE).equals(new Nodes.Budget(2, 1)));
        step("mana goes down", server(player -> Reserves.use(player, MANA, 100)), () -> near(mana().value(), 70, 3) && mana().max() == 170);
        step("mana comes back", () -> { }, () -> near(mana().value(), 76, 2));
        step("a cooldown counts by itself", server(player -> Cooldowns.start(player, FIREBALL, 60, List.of())),
                () -> Cooldowns.left(game.player, FIREBALL) > 0 && Cooldowns.part(game.player, FIREBALL) < 0.5);
        step("and ends", () -> { }, () -> Cooldowns.ready(game.player, FIREBALL));
        step("a fight", server(Combat::fight), () -> Combat.isFighting(game.player));
        step("the fight ends", () -> { }, () -> !Combat.isFighting(game.player));
        step("a bar only with its item", () -> { }, () -> !Powers.hasFocus(game.player, MAGE)
                && Powers.shownPath(game.player).isEmpty()
                && Powers.bar(game.player, MAGE).equals(List.of(Optional.of(LEVITATE), Optional.empty())));
        step("the item in the other hand", server(player -> {
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.STICK));
            Nodes.give(player, SMOKE);
            Nodes.prepare(player, SMOKE);
        }), () -> Powers.hasFocus(game.player, MAGE) && Nodes.works(game.player, SMOKE));
        step("the key turns a power on", () -> press(PowerKeys.USE), () -> Powers.isOn(game.player, LEVITATE)
                && game.player.hasEffect(MobEffects.GLOWING));
        step("letting it go changes nothing", () -> letGo(PowerKeys.USE), after(10, () -> Powers.isOn(game.player, LEVITATE)));
        step("a picture of the bar", () -> picture("bar"), after(5, () -> true));
        step("another press turns it off", () -> press(PowerKeys.USE), () -> !Powers.isOn(game.player, LEVITATE)
                && !Cooldowns.ready(game.player, LEVITATE));
        step("the next power", () -> {
            letGo(PowerKeys.USE);
            press(PowerKeys.NEXT);
            letGo(PowerKeys.NEXT);
        }, () -> Powers.selected(game.player, MAGE).equals(Optional.of(SMOKE)));
        step("holding the key keeps it on", () -> press(PowerKeys.USE), after(30, () -> Powers.isOn(game.player, SMOKE)));
        step("letting it go ends it", () -> letGo(PowerKeys.USE), () -> !Powers.isOn(game.player, SMOKE));
        step("the key opens the tree, to read", () -> {
            press(PowerKeys.TREE);
            letGo(PowerKeys.TREE);
        }, () -> game.screen instanceof TreeScreen tree && SPELLS.equals(tree.mastery()) && tree.placeOf(FIREBALL).isPresent());
        step("a picture of the tree", () -> picture("tree"), after(5, () -> true));
        step("a click shows what a node is", () -> clickNode(LEVITATE), after(5, () -> LEVITATE.equals(tree().selected())));
        step("a picture of a node to read", () -> picture("tree_read"), after(5, () -> true));
        step("nothing can be changed there", ClientSelfTest::clickButton, after(20, () -> Nodes.works(game.player, LEVITATE)));
        step("the server opens it to change", () -> {
            oldScreen = game.screen;
            server(player -> {
                player.getInventory().add(new ItemStack(Items.BLAZE_POWDER, 2));
                Trees.openToChange(player, MAGE, who -> true);
            }).run();
        }, () -> game.screen != oldScreen && game.screen instanceof TreeScreen tree && tree.placeOf(FIREBALL).isPresent()
                && game.player.getInventory().countItem(Items.BLAZE_POWDER) == 2);
        step("a node with something missing", () -> clickNode(FIREBALL), after(5, () -> FIREBALL.equals(tree().selected())));
        step("a picture of what is missing", () -> picture("tree_missing"), after(5, () -> true));
        step("its button does nothing", ClientSelfTest::clickButton, after(20, () -> !learned(game.player, FIREBALL)));
        step("the rest of the catalyst", server(player -> player.getInventory().add(new ItemStack(Items.PAPER))),
                after(3, () -> Nodes.missing(game.player, FIREBALL).isEmpty()));
        step("a picture of the button", () -> picture("tree_learn"), after(5, () -> true));
        step("the button learns it", ClientSelfTest::clickButton, () -> learned(game.player, FIREBALL));
        step("a picture with the bar full", () -> picture("tree_full"), after(5, () -> true));
        step("collecting another one", () -> {
            // Out of the text of the first node, which may be over the other.
            tree().keyPressed(GLFW.GLFW_KEY_TAB, 0, 0);
            tree().keyPressed(GLFW.GLFW_KEY_TAB, 0, 0);
            tree().keyPressed(GLFW.GLFW_KEY_TAB, 0, 0);
        }, after(5, () -> SPELLS.equals(tree().mastery()) && tree().selected() == null));
        step("the node to collect", () -> clickNode(LEVITATE), after(5, () -> LEVITATE.equals(tree().selected())));
        step("the button collects it", ClientSelfTest::clickButton, () -> !Nodes.works(game.player, LEVITATE));
        step("the button changes", () -> { }, after(3, () -> true));
        step("and prepares it again", ClientSelfTest::clickButton, () -> Nodes.works(game.player, LEVITATE));
        step("only once a day", ClientSelfTest::clickButton, after(20, () -> Nodes.works(game.player, LEVITATE)));
        step("a picture of the answer", () -> picture("tree_answer"), after(5, () -> true));
        step("dragging and coming closer", () -> {
            tree().keyPressed(GLFW.GLFW_KEY_TAB, 0, 0);
            tree().keyPressed(GLFW.GLFW_KEY_TAB, 0, 0);
            tree().keyPressed(GLFW.GLFW_KEY_TAB, 0, 0);
        }, after(5, () -> tree().selected() == null));
        step("the wheel", () -> {
            Rect node = tree().placeOf(FIREBALL).orElseThrow();
            tree().mouseScrolled(node.centerX(), node.centerY(), 1);
        }, after(5, () -> tree().placeOf(FIREBALL).orElseThrow().width() == 52));
        step("a picture of it closer", () -> picture("tree_closer"), after(5, () -> true));
        step("a click on another tab", () -> {
            Rect tab = tree().placeOf("tab_2").orElseThrow();
            game.screen.mouseClicked(tab.centerX(), tab.y() + 6, GLFW.GLFW_MOUSE_BUTTON_LEFT);
        }, after(5, () -> BREWS.equals(tree().mastery())));
        step("a picture of the other tab", () -> picture("tree_tab"), after(5, () -> true));
        step("the key closes it", () -> tree().keyPressed(PowerKeys.TREE.getKey().getValue(), 0, 0), () -> game.screen == null);
        step("an effect in a place", () -> sparks("~ ~1 ~"),
                () -> particles() >= oldParticles + SPARKS);
        step("an effect while a power is on", () -> {
            game.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            server(player -> {
                Cooldowns.clearAll(player);
                Powers.use(player, LEVITATE);
            }).run();
        }, after(60, () -> EffectPlayer.isOn(game.player, id("halo"))));
        step("a picture of the effect", () -> picture("effect_halo"), after(5, () -> true));
        step("it ends with the power", server(player -> Powers.stop(player, LEVITATE)), () -> !EffectPlayer.isOn(game.player, id("halo")));
        step("its particles go away", () -> { }, after(30, () -> true));
        step("the burst again", () -> sparks("~ ~1.2 ~"),
                () -> particles() >= oldParticles + SPARKS);
        step("a picture of the burst", () -> picture("effect_sparks"), after(5, () -> true));
        step("the camera again", () -> game.options.setCameraType(CameraType.FIRST_PERSON), () -> true);
        step("the smith, with the screen of its mod", server(player -> {
            Progression.enter(player, SMITH);
            Progression.setLevel(player, FORGE, 3);
            for (ResourceLocation node : List.of(TEMPER, BELLOWS)) {
                Nodes.learn(player, node);
                Nodes.prepare(player, node);
            }
            Reserves.use(player, HEAT, 60);
            Cooldowns.start(player, BELLOWS, 200, Set.of());
        }), () -> Powers.bar(game.player, SMITH).size() == 2);
        step("the key shows the other path", () -> {
            press(PowerKeys.PATH);
            letGo(PowerKeys.PATH);
        }, () -> Powers.shownPath(game.player).equals(Optional.of(SMITH)));
        step("a picture of the smith", () -> {
            press(PowerKeys.USE);
            picture("smith");
        }, after(5, () -> true));
        step("with no stick, the smith is what is left", server(player -> {
            Powers.showPath(player, MAGE);
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        }), () -> !Powers.hasFocus(game.player, MAGE) && Powers.shownPath(game.player).equals(Optional.of(SMITH)));
        step("the stick again", server(player -> {
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.STICK));
            Powers.showPath(player, SMITH);
        }), () -> Powers.hasFocus(game.player, MAGE) && Powers.shownPath(game.player).equals(Optional.of(SMITH)));
        step("back to the mage", () -> {
            letGo(PowerKeys.USE);
            press(PowerKeys.PATH);
            letGo(PowerKeys.PATH);
        }, () -> Powers.shownPath(game.player).equals(Optional.of(MAGE)));
        step("a modifier from the hand", server(player -> player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BLAZE_ROD))),
                () -> Modifiers.of(game.player).apply(Stat.COST, 10, FIRE) == 8);
        step("the arm that holds it", () -> armsDrawn = 0, () -> armsDrawn > 0);
        step("a picture of the arm", () -> picture("arm"), after(20, () -> true));
        step("another item hides the arm", server(player -> player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.FEATHER))),
                after(20, () -> {
                    boolean hidden = armsDrawn == 0;
                    armsDrawn = 0;
                    return hidden;
                }));
        step("a reload", () -> {
            oldDefinitions = ClientData.definitions();
            server(player -> player.server.reloadResources(player.server.getPackRepository().getSelectedIds())).run();
        }, () -> ClientData.definitions() != oldDefinitions && view().activeLevel() == 14);
        step("death", () -> {
            before = game.player;
            server(ServerPlayer::kill).run();
        }, () -> {
            if (game.player != null && game.player.isDeadOrDying()) {
                game.player.respawn();
            }
            return playing() && game.player != before && !game.player.isDeadOrDying() && view().activeLevel() == 14;
        });
        walksIn("a new world");
        step("another dimension", server(player -> player.teleportTo(player.server.getLevel(Level.END), 0, 80, 0, 0, 0)),
                () -> playing() && game.level.dimension() == Level.END && view().activeLevel() == 14);
        step("leaving the world forgets it", () -> {
            game.level.disconnect();
            game.clearLevel(new TitleScreen());
        }, () -> game.level == null && ClientData.definitions().paths().isEmpty());
        step("coming back finds it saved", () -> game.createWorldOpenFlows().loadLevel(new TitleScreen(), WORLD),
                () -> playing() && Progression.order(game.player, MAGE).equals(ORDER) && view().storedLevel() == 18
                        && Reserves.get(game.player, MANA).isPresent() && Nodes.works(game.player, LEVITATE)
                        && Powers.selected(game.player, MAGE).equals(Optional.of(SMOKE)));
        walksIn("an old world");
        step("leaving the paths", server(player -> {
            Progression.leave(player, MAGE);
            Progression.leave(player, SMITH);
        }), () -> Progression.paths(game.player).isEmpty() && view().storedLevel() == 18 && view().activeLevel() == 0);
    }

    /** To the biome of the test, in the land that the game makes: each time to another place. */
    private static void walksIn(String world) {
        ResourceKey<Biome> hills = ResourceKey.create(Registries.BIOME, id("glass_hills"));
        int far = world.contains("new") ? 0 : 4000;
        step("the biome of the mod in " + world, server(player -> {
            ServerLevel level = player.server.overworld();
            BlockPos place = level.findClosestBiome3d(biome -> biome.is(hills), new BlockPos(far, 70, far), 6400, 32, 64).getFirst();
            level.getChunk(place);
            int height = level.getHeight(Heightmap.Types.MOTION_BLOCKING, place.getX(), place.getZ());
            player.teleportTo(level, place.getX() + 0.5, height, place.getZ() + 0.5, 0, 10);
        }), after(60, () -> playing() && Minecraft.getInstance().level.getBiome(Minecraft.getInstance().player.blockPosition()).is(hills)));
        step("a picture of it in " + world, () -> picture("biome_" + world.replace(' ', '_')), after(5, () -> true));
    }

    @SubscribeEvent
    static void onTick(TickEvent.ClientTickEvent event) {
        if (!ON || event.phase != TickEvent.Phase.END) {
            return;
        }
        if (current == null) {
            current = STEPS.poll();
            if (current == null) {
                end("PASSED");
                return;
            }
            started = System.currentTimeMillis();
            current.action.run();
        } else if (current.done.getAsBoolean()) {
            LOGGER.info("SELF TEST ok: {}", current.name);
            current = null;
        } else if (System.currentTimeMillis() - started > PATIENCE) {
            end("FAILED at: " + current.name + " (screen " + Minecraft.getInstance().screen + ")");
        }
    }

    private static void end(String result) {
        LOGGER.info("SELF TEST {}", result);
        current = new Step("the end", () -> { }, () -> false);
        started = Long.MAX_VALUE;
        Minecraft.getInstance().stop();
    }

    private static void step(String name, Runnable action, BooleanSupplier done) {
        STEPS.add(new Step(name, action, done));
    }

    private static TreeScreen tree() {
        return (TreeScreen) Objects.requireNonNull(Minecraft.getInstance().screen);
    }

    private static void clickNode(ResourceLocation node) {
        click(tree().placeOf(node).orElseThrow());
    }

    private static void clickButton() {
        tree().detailsButton().ifPresent(ClientSelfTest::click);
    }

    private static void click(Rect place) {
        tree().mouseClicked(place.centerX(), place.centerY(), GLFW.GLFW_MOUSE_BUTTON_LEFT);
        tree().mouseReleased(place.centerX(), place.centerY(), GLFW.GLFW_MOUSE_BUTTON_LEFT);
    }

    private static void sparks(String where) {
        oldParticles = particles();
        server(player -> run(player, "execute at @p positioned " + where + " run japi effect japi_test:sparks")).run();
    }

    /** Those of the game too: a few of them come and go by themselves. */
    private static int particles() {
        return Integer.parseInt(Minecraft.getInstance().particleEngine.countParticles());
    }

    private static boolean playing() {
        Minecraft game = Minecraft.getInstance();
        return game.player != null && game.level != null && game.getSingleplayerServer() != null
                && !game.getSingleplayerServer().getPlayerList().getPlayers().isEmpty();
    }

    private static MasteryView view() {
        return Progression.mastery(Minecraft.getInstance().player, SPELLS).orElseThrow();
    }

    private static NodeView node(ResourceLocation id) {
        return Nodes.get(Minecraft.getInstance().player, id).orElseThrow();
    }

    private static void press(KeyMapping key) {
        KeyMapping.set(key.getKey(), true);
        KeyMapping.click(key.getKey());
    }

    private static void letGo(KeyMapping key) {
        KeyMapping.set(key.getKey(), false);
    }

    /** True for so many ticks in a row. */
    private static BooleanSupplier after(int ticks, BooleanSupplier done) {
        int[] passed = {0};
        return () -> {
            passed[0] = done.getAsBoolean() ? passed[0] + 1 : 0;
            return passed[0] >= ticks;
        };
    }

    /** In {@code screenshots}, for someone to look at. */
    private static void picture(String name) {
        Minecraft game = Minecraft.getInstance();
        PICTURES.put(name, 3);
        game.gui.getChat().clearMessages(true);
        game.getTutorial().setStep(TutorialSteps.NONE);
        game.getToasts().clear();
    }

    @SubscribeEvent
    static void onFrame(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            Minecraft game = Minecraft.getInstance();
            PICTURES.replaceAll((name, frames) -> frames - 1);
            PICTURES.entrySet().removeIf(picture -> {
                if (picture.getValue() == 0) {
                    Screenshot.grab(game.gameDirectory, picture.getKey() + ".png", game.getMainRenderTarget(), text -> { });
                }
                return picture.getValue() <= 0;
            });
        }
    }

    @SubscribeEvent
    static void onArm(RenderArmEvent event) {
        armsDrawn++;
    }

    private static ReserveView mana() {
        return Reserves.get(Minecraft.getInstance().player, MANA).orElseThrow();
    }

    private static boolean near(double number, double expected, double distance) {
        return Math.abs(number - expected) <= distance;
    }

    private static Runnable server(Consumer<ServerPlayer> action) {
        return () -> {
            var server = Minecraft.getInstance().getSingleplayerServer();
            server.execute(() -> action.accept(server.getPlayerList().getPlayers().get(0)));
        };
    }

    private static void createWorld() {
        Minecraft.getInstance().createWorldOpenFlows().createFreshLevel(WORLD,
                new LevelSettings(WORLD, GameType.SURVIVAL, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
                new WorldOptions(1, false, false), WorldPresets::createNormalWorldDimensions);
    }
}
