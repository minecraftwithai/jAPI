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
import net.minecraftforge.registries.ForgeRegistries;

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
                              Map<String, LevelValue> values, Optional<Icon> icon, boolean griefing) {
    public enum Cast {
        /** It happens at once. */
        INSTANT,
        /** It goes on while the key is held. */
        CONTINUOUS,
        /** A press starts it and another one stops it. */
        TOGGLE
    }

    /** @param item whether the id is of an item; if not, it is of a piece of a sheet: {@code mod:sheet/piece} */
    public record Icon(boolean item, ResourceLocation id) {
        static Icon read(Fields fields) throws DataException {
            if (!fields.get("icon").isJsonObject()) {
                ResourceLocation piece = fields.id("icon");
                if (piece.getPath().indexOf('/') < 0) {
                    throw new DataException("'icon' must be a piece, such as \"mod:sheet/piece\", or {\"item\": \"mod:name\"}, not " + piece);
                }
                return new Icon(false, piece);
            }
            Fields inside = fields.object("icon");
            Icon icon = new Icon(true, inside.id("item"));
            inside.end();
            if (!ForgeRegistries.ITEMS.containsKey(icon.id())) {
                throw new DataException("'icon.item': there is no item " + icon.id());
            }
            return icon;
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
        PowerDefinition power = new PowerDefinition(id, fields.id("type"),
                Cast.valueOf(fields.word("cast", "instant", "instant", "continuous", "toggle").toUpperCase(Locale.ROOT)),
                fields.has("cost") ? Cost.read(fields.get("cost"), definitions) : Cost.FREE,
                fields.integer("cooldown", 0, 0, 20 * 60 * 60 * 24),
                fields.has("cooldown_group") ? fields.id("cooldown_group") : id,
                fields.has("tags") ? Set.copyOf(fields.ids("tags")) : Set.of(),
                fields.has("when") ? fields.ids("when") : List.of(), Map.copyOf(values),
                fields.has("icon") ? Optional.of(Icon.read(fields)) : Optional.empty(), fields.bool("griefing", false));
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
