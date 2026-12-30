package io.github.minecraftwithai.japi.data;

import com.google.gson.JsonElement;
import io.github.minecraftwithai.japi.api.Stat;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.Util;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * {@code data/<mod>/japi/node/<name>.json}: a point of the tree of a mastery.
 *
 * @param power    what it teaches; only in a node of the kind POWER
 * @param upgrades the node it changes; only in a node of the kind UPGRADE
 * @param level    the active level it asks for, to learn it and to work
 * @param points   what preparing it takes
 * @param slots    how many places it takes in the bar of the path
 * @param requires the nodes that must be learned before
 * @param catalyst what is consumed on learning
 * @param weak     a lesser way of learning it
 * @param icon     empty uses the one of the power
 */
public record NodeDefinition(ResourceLocation id, ResourceLocation mastery, Kind kind, Optional<ResourceLocation> power,
                             Optional<ResourceLocation> upgrades, int level, int points, int slots,
                             List<ResourceLocation> requires, Optional<Catalyst> catalyst, Optional<Weak> weak,
                             Discovery discovery, Optional<Icon> icon) {
    public enum Kind {
        /** Something the player triggers. */
        POWER,
        /** Something that is true while the node works. The mod asks for it. */
        PASSIVE,
        /** Changes another node, and only works together with it. */
        UPGRADE
    }

    public enum Discovery {
        /** Everybody sees it. */
        NONE,
        /** Its place is seen, but not what it is, and it cannot be learned. */
        NEEDED,
        /** It is not even in the tree. */
        SECRET
    }

    /**
     * @param catalyst what it costs
     * @param numbers  what each number of the power is multiplied by: 0.5 is half
     */
    public record Weak(Catalyst catalyst, Map<Stat, Double> numbers) {
        static Weak read(Fields fields) throws DataException {
            Catalyst catalyst = Catalyst.read(fields.get("catalyst"), "weak.catalyst");
            Map<Stat, Double> numbers = new EnumMap<>(Stat.class);
            for (Stat stat : List.of(Stat.STRENGTH, Stat.RANGE, Stat.DURATION)) {
                String name = stat.name().toLowerCase(Locale.ROOT);
                if (fields.has(name)) {
                    numbers.put(stat, fields.number(name, 0, 1));
                }
            }
            fields.end();
            if (numbers.isEmpty()) {
                throw new DataException("'weak' must make something weaker: strength, range or duration");
            }
            return new Weak(catalyst, Map.copyOf(numbers));
        }
    }

    public static NodeDefinition read(ResourceLocation id, JsonElement json) throws DataException {
        Fields fields = Fields.of(json, "");
        Optional<ResourceLocation> power = fields.has("power") ? Optional.of(fields.id("power")) : Optional.empty();
        Optional<ResourceLocation> upgrades = fields.has("upgrades") ? Optional.of(fields.id("upgrades")) : Optional.empty();
        if (power.isPresent() && upgrades.isPresent()) {
            throw new DataException("a node has 'power' or 'upgrades', not both");
        }
        Kind kind = power.isPresent() ? Kind.POWER : upgrades.isPresent() ? Kind.UPGRADE : Kind.PASSIVE;
        int points = fields.integer("points", kind == Kind.UPGRADE ? 0 : 1, 0, 1000);
        NodeDefinition node = new NodeDefinition(id, fields.id("mastery"), kind, power, upgrades,
                fields.integer("level", 1, 1, MasteryDefinition.MAX_LEVEL), points,
                fields.integer("slots", kind == Kind.POWER && points > 0 ? 1 : 0, 0, 100),
                fields.has("requires") ? fields.ids("requires") : List.of(),
                fields.has("catalyst") ? Optional.of(Catalyst.read(fields.get("catalyst"), "catalyst")) : Optional.empty(),
                fields.has("weak") ? Optional.of(Weak.read(fields.object("weak"))) : Optional.empty(),
                Discovery.valueOf(fields.word("discovery", "none", "none", "needed", "secret").toUpperCase(Locale.ROOT)),
                Icon.read(fields));
        fields.end();
        if (node.weak.isPresent() && node.catalyst.isEmpty()) {
            throw new DataException("'weak' is for a node with a 'catalyst': without one, learning is free");
        }
        return node;
    }

    /** Every node that must be learned before this one: those of {@code requires} and the one it upgrades. */
    public Set<ResourceLocation> before() {
        Set<ResourceLocation> before = new HashSet<>(requires);
        upgrades.ifPresent(before::add);
        return before;
    }

    public Component name() {
        return Component.translatable(Util.makeDescriptionId("node", id));
    }

    /** The name in the language files of what it does, which a mod may leave out. */
    public String textKey() {
        return Util.makeDescriptionId("node", id) + ".text";
    }
}
