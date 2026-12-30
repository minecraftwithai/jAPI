package io.github.minecraftwithai.japi.data;

import com.google.gson.JsonElement;
import io.github.minecraftwithai.japi.api.Conditions;
import io.github.minecraftwithai.japi.api.PowerTypes;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/**
 * {@code data/<mod>/japi/power/<name>.json}: the numbers of a power. What it does is Java, under the name of its type.
 *
 * @param cost     of each use; for one that goes on, of each second
 * @param cooldown in ticks, after the use or after it stops
 * @param waits    whose cooldown it is: the power, or a group of powers that wait together
 * @param tags     the groups it is in, such as fire, for the modifiers
 * @param when     conditions of the player, all of them
 * @param griefing whether it changes the terrain, so that a world may refuse it
 */
public record PowerDefinition(ResourceLocation id, ResourceLocation type, Cast cast, Cost cost, int cooldown,
                              ResourceLocation waits, Set<ResourceLocation> tags, List<ResourceLocation> when,
                              Map<String, LevelValue> values, Optional<Icon> icon, boolean griefing,
                              Effects effects) {
    public enum Cast {
        /** It happens at once. */
        INSTANT,
        /** It goes on while the key is held. */
        CONTINUOUS,
        /** A press starts it and another one stops it. */
        TOGGLE
    }

    /**
     * The effects that jAPI plays, by the names of their files.
     *
     * @param start  on the player, once
     * @param during on the player, for as long as it goes on
     * @param hit    where the mod says that it hit
     */
    public record Effects(Optional<ResourceLocation> start, Optional<ResourceLocation> during, Optional<ResourceLocation> hit) {
        static final Effects NONE = new Effects(Optional.empty(), Optional.empty(), Optional.empty());

        static Effects read(Fields fields, Cast cast) throws DataException {
            Effects effects = new Effects(id(fields, "start"), id(fields, "during"), id(fields, "hit"));
            fields.end();
            if (effects.during.isPresent() && cast == Cast.INSTANT) {
                throw new DataException("'effects.during' is for a power that goes on: continuous or toggle");
            }
            return effects;
        }

        private static Optional<ResourceLocation> id(Fields fields, String name) throws DataException {
            return fields.has(name) ? Optional.of(fields.id(name)) : Optional.empty();
        }
    }

    /** @param definitions to know the reserves of the cost */
    public static PowerDefinition read(ResourceLocation id, JsonElement json, Definitions definitions) throws DataException {
        Fields fields = Fields.of(json, "");
        Map<String, LevelValue> values = new HashMap<>();
        if (fields.has("values")) {
            Fields inside = fields.object("values");
            for (String name : inside.keys()) {
                values.put(name, LevelValue.read(inside, name));
            }
        }
        Cast cast = Cast.valueOf(fields.word("cast", "instant", "instant", "continuous", "toggle").toUpperCase(Locale.ROOT));
        PowerDefinition power = new PowerDefinition(id, fields.id("type"),
                cast,
                fields.has("cost") ? Cost.read(fields.get("cost"), definitions) : Cost.FREE,
                fields.integer("cooldown", 0, 0, 20 * 60 * 60 * 24),
                fields.has("cooldown_group") ? fields.id("cooldown_group") : id,
                fields.has("tags") ? Set.copyOf(fields.ids("tags")) : Set.of(),
                fields.has("when") ? fields.ids("when") : List.of(), Map.copyOf(values),
                Icon.read(fields), fields.bool("griefing", false),
                fields.has("effects") ? Effects.read(fields.object("effects"), cast) : Effects.NONE);
        fields.end();
        if (PowerTypes.get(power.type).isEmpty()) {
            throw new DataException("no mod registered the power type " + power.type + "; there are " + PowerTypes.names());
        }
        for (ResourceLocation condition : power.when) {
            if (!Conditions.exists(condition)) {
                throw new DataException("the condition " + condition + " does not exist; there are " + Conditions.names());
            }
        }
        return power;
    }
}
