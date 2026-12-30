package io.github.minecraftwithai.japi.testmod;

import static io.github.minecraftwithai.japi.testmod.TestMod.*;
import static io.github.minecraftwithai.japi.testmod.TestPlayers.*;

import com.google.gson.JsonParser;
import io.github.minecraftwithai.japi.api.Combat;
import io.github.minecraftwithai.japi.api.Cooldowns;
import io.github.minecraftwithai.japi.api.CostContext;
import io.github.minecraftwithai.japi.api.Costs;
import io.github.minecraftwithai.japi.api.Progression;
import io.github.minecraftwithai.japi.api.Reserves;
import io.github.minecraftwithai.japi.api.event.ReserveEvent;
import io.github.minecraftwithai.japi.data.Cost;
import io.github.minecraftwithai.japi.data.DataException;
import io.github.minecraftwithai.japi.data.DefinitionLoader;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Reserves, costs, cooldowns and fights in a running server. */
@GameTestHolder(ID)
@PrefixGameTestTemplate(false)
public final class ReserveGameTests {
    private static final ResourceLocation WOLF = ResourceLocation.parse("minecraft:wolf");
    private static final CostContext CONTEXT = CostContext.of(FIREBALL, FIRE);

    private ReserveGameTests() {
    }

    @GameTest(template = "empty")
    public static void theMaximumFollowsTheActiveLevel(GameTestHelper helper) {
        ServerPlayer player = mage(helper);
        equal(helper, 40.0, mana(player), "full at level 1");
        Progression.setLevel(player, SPELLS, 20);
        equal(helper, 230.0, mana(player), "a full reserve stays full");
        Progression.reorder(player, MAGE, List.of(BREWS, SHAPES, SPELLS));
        equal(helper, 100.0, mana(player), "the third position");
        equal(helper, true, Reserves.grantMaxBonus(player, MANA, id("bone"), 20), "a bonus");
        equal(helper, false, Reserves.grantMaxBonus(player, MANA, id("bone"), 20), "the same bonus");
        equal(helper, 120.0, mana(player), "with the bonus");
        Progression.leave(player, MAGE);
        equal(helper, false, Reserves.get(player, MANA).isPresent(), "a reserve of a path that sleeps");
        equal(helper, false, Reserves.use(player, MANA, 1), "using it");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aCostIsPaidWholeOrNotAtAll(GameTestHelper helper) {
        ServerPlayer player = mage(helper);
        Cost cost = cost("""
                {"japi_test:mana": 25, "japi:health": 4, "japi:food": 3,
                 "japi:item": [{"tag": "minecraft:planks", "count": 3}, {"item": "minecraft:oak_planks"}]}""");
        player.getInventory().add(new ItemStack(Items.OAK_PLANKS, 3));
        equal(helper, 1, Costs.pay(player, cost, CONTEXT).size(), "missing: the fourth plank");
        equal(helper, List.of(40.0, 20f, 20, 3), state(player), "nothing was taken");
        player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.OAK_PLANKS, 2));
        equal(helper, List.of(), Costs.pay(player, cost, CONTEXT), "missing");
        equal(helper, List.of(15.0, 16f, 17, 1), state(player), "everything was taken");
        equal(helper, 2, Costs.missing(player, cost, CONTEXT).size(), "missing: mana and planks");
        player.setGameMode(GameType.CREATIVE);
        equal(helper, List.of(), Costs.pay(player, cost, CONTEXT), "missing in creative");
        equal(helper, 15.0, mana(player), "creative does not pay");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aCostMayAskForNumbersAndKeys(GameTestHelper helper) {
        ServerPlayer player = mage(helper);
        Cost far = cost("{\"japi_test:mana\": {\"base\": 10, \"per\": {\"distance\": 0.5}}}");
        equal(helper, 1, Costs.pay(player, far, CONTEXT).size(), "without the distance");
        equal(helper, List.of(), Costs.pay(player, far, CONTEXT.with("distance", 20)), "with the distance");
        equal(helper, 20.0, mana(player), "10 + 20 / 2");

        Cost essence = cost("{\"japi_test:essence\": 2}");
        Reserves.restore(player, ESSENCE, WOLF, 3);
        equal(helper, Set.of(WOLF), Reserves.keys(player, ESSENCE), "keys");
        equal(helper, 1, Costs.pay(player, essence, CONTEXT).size(), "without a key");
        equal(helper, 1, Costs.pay(player, essence, CONTEXT.forKey(id("cat"))).size(), "a thing with no essence");
        equal(helper, List.of(), Costs.pay(player, essence, CONTEXT.forKey(WOLF)), "with a key");
        equal(helper, 1.0, Reserves.get(player, ESSENCE, WOLF).orElseThrow().value(), "essence of wolf");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void anItemInTheHandChangesTheCost(GameTestHelper helper) {
        ServerPlayer player = mage(helper);
        Cost cost = cost("{\"japi_test:mana\": 10}");
        player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BLAZE_ROD));
        Costs.pay(player, cost, CONTEXT);
        equal(helper, 32.0, mana(player), "20% less for fire");
        Costs.pay(player, cost, CostContext.of(id("splash")));
        equal(helper, 22.0, mana(player), "not for the others");
        player.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        Costs.pay(player, cost, CONTEXT);
        equal(helper, 12.0, mana(player), "it ends when the item is put away");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void wrongCostsSayWhy(GameTestHelper helper) {
        for (String wrong : List.of("{\"japi_test:gold\": 1}", "{\"japi:soul\": 1}", "{\"japi:item\": {\"item\": \"minecraft:nothing\"}}",
                "{\"japi_test:mana\": {\"base\": 1, \"key\": \"a:b\"}}", "{\"japi_test:mana\": -1}")) {
            try {
                Cost.read(JsonParser.parseString(wrong), DefinitionLoader.current());
                helper.fail("accepted " + wrong);
            } catch (DataException e) {
                helper.assertTrue(e.getMessage().contains("cost"), e.getMessage());
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theEndsOfAReserveAreToldOnce(GameTestHelper helper) {
        ServerPlayer player = join(helper);
        Progression.enter(player, SMITH);
        List<String> heard = new ArrayList<>();
        Consumer<ReserveEvent.Exhausted> exhausted = event -> hear(event, player, heard, "exhausted");
        Consumer<ReserveEvent.Rested> rested = event -> hear(event, player, heard, "rested");
        MinecraftForge.EVENT_BUS.addListener(exhausted);
        MinecraftForge.EVENT_BUS.addListener(rested);
        try {
            equal(helper, true, Reserves.use(player, HEAT, 90), "heating");
            equal(helper, true, Reserves.use(player, HEAT, 90), "over the limit, which this one allows");
            equal(helper, false, Reserves.use(player, HEAT, 1), "at the limit");
            Reserves.restore(player, HEAT, 60);
            Reserves.restore(player, HEAT, 60);
            Reserves.restore(player, HEAT, 60);
        } finally {
            MinecraftForge.EVENT_BUS.unregister(exhausted);
            MinecraftForge.EVENT_BUS.unregister(rested);
        }
        equal(helper, List.of("exhausted", "rested"), heard, "events");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public static void recoveryIsSlowerInAFight(GameTestHelper helper) {
        ServerPlayer calm = joinInTime(helper);
        ServerPlayer fighter = joinInTime(helper);
        Progression.enter(calm, MAGE);
        Progression.enter(fighter, MAGE);
        Reserves.use(calm, MANA, 20);
        Reserves.use(fighter, MANA, 20);
        Combat.fight(fighter);
        helper.runAfterDelay(81, () -> {
            double gained = mana(calm) - 20;
            helper.assertTrue(gained == 4 || gained == 5, "calm, 4 seconds: " + gained);
            equal(helper, gained / 4, mana(fighter) - 20, "fighting, 4 seconds");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aHitIsAFightForWhoGivesAndWhoTakes(GameTestHelper helper) {
        ServerPlayer attacker = joinInTime(helper);
        ServerPlayer faller = joinInTime(helper);
        Cow cow = helper.spawn(EntityType.COW, 1, 1, 1);
        cow.setNoAi(true);
        // Who has just come in cannot be hurt for 3 seconds.
        helper.runAfterDelay(70, () -> {
            equal(helper, true, faller.hurt(faller.damageSources().fall(), 2), "hurt by a fall");
            equal(helper, false, Combat.isFighting(faller), "after a fall");
            cow.hurt(cow.damageSources().playerAttack(attacker), 1);
            equal(helper, true, Combat.isFighting(attacker), "after hitting");
            faller.invulnerableTime = 0;
            equal(helper, true, faller.hurt(faller.damageSources().mobAttack(cow), 1), "hurt by a cow");
            equal(helper, true, Combat.isFighting(faller), "after being hit");
        });
        helper.runAfterDelay(225, () -> equal(helper, true, Combat.isFighting(attacker), "before 8 seconds"));
        helper.runAfterDelay(235, () -> {
            equal(helper, false, Combat.isFighting(attacker), "after 8 seconds");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void cooldownsRunAndAreSaved(GameTestHelper helper) {
        ServerPlayer player = joinInTime(helper);
        Progression.enter(player, MAGE);
        Cooldowns.start(player, FIREBALL, 10, CONTEXT.about());
        Cooldowns.start(player, id("long"), 1000, Set.of());
        Cooldowns.start(player, id("long"), 5, Set.of());
        Reserves.use(player, MANA, 15);
        Combat.fight(player);
        helper.runAfterDelay(12, () -> {
            equal(helper, true, Cooldowns.ready(player, FIREBALL), "the short one is over");
            int left = Cooldowns.left(player, id("long"));
            helper.assertTrue(left > 950 && left < 1000, "the long one has " + left);
            ServerPlayer loaded = join(helper);
            loaded.load(player.saveWithoutId(new CompoundTag()));
            equal(helper, left, Cooldowns.left(loaded, id("long")), "saved cooldown");
            equal(helper, true, Combat.isFighting(loaded), "leaving does not end a fight");
            equal(helper, mana(player), mana(loaded), "saved mana");
            ServerPlayer next = player.server.getPlayerList().respawn(player, false);
            equal(helper, left, Cooldowns.left(next, id("long")), "after dying");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void theCommandChangesReservesAndCooldowns(GameTestHelper helper) {
        ServerPlayer player = mage(helper);
        String who = player.getGameProfile().getName();
        equal(helper, 1, run(player, "japi reserve " + who + " japi_test:mana 5"), "reserve");
        equal(helper, 5.0, mana(player), "mana");
        equal(helper, 0, run(player, "japi reserve " + who + " japi_test:essence 5"), "keyed, without a key");
        equal(helper, 1, run(player, "japi reserve " + who + " japi_test:essence 5 minecraft:wolf"), "keyed");
        equal(helper, 0, run(player, "japi reserve " + who + " japi_test:heat 5"), "of another path");
        Cooldowns.start(player, FIREBALL, 100, Set.of());
        equal(helper, 1, run(player, "japi ready " + who), "ready");
        equal(helper, true, Cooldowns.ready(player, FIREBALL), "cooldown");
        equal(helper, 1, run(player, "japi info " + who), "info");
        helper.succeed();
    }

    private static ServerPlayer mage(GameTestHelper helper) {
        ServerPlayer player = join(helper);
        Progression.enter(player, MAGE);
        return player;
    }

    private static double mana(ServerPlayer player) {
        return Reserves.get(player, MANA).orElseThrow().value();
    }

    private static List<Object> state(ServerPlayer player) {
        return List.of(mana(player), player.getHealth(), player.getFoodData().getFoodLevel(),
                player.getInventory().countItem(Items.OAK_PLANKS));
    }

    private static Cost cost(String json) {
        try {
            return Cost.read(JsonParser.parseString(json), DefinitionLoader.current());
        } catch (DataException e) {
            throw new IllegalArgumentException(e);
        }
    }

    private static void hear(ReserveEvent event, ServerPlayer expected, List<String> heard, String what) {
        if (event.getEntity() == expected) {
            heard.add(what);
        }
    }
}
