package io.github.minecraftwithai.japi.testmod;

import static io.github.minecraftwithai.japi.testmod.TestMod.*;
import static io.github.minecraftwithai.japi.testmod.TestPlayers.*;

import io.github.minecraftwithai.japi.api.Combat;
import io.github.minecraftwithai.japi.api.Cooldowns;
import io.github.minecraftwithai.japi.api.Nodes;
import io.github.minecraftwithai.japi.api.Powers;
import io.github.minecraftwithai.japi.api.Progression;
import io.github.minecraftwithai.japi.api.Reserves;
import io.github.minecraftwithai.japi.api.StopReason;
import io.github.minecraftwithai.japi.api.UseResult;
import io.github.minecraftwithai.japi.api.UseResult.Kind;
import io.github.minecraftwithai.japi.api.event.PowerEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Powers in a running server: what is checked, what is taken and how they end. */
@GameTestHolder(ID)
@PrefixGameTestTemplate(false)
public final class PowerGameTests {
    private PowerGameTests() {
    }

    @GameTest(template = "empty")
    public static void aPowerChecksPaysAndHappens(GameTestHelper helper) {
        ServerPlayer player = join(helper);
        equal(helper, Kind.NOT_IN_PATH, use(player, FIREBALL), "with no path");
        equal(helper, Kind.NO_POWER, use(player, CALM_MIND), "a passive");
        become(player, 14);
        equal(helper, Kind.NOT_PREPARED, use(player, FIREBALL), "not prepared");
        prepare(player, FIREBALL);
        at(helper, player, 1, 1);
        equal(helper, Kind.CONDITION, use(player, FIREBALL), "nobody near");
        equal(helper, 170.0, mana(player), "nothing was taken");
        Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(4.5, 1, 1.5));
        cow.setNoGravity(true);
        equal(helper, Kind.DONE, use(player, FIREBALL), "with a cow 3 blocks away");
        equal(helper, 157.0, mana(player), "10 and the distance");
        equal(helper, 6f, cow.getHealth(), "4 of strength at level 14");
        equal(helper, Kind.COOLDOWN, use(player, FIREBALL), "again");
        equal(helper, true, Cooldowns.left(player, id("big")) > 0, "the group waits");
        Cooldowns.clearAll(player);
        Reserves.set(player, MANA, MANA, 12);
        equal(helper, Kind.COST, use(player, FIREBALL), "12 of mana for 13");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BLAZE_ROD));
        equal(helper, Kind.DONE, use(player, FIREBALL), "with 20% less");
        Progression.setLevel(player, SPELLS, 3);
        Cooldowns.clearAll(player);
        equal(helper, Kind.SEALED, use(player, FIREBALL), "with a lower level");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theKeyNeedsTheItemOfThePath(GameTestHelper helper) {
        ServerPlayer player = join(helper);
        become(player, 14);
        prepare(player, LEVITATE);
        equal(helper, Kind.NO_FOCUS, Powers.press(player, LEVITATE).kind(), "with nothing");
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.STICK));
        equal(helper, Kind.DONE, Powers.press(player, LEVITATE).kind(), "with the stick");
        equal(helper, Kind.ALREADY_ON, use(player, LEVITATE), "twice");
        Powers.release(player, LEVITATE);
        equal(helper, true, Powers.isOn(player, LEVITATE) && player.hasEffect(MobEffects.GLOWING), "a toggle stays");
        equal(helper, Kind.DONE, Powers.press(player, LEVITATE).kind(), "another press");
        equal(helper, false, Powers.isOn(player, LEVITATE) || player.hasEffect(MobEffects.GLOWING), "it is off");
        equal(helper, Kind.COOLDOWN, Powers.press(player, LEVITATE).kind(), "it waits after the end");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void eachSecondIsPaidUntilItCannotBe(GameTestHelper helper) {
        ServerPlayer player = joinInTime(helper);
        become(player, 14);
        prepare(player, LEVITATE);
        List<StopReason> stopped = heardStops(helper, player);
        Reserves.set(player, MANA, MANA, 12);
        equal(helper, Kind.DONE, use(player, LEVITATE), "using");
        equal(helper, 7.0, mana(player), "the first second");
        // One of mana comes back in each second: 12-5, +1-5, and then 4 at most.
        helper.runAfterDelay(30, () -> {
            equal(helper, true, Powers.isOn(player, LEVITATE), "in the second one");
            helper.assertTrue(mana(player) < 5, "mana " + mana(player));
        });
        helper.runAfterDelay(50, () -> {
            equal(helper, false, Powers.isOn(player, LEVITATE) || player.hasEffect(MobEffects.GLOWING), "it is over");
            equal(helper, List.of(StopReason.COST), stopped, "why");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void itEndsWithWhatItNeeds(GameTestHelper helper) {
        ServerPlayer player = joinInTime(helper);
        become(player, 14);
        prepare(player, SMOKE);
        prepare(player, LEVITATE);
        List<StopReason> stopped = heardStops(helper, player);
        ItemStack stick = new ItemStack(Items.STICK);
        use(player, SMOKE);
        Combat.fight(player);
        helper.startSequence().thenExecuteAfter(2, () -> {
            equal(helper, List.of(StopReason.CONDITION), stopped, "a fight");
            equal(helper, Kind.CONDITION, use(player, SMOKE), "in the fight");
            player.setItemInHand(InteractionHand.OFF_HAND, stick);
            Powers.press(player, LEVITATE);
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        }).thenExecuteAfter(2, () -> {
            equal(helper, List.of(StopReason.CONDITION, StopReason.CONDITION), stopped, "the item left the hand");
            Cooldowns.clearAll(player);
            use(player, LEVITATE);
            Nodes.collect(player, LEVITATE);
        }).thenExecuteAfter(2, () -> {
            equal(helper, StopReason.NODE, stopped.get(2), "the node was collected");
            Cooldowns.clearAll(player);
            Nodes.prepare(player, LEVITATE);
            use(player, LEVITATE);
            player.kill();
            equal(helper, StopReason.DEATH, stopped.get(3), "death");
            ServerPlayer next = player.server.getPlayerList().respawn(player, false);
            equal(helper, false, Powers.isOn(next, LEVITATE), "after dying");
            Cooldowns.clearAll(next);
            equal(helper, Kind.DONE, use(next, LEVITATE), "the new body can use it");
            next.server.getPlayerList().remove(next);
            equal(helper, 5, stopped.size(), "leaving ends it too");
            equal(helper, StopReason.LEFT, stopped.get(4), "leaving");
        }).thenSucceed();
    }

    @GameTest(template = "empty")
    public static void theWorldAndOtherModsMayRefuse(GameTestHelper helper) {
        ServerPlayer player = join(helper);
        become(player, 14);
        prepare(player, STORM);
        BlockPos floor = new BlockPos(3, 1, 3);
        helper.setBlock(floor, Blocks.STONE);
        at(helper, player, 3, 2);
        player.moveTo(helper.absoluteVec(new Vec3(3.5, 2, 3.5)));
        GameRules.BooleanValue griefing = player.level().getGameRules().getRule(GameRules.RULE_MOBGRIEFING);
        griefing.set(false, player.server);
        equal(helper, Kind.WORLD_RULE, use(player, STORM), "in a world that does not allow it");
        griefing.set(true, player.server);

        Consumer<PowerEvent.Using> refuse = event -> event.setCanceled(event.getEntity() == player);
        MinecraftForge.EVENT_BUS.addListener(refuse);
        equal(helper, Kind.CANCELED, use(player, STORM), "refused by a mod");
        MinecraftForge.EVENT_BUS.unregister(refuse);

        Consumer<BlockEvent.BreakEvent> protect = event -> event.setCanceled(event.getPlayer() == player);
        MinecraftForge.EVENT_BUS.addListener(protect);
        equal(helper, Kind.DONE, use(player, STORM), "on protected ground");
        helper.assertBlockPresent(Blocks.STONE, floor);
        MinecraftForge.EVENT_BUS.unregister(protect);
        equal(helper, Kind.DONE, use(player, STORM), "on free ground");
        helper.assertBlockNotPresent(Blocks.STONE, floor);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theSmithNeedsNothingOfTheMage(GameTestHelper helper) {
        ServerPlayer player = join(helper);
        Progression.enter(player, SMITH);
        Progression.setLevel(player, FORGE, 3);
        for (ResourceLocation node : List.of(TEMPER, BELLOWS, id("steady_hand"))) {
            Nodes.learn(player, node);
            Nodes.prepare(player, node);
        }
        equal(helper, List.of(Optional.of(TEMPER), Optional.of(BELLOWS)), Powers.bar(player, SMITH), "a bar with no limit");
        equal(helper, Kind.CONDITION, Powers.press(player, TEMPER).kind(), "an empty hand");
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        sword.setDamageValue(100);
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        equal(helper, Kind.DONE, Powers.press(player, TEMPER).kind(), "a damaged sword");
        equal(helper, 75, sword.getDamageValue(), "damage left");
        equal(helper, 20.0, Reserves.get(player, HEAT).orElseThrow().value(), "heat");
        equal(helper, Kind.DONE, Powers.press(player, BELLOWS).kind(), "the bellows");
        Powers.release(player, BELLOWS);
        equal(helper, false, Powers.isOn(player, BELLOWS), "let go");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theCommandUsesAndPlaces(GameTestHelper helper) {
        ServerPlayer player = join(helper);
        become(player, 14);
        prepare(player, LEVITATE);
        prepare(player, SMOKE);
        String who = " " + player.getGameProfile().getName() + " japi_test:";
        equal(helper, 1, run(player, "japi power use" + who + "levitate"), "use");
        equal(helper, 0, run(player, "japi power use" + who + "storm"), "one that is not prepared");
        equal(helper, 1, run(player, "japi power stop" + who + "levitate"), "stop");
        equal(helper, 0, run(player, "japi power stop" + who + "levitate"), "stop again");
        equal(helper, 1, run(player, "japi bar" + who + "smoke 1"), "bar");
        equal(helper, List.of(Optional.of(SMOKE), Optional.of(LEVITATE)), Powers.bar(player, MAGE), "they changed places");
        equal(helper, 0, run(player, "japi bar" + who + "smoke 3"), "a place that does not exist");
        equal(helper, Optional.of(SMOKE), Powers.selected(player, MAGE), "the first place is selected");
        helper.succeed();
    }

    private static void become(ServerPlayer player, int level) {
        Progression.enter(player, MAGE);
        Progression.reorder(player, MAGE, List.of(SPELLS, BREWS, SHAPES));
        Progression.setLevel(player, SPELLS, level);
    }

    private static void prepare(ServerPlayer player, ResourceLocation node) {
        Nodes.give(player, node);
        Nodes.prepare(player, node);
    }

    private static void at(GameTestHelper helper, ServerPlayer player, double x, double y) {
        player.moveTo(helper.absoluteVec(new Vec3(x + 0.5, y, 1.5)));
    }

    private static Kind use(ServerPlayer player, ResourceLocation node) {
        UseResult result = Powers.use(player, node);
        return result.kind();
    }

    private static double mana(ServerPlayer player) {
        return Reserves.get(player, MANA).orElseThrow().value();
    }

    /** Why each power of the player ended, in its other bodies too. */
    private static List<StopReason> heardStops(GameTestHelper helper, ServerPlayer player) {
        List<StopReason> stopped = new ArrayList<>();
        MinecraftForge.EVENT_BUS.addListener((PowerEvent.Stopped event) -> {
            if (event.getEntity().getUUID().equals(player.getUUID())) {
                stopped.add(event.reason());
            }
        });
        return stopped;
    }
}
