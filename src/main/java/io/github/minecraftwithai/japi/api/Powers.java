package io.github.minecraftwithai.japi.api;

import io.github.minecraftwithai.japi.api.UseResult.Kind;
import io.github.minecraftwithai.japi.api.event.PowerEvent;
import io.github.minecraftwithai.japi.data.DefinitionLoader;
import io.github.minecraftwithai.japi.data.Definitions;
import io.github.minecraftwithai.japi.data.NodeDefinition;
import io.github.minecraftwithai.japi.data.PathDefinition;
import io.github.minecraftwithai.japi.data.PowerDefinition;
import io.github.minecraftwithai.japi.data.PowerDefinition.Cast;
import io.github.minecraftwithai.japi.progress.PlayerData;
import io.github.minecraftwithai.japi.progress.PlayerPowers;
import io.github.minecraftwithai.japi.progress.Side;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.Util;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.MinecraftForge;

/**
 * Using the powers of the prepared nodes, and the bar they are in. A power is named by the node that teaches it, since
 * two nodes may teach the same one.
 *
 * <p>Everything is checked in the server, in this order: path, prepared, sealed, cooldown, conditions, rules of the
 * world, cost. Only then it takes and happens.
 */
public final class Powers {
    private Powers() {
    }

    // Reading

    /** Whether it is going on. */
    public static boolean isOn(Player player, ResourceLocation node) {
        return Side.read(player, (data, definitions) -> data.powers().isOn(node)).orElse(false);
    }

    /** The places of the bar of a path, with the node in each one. */
    public static List<Optional<ResourceLocation>> bar(Player player, ResourceLocation path) {
        return Side.read(player, (data, definitions) -> definitions.path(path).map(found -> data.bars().bar(definitions, found)))
                .flatMap(bar -> bar).orElse(List.of());
    }

    /** The selected place, from 0. Empty for a bar with no power. */
    public static OptionalInt selectedSlot(Player player, ResourceLocation path) {
        int slot = Side.read(player, (data, definitions) -> definitions.path(path)
                .map(found -> data.bars().selected(definitions, found))).flatMap(found -> found).orElse(-1);
        return slot < 0 ? OptionalInt.empty() : OptionalInt.of(slot);
    }

    /** The node that the key would use. */
    public static Optional<ResourceLocation> selected(Player player, ResourceLocation path) {
        OptionalInt slot = selectedSlot(player, path);
        return slot.isEmpty() ? Optional.empty() : bar(player, path).get(slot.getAsInt());
    }

    /** The path whose bar is on the screen. Empty if every path of the player asks for an item that is not in the hand. */
    public static Optional<ResourceLocation> shownPath(Player player) {
        return Side.read(player, (data, definitions) -> data.bars().shown(definitions, path -> hasFocus(player, path))
                .map(PathDefinition::id)).flatMap(path -> path);
    }

    /** Whether the player holds the item the path asks for, in either hand. True for a path that asks for none. */
    public static boolean hasFocus(Player player, ResourceLocation path) {
        return Side.read(player, (data, definitions) -> definitions.path(path).map(found -> hasFocus(player, found)))
                .flatMap(has -> has).orElse(false);
    }

    private static boolean hasFocus(Player player, PathDefinition path) {
        return path.focus().map(item -> item.test(player.getMainHandItem()) || item.test(player.getOffhandItem())).orElse(true);
    }

    // Using

    /** Uses it, or begins one that goes on. The item in the hand does not matter. */
    public static UseResult use(ServerPlayer player, ResourceLocation node) {
        return use(player, node, false);
    }

    /**
     * What the key does: needs the item of the path, and a press turns off what another press turned on. A mod may call it
     * for its own item, with {@link #selected}.
     */
    public static UseResult press(ServerPlayer player, ResourceLocation node) {
        PowerUse running = powers(player).get(node);
        if (running != null && running.power().cast() == Cast.TOGGLE) {
            stop(running, StopReason.CHOICE);
            return UseResult.DONE;
        }
        return use(player, node, true);
    }

    /** What letting the key go does: ends one that goes on while it is held. */
    public static void release(ServerPlayer player, ResourceLocation node) {
        PowerUse running = powers(player).get(node);
        if (running != null && running.power().cast() == Cast.CONTINUOUS) {
            stop(running, StopReason.CHOICE);
        }
    }

    /** @return false if it was not going on */
    public static boolean stop(ServerPlayer player, ResourceLocation node) {
        PowerUse running = powers(player).get(node);
        return running != null && stop(running, StopReason.CHOICE);
    }

    public static void stopAll(ServerPlayer player, StopReason reason) {
        powers(player).all().forEach(use -> stop(use, reason));
    }

    private static UseResult use(ServerPlayer player, ResourceLocation id, boolean needsFocus) {
        NodeDefinition node = definitions().node(id).orElse(null);
        PowerDefinition power = node == null ? null : node.power().flatMap(definitions()::power).orElse(null);
        if (power == null) {
            return UseResult.of(Kind.NO_POWER);
        }
        PowerUse use = new PowerUse(player, node, power, needsFocus);
        UseResult result = check(use);
        if (!result.done()) {
            return result;
        }
        if (MinecraftForge.EVENT_BUS.post(new PowerEvent.Using(use))) {
            return UseResult.of(Kind.CANCELED);
        }
        // Asked again: who heard the event may have changed the player.
        result = check(use);
        if (!result.done()) {
            return result;
        }
        Costs.pay(player, power.cost(), use.context());
        if (power.cast() == Cast.INSTANT) {
            startCooldown(use);
        } else {
            powers(player).add(use);
        }
        power.effects().start().ifPresent(effect -> Effects.play(use.level(), effect, player.getBoundingBox().getCenter()));
        playDuring(use);
        type(power).start(use);
        MinecraftForge.EVENT_BUS.post(new PowerEvent.Used(use));
        return UseResult.DONE;
    }

    /** Everything, with nothing taken. */
    private static UseResult check(PowerUse use) {
        ServerPlayer player = use.player();
        ResourceLocation id = use.node();
        PowerDefinition power = use.power();
        PathDefinition path = path(use);
        NodeView node = Nodes.get(player, id).orElseThrow();
        if (!Progression.isIn(player, path.id())) {
            return UseResult.of(Kind.NOT_IN_PATH);
        }
        if (!node.prepared()) {
            return UseResult.of(Kind.NOT_PREPARED);
        }
        if (!node.works()) {
            return UseResult.of(Kind.SEALED);
        }
        if (!player.isAlive() || player.isSpectator()) {
            return UseResult.of(Kind.UNABLE);
        }
        if (use.needsFocus() && !hasFocus(player, path)) {
            return UseResult.of(Kind.NO_FOCUS);
        }
        if (powers(player).isOn(id)) {
            return UseResult.of(Kind.ALREADY_ON);
        }
        int left = Cooldowns.left(player, power.waits());
        if (left > 0) {
            return UseResult.of(Kind.COOLDOWN, (left + 19) / 20);
        }
        Optional<Component> refused = condition(use).or(() -> type(power).refuse(use));
        if (refused.isPresent()) {
            return new UseResult(Kind.CONDITION, List.of(refused.get()));
        }
        if (power.griefing() && !WorldRules.canGrief(player)) {
            return UseResult.of(Kind.WORLD_RULE);
        }
        List<Component> missing = Costs.missing(player, power.cost(), use.context());
        return missing.isEmpty() ? UseResult.DONE : new UseResult(Kind.COST, missing);
    }

    /** The first condition of the file that is not true. */
    private static Optional<Component> condition(PowerUse use) {
        return use.power().when().stream().filter(condition -> !Conditions.test(condition, use.player())).findFirst()
                .map(condition -> Component.translatable(Util.makeDescriptionId("condition", condition)));
    }

    /** One tick of everything that goes on. jAPI calls it. */
    public static void tick(ServerPlayer player) {
        for (PowerUse use : powers(player).all()) {
            // One may have ended another.
            if (powers(player).get(use.node()) == use) {
                tick(use);
            }
        }
    }

    private static void tick(PowerUse use) {
        ServerPlayer player = use.player();
        PowerDefinition power = use.power();
        // A reload may have taken the node or its path away.
        if (!Nodes.works(player, use.node())) {
            stop(use, StopReason.NODE);
        } else if (player.isSpectator() || use.needsFocus() && !hasFocus(player, path(use)) || condition(use).isPresent()) {
            stop(use, StopReason.CONDITION);
        } else {
            use.pass();
            if (use.ticks() % 20 == 0) {
                List<Component> missing = Costs.pay(player, power.cost(), use.context());
                if (!missing.isEmpty()) {
                    player.displayClientMessage(missing.get(0), true);
                    stop(use, StopReason.COST);
                    return;
                }
                playDuring(use);
            }
            if (!type(power).tick(use)) {
                stop(use, StopReason.OVER);
            }
        }
    }

    private static boolean stop(PowerUse use, StopReason reason) {
        if (!powers(use.player()).remove(use)) {
            return false;
        }
        startCooldown(use);
        use.power().effects().during().ifPresent(effect -> Effects.stop(use.player(), effect));
        type(use.power()).stop(use, reason);
        MinecraftForge.EVENT_BUS.post(new PowerEvent.Stopped(use, reason));
        return true;
    }

    /** A little more than the second until the next time. Again each second, so that who has just come sees it too. */
    private static void playDuring(PowerUse use) {
        use.power().effects().during().ifPresent(effect -> Effects.follow(use.player(), effect, 25));
    }

    private static void startCooldown(PowerUse use) {
        PowerDefinition power = use.power();
        if (power.cooldown() > 0) {
            Cooldowns.start(use.player(), power.waits(), power.cooldown(), use.context().about());
        }
    }

    // The bar

    /** Selects a place of the bar. @return false if there is no power in it */
    public static boolean select(ServerPlayer player, ResourceLocation path, int slot) {
        PlayerData data = PlayerData.require(player);
        boolean done = definitions().path(path).map(found -> data.bars().select(definitions(), found, slot)).orElse(false);
        if (done) {
            data.bars().markChanged();
        }
        return done;
    }

    /** Puts a power in another place of the bar; the one that was there takes its place. */
    public static boolean move(ServerPlayer player, ResourceLocation path, ResourceLocation node, int slot) {
        return definitions().path(path).map(found -> PlayerData.require(player).bars().move(definitions(), found, node, slot))
                .orElse(false);
    }

    /** Shows the bar of another path. @return false if the player is not in it */
    public static boolean showPath(ServerPlayer player, ResourceLocation path) {
        PlayerData data = PlayerData.require(player);
        boolean done = data.bars().show(definitions(), path);
        if (done) {
            data.bars().markChanged();
        }
        return done;
    }

    private static PathDefinition path(PowerUse use) {
        return definitions().pathOf(use.definition().mastery()).orElseThrow();
    }

    /** The files only have types that exist. */
    private static PowerType type(PowerDefinition power) {
        return PowerTypes.get(power.type()).orElseThrow();
    }

    private static Definitions definitions() {
        return DefinitionLoader.current();
    }

    private static PlayerPowers powers(ServerPlayer player) {
        return PlayerData.require(player).powers();
    }
}
