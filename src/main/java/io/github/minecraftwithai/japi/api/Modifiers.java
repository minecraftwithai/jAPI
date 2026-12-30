package io.github.minecraftwithai.japi.api;

import io.github.minecraftwithai.japi.api.event.GatherModifiersEvent;
import io.github.minecraftwithai.japi.client.ClientData;
import io.github.minecraftwithai.japi.progress.PlayerData;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.MinecraftForge;

/**
 * Every modifier of a player at one moment. Nothing is stored: each time, {@link GatherModifiersEvent} asks the mods
 * what counts now, so taking an armor off ends its bonus at once.
 */
public record Modifiers(List<Modifier> all) {
    public static final Modifiers NONE = new Modifiers(List.of());

    public Modifiers {
        all = List.copyOf(all);
    }

    /** The ones of now. A client only knows its own player, with a delay of up to half a second. */
    public static Modifiers of(Player player) {
        if (player instanceof ServerPlayer server) {
            return PlayerData.of(server).map(data -> data.gather(() -> {
                List<Modifier> found = new ArrayList<>();
                MinecraftForge.EVENT_BUS.post(new GatherModifiersEvent(server, found));
                return new Modifiers(found);
            })).orElse(NONE);
        }
        return player.isLocalPlayer() ? ClientData.modifiers() : NONE;
    }

    /**
     * The number after the modifiers, never under 0.
     *
     * @param about the power and its tags, or the reserve
     */
    public double apply(Stat stat, double base, Collection<ResourceLocation> about) {
        Map<ResourceLocation, Modifier> best = new HashMap<>();
        for (Modifier modifier : all) {
            if (modifier.stat() == stat && modifier.target().map(about::contains).orElse(true)) {
                best.merge(modifier.group(), modifier, (one, other) -> stronger(one, other, base));
            }
        }
        double result = base;
        for (Modifier modifier : best.values()) {
            result += modifier.effectOn(base);
        }
        return Math.max(0, result);
    }

    public double apply(Stat stat, double base, ResourceLocation about) {
        return apply(stat, base, Set.of(about));
    }

    private static Modifier stronger(Modifier one, Modifier other, double base) {
        if (one.priority() != other.priority()) {
            return one.priority() > other.priority() ? one : other;
        }
        return Math.abs(other.effectOn(base)) > Math.abs(one.effectOn(base)) ? other : one;
    }
}
