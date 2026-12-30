package io.github.minecraftwithai.japi.testmod;

import static io.github.minecraftwithai.japi.testmod.TestMod.*;

import com.mojang.logging.LogUtils;
import io.github.minecraftwithai.japi.api.MasteryView;
import io.github.minecraftwithai.japi.api.Progression;
import io.github.minecraftwithai.japi.client.ClientProgress;
import io.github.minecraftwithai.japi.data.Definitions;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.api.distmarker.Dist;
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
                () -> playing() && ClientProgress.definitions().paths().size() == 2 && Progression.paths(game.player).isEmpty());
        step("entering a path", server(player -> Progression.enter(player, MAGE, ORDER)),
                () -> Progression.isIn(game.player, MAGE) && Progression.order(game.player, MAGE).equals(ORDER));
        step("experience", server(player -> Progression.giveExperience(player, SPELLS, CAST)),
                () -> view().experience() == 10 && view().needed() == 100);
        step("levels", server(player -> Progression.setLevel(player, SPELLS, 18)),
                () -> view().equals(new MasteryView(SPELLS, 1, 18, 14, 14, 0, 0)));
        step("a reload", () -> {
            oldDefinitions = ClientProgress.definitions();
            server(player -> player.server.reloadResources(player.server.getPackRepository().getSelectedIds())).run();
        }, () -> ClientProgress.definitions() != oldDefinitions && view().activeLevel() == 14);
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
        }, () -> game.level == null && ClientProgress.definitions().paths().isEmpty());
        step("coming back finds it saved", () -> game.createWorldOpenFlows().loadLevel(new TitleScreen(), WORLD),
                () -> playing() && Progression.order(game.player, MAGE).equals(ORDER) && view().storedLevel() == 18);
        step("leaving the path", server(player -> Progression.leave(player, MAGE)),
                () -> Progression.paths(game.player).isEmpty() && view().storedLevel() == 18 && view().activeLevel() == 0);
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
