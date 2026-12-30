package io.github.minecraftwithai.japi.api;

import io.github.minecraftwithai.japi.JapiMod;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * Questions about a player that the data files may ask by name. A mod adds its own in the constructor of its main
 * class, on both sides.
 */
public final class Conditions {
    private static final Map<ResourceLocation, Predicate<ServerPlayer>> ALL = new ConcurrentHashMap<>();

    public static final ResourceLocation ALWAYS = builtIn("always", player -> true);
    /** Out of combat. */
    public static final ResourceLocation CALM = builtIn("calm", player -> !Combat.isFighting(player));
    public static final ResourceLocation COMBAT = builtIn("combat", Combat::isFighting);
    public static final ResourceLocation ON_GROUND = builtIn("on_ground", ServerPlayer::onGround);
    public static final ResourceLocation IN_WATER = builtIn("in_water", ServerPlayer::isInWater);
    /** In the water or under the rain. */
    public static final ResourceLocation WET = builtIn("wet", ServerPlayer::isInWaterOrRain);
    public static final ResourceLocation IN_LAVA = builtIn("in_lava", ServerPlayer::isInLava);

    private Conditions() {
    }

    public static void register(ResourceLocation id, Predicate<ServerPlayer> condition) {
        if (ALL.putIfAbsent(id, condition) != null) {
            throw new IllegalArgumentException("the condition " + id + " already exists");
        }
    }

    public static boolean exists(ResourceLocation id) {
        return ALL.containsKey(id);
    }

    /** False if nobody registered it. */
    public static boolean test(ResourceLocation id, ServerPlayer player) {
        Predicate<ServerPlayer> condition = ALL.get(id);
        return condition != null && condition.test(player);
    }

    public static Set<ResourceLocation> names() {
        return new TreeSet<>(ALL.keySet());
    }

    private static ResourceLocation builtIn(String name, Predicate<ServerPlayer> condition) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(JapiMod.ID, name);
        register(id, condition);
        return id;
    }
}
