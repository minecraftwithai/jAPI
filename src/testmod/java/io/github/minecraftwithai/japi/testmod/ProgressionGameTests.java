package io.github.minecraftwithai.japi.testmod;

import static io.github.minecraftwithai.japi.testmod.TestMod.*;

import com.mojang.authlib.GameProfile;
import io.github.minecraftwithai.japi.api.ExperienceResult;
import io.github.minecraftwithai.japi.api.PathResult;
import io.github.minecraftwithai.japi.api.Progression;
import io.github.minecraftwithai.japi.api.event.MasteryLevelEvent;
import io.github.minecraftwithai.japi.api.event.PathEvent;
import io.github.minecraftwithai.japi.data.DefinitionLoader;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** What only a running server can tell: files, events, deaths, the saved player and the command. */
@GameTestHolder(ID)
@PrefixGameTestTemplate(false)
public final class ProgressionGameTests {
    private ProgressionGameTests() {
    }

    @GameTest(template = "empty")
    public static void goodFilesLoadAndBadOnesAreLeftOut(GameTestHelper helper) {
        equal(helper, 2, DefinitionLoader.current().paths().size(), "paths");
        equal(helper, 4, DefinitionLoader.current().masteries().size(), "masteries");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void eventsTellWhatHappened(GameTestHelper helper) {
        ServerPlayer player = join(helper);
        List<String> heard = new ArrayList<>();
        Consumer<PathEvent.Entered> entered = event -> hear(event.getEntity(), player, heard, "entered " + event.path());
        Consumer<PathEvent.Left> left = event -> hear(event.getEntity(), player, heard, "left " + event.path());
        Consumer<PathEvent.Reordered> reordered = event -> hear(event.getEntity(), player, heard, "first " + event.newOrder().get(0));
        Consumer<MasteryLevelEvent> level = event -> hear(event.getEntity(), player, heard,
                event.mastery() + " " + event.oldLevel() + "-" + event.newLevel());
        MinecraftForge.EVENT_BUS.addListener(entered);
        MinecraftForge.EVENT_BUS.addListener(left);
        MinecraftForge.EVENT_BUS.addListener(reordered);
        MinecraftForge.EVENT_BUS.addListener(level);
        try {
            Progression.enter(player, SMITH);
            Progression.giveExperience(player, FORGE, HAMMER, 135);
            Progression.giveExperience(player, FORGE, HAMMER, 1);
            Progression.leave(player, SMITH);
            Progression.leave(player, SMITH);
            Progression.enter(player, MAGE);
            Progression.reorder(player, MAGE, List.of(BREWS, SPELLS, SHAPES));
            Progression.reorder(player, MAGE, List.of(BREWS, SPELLS, SHAPES));
        } finally {
            List.of(entered, left, reordered, level).forEach(MinecraftForge.EVENT_BUS::unregister);
        }
        equal(helper, List.of("entered " + SMITH, FORGE + " 0-2", "left " + SMITH, "entered " + MAGE, "first " + BREWS), heard, "events");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aModCanRefuseAPath(GameTestHelper helper) {
        ServerPlayer player = join(helper);
        Consumer<PathEvent.Entering> refuse = event -> event.setCanceled(event.getEntity() == player);
        MinecraftForge.EVENT_BUS.addListener(refuse);
        try {
            equal(helper, PathResult.CANCELED, Progression.enter(player, SMITH), "result");
        } finally {
            MinecraftForge.EVENT_BUS.unregister(refuse);
        }
        equal(helper, false, Progression.isIn(player, SMITH), "in the path");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theAmountComesFromTheFileAndTires(GameTestHelper helper) {
        ServerPlayer player = join(helper);
        equal(helper, ExperienceResult.Reason.NOT_IN_PATH, Progression.giveExperience(player, SPELLS, CAST).reason(), "before entering");
        Progression.enter(player, MAGE);
        equal(helper, 10.0, Progression.giveExperience(player, SPELLS, CAST).given(), "first");
        equal(helper, 8.0, Progression.giveExperience(player, SPELLS, CAST).given(), "second");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aBonusLevelIsGivenOnce(GameTestHelper helper) {
        ServerPlayer player = join(helper);
        Progression.enter(player, MAGE);
        equal(helper, true, Progression.raiseLevel(player, SPELLS, 2), "first time");
        equal(helper, false, Progression.raiseLevel(player, SPELLS, 2), "again");
        equal(helper, true, Progression.raiseLevel(player, SHAPES, 15), "over the cap");
        equal(helper, 7, Progression.mastery(player, SHAPES).orElseThrow().storedLevel(), "stops at the cap");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void deathAndTheEndKeepTheProgress(GameTestHelper helper) {
        ServerPlayer player = trained(helper);
        for (boolean fromTheEnd : new boolean[] {false, true}) {
            ServerPlayer next = player.server.getPlayerList().respawn(player, fromTheEnd);
            equal(helper, false, next == player, "the same player");
            checkTrained(helper, next);
            player = next;
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theFileOfThePlayerKeepsTheProgress(GameTestHelper helper) {
        ServerPlayer player = trained(helper);
        CompoundTag file = player.saveWithoutId(new CompoundTag());
        ServerPlayer loaded = join(helper);
        loaded.load(file);
        checkTrained(helper, loaded);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theCommandChangesThePlayer(GameTestHelper helper) {
        ServerPlayer player = join(helper);
        String who = player.getGameProfile().getName();
        equal(helper, 1, run(player, "japi enter " + who + " japi_test:mage japi_test:shapes japi_test:spells japi_test:brews"), "enter");
        equal(helper, List.of(SHAPES, SPELLS, BREWS), Progression.order(player, MAGE), "order");
        equal(helper, 0, run(player, "japi enter " + who + " japi_test:mage"), "enter again");
        equal(helper, 1, run(player, "japi level " + who + " japi_test:brews 12"), "level");
        equal(helper, 7, Progression.activeLevel(player, BREWS), "active level in the third position");
        equal(helper, 1, run(player, "japi order " + who + " japi_test:mage japi_test:brews japi_test:spells japi_test:shapes"), "order");
        equal(helper, 12, Progression.activeLevel(player, BREWS), "active level in the first position");
        equal(helper, 30, run(player, "japi xp " + who + " japi_test:spells 30 japi_test:cast"), "xp");
        equal(helper, 1, run(player, "japi info " + who), "info");
        equal(helper, 1, run(player, "japi leave " + who + " japi_test:mage"), "leave");
        equal(helper, 0, run(player, "japi xp " + who + " japi_test:spells 30"), "xp out of the path");
        helper.succeed();
    }

    /** A player that came in as any other. The one of the game has no channel, and Forge cannot send it anything. */
    private static ServerPlayer join(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        UUID id = UUID.randomUUID();
        ServerPlayer player = new ServerPlayer(level.getServer(), level, new GameProfile(id, "t" + id.toString().substring(0, 8)));
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player);
        return player;
    }

    private static int run(ServerPlayer player, String command) {
        return player.server.getCommands().performPrefixedCommand(player.server.createCommandSourceStack(), command);
    }

    private static ServerPlayer trained(GameTestHelper helper) {
        ServerPlayer player = join(helper);
        Progression.enter(player, MAGE, List.of(SHAPES, BREWS, SPELLS));
        Progression.setLevel(player, SHAPES, 11);
        Progression.giveExperience(player, SHAPES, CAST, 42);
        checkTrained(helper, player);
        return player;
    }

    private static void checkTrained(GameTestHelper helper, ServerPlayer player) {
        equal(helper, List.of(SHAPES, BREWS, SPELLS), Progression.order(player, MAGE), "order");
        equal(helper, 11, Progression.activeLevel(player, SHAPES), "level");
        equal(helper, 42.0, Progression.mastery(player, SHAPES).orElseThrow().experience(), "experience");
    }

    private static void hear(ServerPlayer who, ServerPlayer expected, List<String> heard, String what) {
        if (who == expected) {
            heard.add(what);
        }
    }

    private static void equal(GameTestHelper helper, Object expected, Object actual, String what) {
        helper.assertTrue(expected.equals(actual), what + ": expected " + expected + ", got " + actual);
    }
}
