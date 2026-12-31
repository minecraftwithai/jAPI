package io.github.minecraftwithai.japi.testmod;

import static io.github.minecraftwithai.japi.testmod.TestMod.*;
import static io.github.minecraftwithai.japi.testmod.TestPlayers.*;

import io.github.minecraftwithai.japi.api.Nodes;
import io.github.minecraftwithai.japi.api.Progression;
import io.github.minecraftwithai.japi.api.Trees;
import io.github.minecraftwithai.japi.network.TreeActionMessage;
import io.github.minecraftwithai.japi.network.TreeActionMessage.Action;
import java.util.Optional;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** What the server accepts from the screen of the tree. */
@GameTestHolder(ID)
@PrefixGameTestTemplate(false)
public final class TreeGameTests {
    private TreeGameTests() {
    }

    private static void ask(ServerPlayer player, Action action, ResourceLocation node) {
        new TreeActionMessage(action, Optional.ofNullable(node)).handle(player);
    }

    private static ServerPlayer mage(GameTestHelper helper) {
        ServerPlayer player = join(helper);
        Progression.enter(player, MAGE);
        Progression.setLevel(player, SPELLS, 14);
        player.getInventory().add(new ItemStack(Items.FEATHER, 5));
        return player;
    }

    @GameTest(template = "empty")
    public static void aTreeToReadChangesNothing(GameTestHelper helper) {
        ServerPlayer player = join(helper);
        equal(helper, false, Trees.openToRead(player, MAGE), "in no path");
        ask(player, Action.LEARN, LEVITATE);
        player = mage(helper);
        ask(player, Action.LEARN, LEVITATE);
        equal(helper, false, learned(player, LEVITATE), "with no tree open");
        equal(helper, true, Trees.openToRead(player, MAGE), "to read");
        ask(player, Action.LEARN, LEVITATE);
        equal(helper, false, learned(player, LEVITATE), "with one to read");
        equal(helper, 5, player.getInventory().countItem(Items.FEATHER), "feathers");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void itChangesOnlyNearItsPlace(GameTestHelper helper) {
        ServerPlayer player = mage(helper);
        Trees.openToChange(player, MAGE, Trees.near(player, player.blockPosition()));
        ask(player, Action.LEARN, LEVITATE);
        equal(helper, true, learned(player, LEVITATE), "near");
        ask(player, Action.PREPARE, LEVITATE);
        equal(helper, true, Nodes.works(player, LEVITATE), "preparing");
        player.moveTo(player.getX() + 20, player.getY(), player.getZ());
        ask(player, Action.COLLECT, LEVITATE);
        equal(helper, true, Nodes.works(player, LEVITATE), "from far");
        player.moveTo(player.getX() - 20, player.getY(), player.getZ());
        ask(player, Action.COLLECT, LEVITATE);
        equal(helper, false, Nodes.works(player, LEVITATE), "back again");
        ask(player, Action.CLOSE, null);
        ask(player, Action.PREPARE, LEVITATE);
        equal(helper, false, Nodes.works(player, LEVITATE), "after closing it");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void eachPathHasItsOwnRule(GameTestHelper helper) {
        ServerPlayer player = mage(helper);
        Progression.enter(player, SMITH);
        Progression.setLevel(player, FORGE, 3);
        ask(player, Action.LEARN, TEMPER);
        equal(helper, true, learned(player, TEMPER), "a path that is changed anywhere");
        Trees.openToChange(player, SMITH, who -> true);
        ask(player, Action.LEARN, LEVITATE);
        equal(helper, false, learned(player, LEVITATE), "a node of another path");
        ask(player, Action.LEARN, id("does_not_exist"));
        equal(helper, 1, run(player, "japi tree " + player.getScoreboardName() + " japi_test:mage"), "the command");
        ask(player, Action.LEARN, LEVITATE);
        equal(helper, true, learned(player, LEVITATE), "after the command");
        equal(helper, 1, run(player, "japi effect japi_test:halo 20"), "the command of the effects");
        helper.succeed();
    }
}
