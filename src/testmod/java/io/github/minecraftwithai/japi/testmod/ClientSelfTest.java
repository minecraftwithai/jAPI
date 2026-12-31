package io.github.minecraftwithai.japi.testmod;

import static io.github.minecraftwithai.japi.testmod.TestMod.*;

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
import io.github.minecraftwithai.japi.client.ClientData;
import io.github.minecraftwithai.japi.client.PowerKeys;
import io.github.minecraftwithai.japi.data.Definitions;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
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
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderArmEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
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
    private static final long PATIENCE = 90_000;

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

    private ClientSelfTest() {
    }

    static {
        Minecraft game = Minecraft.getInstance();
        step("the title screen", () -> { }, () -> game.screen instanceof TitleScreen && game.getOverlay() == null);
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
        step("leaving the paths", server(player -> {
            Progression.leave(player, MAGE);
            Progression.leave(player, SMITH);
        }), () -> Progression.paths(game.player).isEmpty() && view().storedLevel() == 18 && view().activeLevel() == 0);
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
