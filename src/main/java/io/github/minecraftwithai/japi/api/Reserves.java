package io.github.minecraftwithai.japi.api;

import io.github.minecraftwithai.japi.api.event.ReserveEvent;
import io.github.minecraftwithai.japi.data.DefinitionLoader;
import io.github.minecraftwithai.japi.data.Definitions;
import io.github.minecraftwithai.japi.data.ReserveDefinition;
import io.github.minecraftwithai.japi.progress.PlayerData;
import io.github.minecraftwithai.japi.progress.PlayerReserves;
import io.github.minecraftwithai.japi.progress.PlayerReserves.Change;
import io.github.minecraftwithai.japi.progress.Side;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.MinecraftForge;

/**
 * Mana, breath, heat: numbers that are used and come back. A reserve sleeps with its path: out of it there is nothing
 * to see, use or recover.
 *
 * <p>A keyed reserve has one number for each thing, and takes its key. The others take none.
 */
public final class Reserves {
    @FunctionalInterface
    private interface Action {
        Change apply(PlayerReserves reserves, ReserveDefinition reserve, ResourceLocation key, double max);
    }

    private Reserves() {
    }

    // Reading

    public static Optional<ReserveView> get(Player player, ResourceLocation reserve) {
        return get(player, reserve, reserve);
    }

    /** Empty when the player is not in the path, or when the key is missing or not wanted. */
    public static Optional<ReserveView> get(Player player, ResourceLocation reserve, ResourceLocation key) {
        return Side.read(player, (data, definitions) -> awake(data, definitions, reserve, key).map(found -> {
            double max = data.max(definitions, found, Modifiers.of(player));
            return new ReserveView(reserve, key, data.reserves().value(found, key, max), max, found.fills());
        })).flatMap(view -> view);
    }

    /** The reserves the player has now, from the paths that are awake. */
    public static List<ResourceLocation> all(Player player) {
        return Side.read(player, (data, definitions) -> definitions.reserves().stream()
                .filter(reserve -> data.progress().isIn(definitions, reserve.path())).map(ReserveDefinition::id).toList())
                .orElse(List.of());
    }

    /** The things a keyed reserve has a number for. */
    public static Set<ResourceLocation> keys(Player player, ResourceLocation reserve) {
        return Side.read(player, (data, definitions) -> data.reserves().keys(reserve)).orElse(Set.of());
    }

    // Changing: the amounts are exact, with no modifier. Costs has the modifiers.

    public static boolean canUse(ServerPlayer player, ResourceLocation reserve, ResourceLocation key, double amount) {
        PlayerData data = PlayerData.require(player);
        return awake(data, DefinitionLoader.current(), reserve, key).map(found -> data.reserves()
                .canUse(found, key, data.max(DefinitionLoader.current(), found, Modifiers.of(player)), check(amount))).orElse(false);
    }

    /** @return false, with nothing used, if it does not fit */
    public static boolean use(ServerPlayer player, ResourceLocation reserve, double amount) {
        return use(player, reserve, reserve, amount);
    }

    public static boolean use(ServerPlayer player, ResourceLocation reserve, ResourceLocation key, double amount) {
        return canUse(player, reserve, key, amount)
                && change(player, reserve, key, (reserves, found, id, max) -> reserves.use(found, id, max, amount));
    }

    /** The opposite of using: gives mana, takes heat. */
    public static boolean restore(ServerPlayer player, ResourceLocation reserve, double amount) {
        return restore(player, reserve, reserve, amount);
    }

    /** @return false if the player does not have the reserve now */
    public static boolean restore(ServerPlayer player, ResourceLocation reserve, ResourceLocation key, double amount) {
        check(amount);
        return change(player, reserve, key, (reserves, found, id, max) -> reserves.restore(found, id, max, amount));
    }

    /** @return false if the player does not have the reserve now */
    public static boolean set(ServerPlayer player, ResourceLocation reserve, ResourceLocation key, double value) {
        check(value);
        return change(player, reserve, key, (reserves, found, id, max) -> reserves.set(found, id, max, value));
    }

    /**
     * Makes the maximum bigger forever, once for each origin.
     *
     * @return false if this origin already did it
     */
    public static boolean grantMaxBonus(ServerPlayer player, ResourceLocation reserve, ResourceLocation origin, double amount) {
        return PlayerData.require(player).reserves().grantBonus(reserve, origin, check(amount));
    }

    private static boolean change(ServerPlayer player, ResourceLocation id, ResourceLocation key, Action action) {
        PlayerData data = PlayerData.require(player);
        ReserveDefinition reserve = awake(data, DefinitionLoader.current(), id, key).orElse(null);
        if (reserve == null) {
            return false;
        }
        Change change = action.apply(data.reserves(), reserve, key,
                data.max(DefinitionLoader.current(), reserve, Modifiers.of(player)));
        if (change == Change.EXHAUSTED) {
            MinecraftForge.EVENT_BUS.post(new ReserveEvent.Exhausted(player, id, key));
        } else if (change == Change.RESTED) {
            MinecraftForge.EVENT_BUS.post(new ReserveEvent.Rested(player, id, key));
        }
        return true;
    }

    private static Optional<ReserveDefinition> awake(PlayerData data, Definitions definitions, ResourceLocation id,
                                                     ResourceLocation key) {
        return definitions.reserve(id).filter(reserve -> data.progress().isIn(definitions, reserve.path())
                && reserve.keyed() != key.equals(id));
    }

    private static double check(double amount) {
        if (!(amount >= 0) || amount == Double.POSITIVE_INFINITY) {
            throw new IllegalArgumentException("the amount must be a number from 0 up, not " + amount);
        }
        return amount;
    }
}
