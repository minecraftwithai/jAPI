package io.github.minecraftwithai.japi.testmod;

import static io.github.minecraftwithai.japi.testmod.TestMod.*;
import static io.github.minecraftwithai.japi.testmod.TestPlayers.*;

import io.github.minecraftwithai.japi.api.NodeResult;
import io.github.minecraftwithai.japi.api.NodeView;
import io.github.minecraftwithai.japi.api.Nodes;
import io.github.minecraftwithai.japi.api.Progression;
import io.github.minecraftwithai.japi.api.Stat;
import io.github.minecraftwithai.japi.api.event.NodeEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Learning with real items, and preparing and collecting in a running server. */
@GameTestHolder(ID)
@PrefixGameTestTemplate(false)
public final class NodeGameTests {
    private NodeGameTests() {
    }

    @GameTest(template = "empty")
    public static void learningTakesTheCatalystOnce(GameTestHelper helper) {
        ServerPlayer player = mage(helper, 20);
        equal(helper, NodeResult.MISSING_CATALYST, Nodes.learn(player, LEVITATE), "with nothing");
        give(player, Items.FEATHER, 3);
        equal(helper, NodeResult.DONE, Nodes.learn(player, LEVITATE), "with feathers");
        equal(helper, NodeResult.ALREADY, Nodes.learn(player, LEVITATE), "again");
        equal(helper, 2, player.getInventory().countItem(Items.FEATHER), "feathers left");

        give(player, Items.BLAZE_POWDER, 2);
        equal(helper, NodeResult.MISSING_CATALYST, Nodes.learn(player, FIREBALL), "one item of two");
        equal(helper, 2, player.getInventory().countItem(Items.BLAZE_POWDER), "nothing was taken");
        give(player, Items.PAPER, 1);
        equal(helper, NodeResult.DONE, Nodes.learn(player, FIREBALL), "both items");
        equal(helper, 0, player.getInventory().countItem(Items.BLAZE_POWDER) + player.getInventory().countItem(Items.PAPER), "both were taken");
        equal(helper, 1.0, Nodes.weakness(player, FIREBALL, Stat.STRENGTH), "whole strength");

        give(player, Items.MAGMA_BLOCK, 5);
        equal(helper, NodeResult.DONE, Nodes.learn(player, LAVA), "the other way of paying");
        equal(helper, 1, player.getInventory().countItem(Items.MAGMA_BLOCK), "magma left");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theLesserCatalystTeachesAWeakNode(GameTestHelper helper) {
        ServerPlayer player = mage(helper, 4);
        Nodes.give(player, LEVITATE);
        give(player, Items.GUNPOWDER, 2);
        equal(helper, NodeResult.DONE, Nodes.learn(player, FIREBALL), "weak");
        equal(helper, true, view(player, FIREBALL).weak(), "is weak");
        Progression.setLevel(player, SPELLS, 3);
        equal(helper, 1, Nodes.missing(player, FIREBALL).size(), "only the whole catalyst is missing");
        Progression.setLevel(player, SPELLS, 4);
        equal(helper, 0.5, Nodes.weakness(player, FIREBALL, Stat.RANGE), "half of the range");
        equal(helper, 1.0, Nodes.weakness(player, FIREBALL, Stat.DURATION), "the same duration");
        equal(helper, NodeResult.MISSING_CATALYST, Nodes.learn(player, FIREBALL), "the lesser one again");
        equal(helper, 1, player.getInventory().countItem(Items.GUNPOWDER), "gunpowder left");
        Nodes.prepare(player, FIREBALL);
        give(player, Items.BLAZE_POWDER, 2);
        give(player, Items.PAPER, 1);
        equal(helper, NodeResult.DONE, Nodes.learn(player, FIREBALL), "whole");
        equal(helper, 1.0, Nodes.weakness(player, FIREBALL, Stat.RANGE), "the whole range");
        equal(helper, true, Nodes.works(player, FIREBALL), "still prepared");
        equal(helper, 1, Nodes.points(player, SPELLS).used(), "no new point");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void creativeLearnsForFree(GameTestHelper helper) {
        ServerPlayer player = mage(helper, 4);
        player.setGameMode(GameType.CREATIVE);
        equal(helper, NodeResult.DONE, Nodes.learn(player, LEVITATE), "learning");
        equal(helper, NodeResult.DONE, Nodes.learn(player, FIREBALL), "learning");
        equal(helper, false, view(player, FIREBALL).weak(), "weak");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void eventsTellTheWholeLifeOfANode(GameTestHelper helper) {
        ServerPlayer player = mage(helper, 14);
        List<String> heard = new ArrayList<>();
        boolean[] refuse = {true};
        Consumer<NodeEvent.Discovered> discovered = event -> hear(event, player, heard, "discovered");
        Consumer<NodeEvent.Learning> learning = event -> event.setCanceled(event.getEntity() == player && refuse[0]);
        Consumer<NodeEvent.Learned> learned = event -> hear(event, player, heard, "learned");
        Consumer<NodeEvent.Prepared> prepared = event -> hear(event, player, heard, "prepared");
        Consumer<NodeEvent.Collected> collected = event -> hear(event, player, heard, event.forced() ? "lost" : "collected");
        MinecraftForge.EVENT_BUS.addListener(discovered);
        MinecraftForge.EVENT_BUS.addListener(learning);
        MinecraftForge.EVENT_BUS.addListener(learned);
        MinecraftForge.EVENT_BUS.addListener(prepared);
        MinecraftForge.EVENT_BUS.addListener(collected);
        try {
            Nodes.discover(player, CALM_MIND);
            Nodes.discover(player, CALM_MIND);
            equal(helper, NodeResult.CANCELED, Nodes.learn(player, CALM_MIND), "refused by a mod");
            refuse[0] = false;
            Nodes.learn(player, CALM_MIND);
            Nodes.prepare(player, CALM_MIND);
            Nodes.collect(player, CALM_MIND);
            Nodes.prepare(player, CALM_MIND);
            Progression.setLevel(player, SPELLS, 0);
        } finally {
            List.of(discovered, learning, learned, prepared, collected).forEach(MinecraftForge.EVENT_BUS::unregister);
        }
        equal(helper, List.of("discovered", "learned", "prepared", "collected", "prepared", "lost"), heard, "events");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aLowerPositionCollectsTheHighestNodes(GameTestHelper helper) {
        ServerPlayer player = mage(helper, 14);
        for (ResourceLocation node : List.of(LEVITATE, STORM, CALM_MIND)) {
            Nodes.give(player, node);
            equal(helper, NodeResult.DONE, Nodes.prepare(player, node), "preparing " + node);
        }
        // The third position has 7 points: the 5 of the storm still fit, but its level does not.
        Progression.reorder(player, MAGE, List.of(BREWS, SHAPES, SPELLS));
        equal(helper, new Nodes.Budget(7, 7), Nodes.points(player, SPELLS), "points");
        equal(helper, NodeView.State.SEALED, view(player, STORM).state(), "the storm");
        equal(helper, false, Nodes.works(player, STORM), "the storm works");
        Progression.reorder(player, MAGE, List.of(SPELLS, BREWS, SHAPES));
        equal(helper, true, Nodes.works(player, STORM), "the storm works again");
        Progression.setLevel(player, SPELLS, 6);
        equal(helper, false, view(player, STORM).prepared(), "the storm no longer fits");
        equal(helper, true, view(player, STORM).learned(), "it is still learned");
        equal(helper, true, Nodes.works(player, LEVITATE), "the lower one stays");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void nodesSurviveSavingAndDying(GameTestHelper helper) {
        ServerPlayer player = mage(helper, 14);
        Nodes.discover(player, FORBIDDEN);
        Nodes.give(player, LEVITATE);
        give(player, Items.GUNPOWDER, 1);
        Nodes.learn(player, FIREBALL);
        Nodes.prepare(player, FIREBALL);
        Nodes.prepare(player, LEVITATE);
        Nodes.collect(player, LEVITATE);
        List<NodeView> tree = Nodes.tree(player, SPELLS);
        ServerPlayer loaded = join(helper);
        loaded.load(player.saveWithoutId(new CompoundTag()));
        ServerPlayer next = player.server.getPlayerList().respawn(player, false);
        for (ServerPlayer one : List.of(loaded, next)) {
            equal(helper, tree, Nodes.tree(one, SPELLS), "the tree");
            equal(helper, true, view(one, FIREBALL).weak() && Nodes.works(one, FIREBALL), "the fireball");
            equal(helper, NodeView.State.OPEN, view(one, FORBIDDEN).state(), "the secret");
            equal(helper, NodeResult.DAY_LIMIT, Nodes.collect(one, FIREBALL), "the limit of the day");
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theCommandTeachesAndPrepares(GameTestHelper helper) {
        ServerPlayer player = mage(helper, 5);
        String who = " " + player.getGameProfile().getName() + " japi_test:";
        equal(helper, 0, run(player, "japi node learn" + who + "levitate"), "learn, without the catalyst");
        equal(helper, 1, run(player, "japi node give" + who + "levitate"), "give");
        equal(helper, 1, run(player, "japi node prepare" + who + "levitate"), "prepare");
        equal(helper, 1, run(player, "japi info " + player.getGameProfile().getName()), "info");
        equal(helper, 1, run(player, "japi node collect" + who + "levitate"), "collect");
        equal(helper, 1, run(player, "japi node discover" + who + "forbidden"), "discover");
        equal(helper, 1, run(player, "japi node forget" + who + "levitate"), "forget");
        equal(helper, 0, run(player, "japi node give" + who + "nothing"), "a node that does not exist");
        equal(helper, NodeView.State.OPEN, view(player, LEVITATE).state(), "as before");
        helper.succeed();
    }

    private static ServerPlayer mage(GameTestHelper helper, int level) {
        ServerPlayer player = join(helper);
        Progression.enter(player, MAGE);
        Progression.setLevel(player, SPELLS, level);
        return player;
    }

    private static void give(ServerPlayer player, Item item, int count) {
        player.getInventory().add(new ItemStack(item, count));
    }

    private static NodeView view(ServerPlayer player, ResourceLocation node) {
        return Nodes.get(player, node).orElseThrow();
    }

    private static void hear(NodeEvent event, ServerPlayer expected, List<String> heard, String what) {
        if (event.getEntity() == expected) {
            heard.add(what);
        }
    }
}
