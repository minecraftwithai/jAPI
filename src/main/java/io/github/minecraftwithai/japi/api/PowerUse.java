package io.github.minecraftwithai.japi.api;

import io.github.minecraftwithai.japi.data.LevelValue;
import io.github.minecraftwithai.japi.data.NodeDefinition;
import io.github.minecraftwithai.japi.data.PowerDefinition;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** One use of a power. For one that goes on, it is the same object from the start to the end. */
public final class PowerUse {
    /** The values with these names change with the modifiers, and are smaller in a node that is weak. */
    private static final Map<String, Stat> STATS =
            Map.of("strength", Stat.STRENGTH, "range", Stat.RANGE, "duration", Stat.DURATION);

    private final ServerPlayer player;
    private final NodeDefinition node;
    private final PowerDefinition power;
    /** Whether it ends if the item the path asks for leaves the hand. */
    private final boolean needsFocus;
    private CostContext context;
    private int ticks;

    PowerUse(ServerPlayer player, NodeDefinition node, PowerDefinition power, boolean needsFocus) {
        this.player = player;
        this.node = node;
        this.power = power;
        this.needsFocus = needsFocus;
        this.context = new CostContext(power.id(), power.tags(), Map.of(), Optional.empty());
    }

    public ServerPlayer player() {
        return player;
    }

    public ServerLevel level() {
        return player.serverLevel();
    }

    public ResourceLocation node() {
        return node.id();
    }

    public PowerDefinition power() {
        return power;
    }

    /** The active level of the mastery now. */
    public int masteryLevel() {
        return Progression.activeLevel(player, node.mastery());
    }

    /** How long it has been going on. */
    public int ticks() {
        return ticks;
    }

    /**
     * A number of the {@code values} of the file, for the level of now. {@code strength}, {@code range} and
     * {@code duration} come with the modifiers of the player, and smaller if the node is weak.
     *
     * @param fallback for a file that does not have it
     */
    public double value(String name, double fallback) {
        LevelValue value = power.values().get(name);
        double number = value == null ? fallback : value.at(masteryLevel());
        Stat stat = STATS.get(name);
        return stat == null ? number
                : Modifiers.of(player).apply(stat, number * Nodes.weakness(player, node.id(), stat), context.about());
    }

    /** What the cost knows of the use. */
    public CostContext context() {
        return context;
    }

    /** Tells the cost a number it asks for, such as the distance. */
    public void with(String name, double number) {
        context = context.with(name, number);
    }

    /** Tells the cost which thing of a keyed reserve it takes from. */
    public void forKey(ResourceLocation key) {
        context = context.forKey(key);
    }

    /** Plays the effect of the file for what it hit. A file with no {@code effects.hit} plays nothing. */
    public void hit(Vec3 where) {
        power.effects().hit().ifPresent(effect -> Effects.play(level(), effect, where));
    }

    /** The same, on the middle of someone. */
    public void hit(Entity who) {
        hit(who.getBoundingBox().getCenter());
    }

    NodeDefinition definition() {
        return node;
    }

    boolean needsFocus() {
        return needsFocus;
    }

    void pass() {
        ticks++;
    }
}
