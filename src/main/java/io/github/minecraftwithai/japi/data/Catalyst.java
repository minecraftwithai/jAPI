package io.github.minecraftwithai.japi.data;

import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.world.entity.player.Player;

/**
 * What learning a node takes. An item, a list of items that go together, or {@code {"any": [...]}} with the ways of
 * paying, each one an item or a list.
 *
 * @param ways at least one
 */
public record Catalyst(List<ItemList> ways) {
    static Catalyst read(JsonElement json, String where) throws DataException {
        if (!json.isJsonObject() || !json.getAsJsonObject().has("any")) {
            return new Catalyst(List.of(ItemList.read(json, where)));
        }
        Fields fields = Fields.of(json, where);
        JsonElement any = fields.get("any");
        fields.end();
        if (!any.isJsonArray() || any.getAsJsonArray().isEmpty()) {
            throw new DataException("'" + where + ".any' must be a list with at least one value");
        }
        List<ItemList> ways = new ArrayList<>();
        for (JsonElement way : any.getAsJsonArray()) {
            ways.add(ItemList.read(way, where + ".any"));
        }
        return new Catalyst(List.copyOf(ways));
    }

    /** The first way the player can pay. */
    public Optional<ItemList> affordable(Player player) {
        return ways.stream().filter(way -> way.missing(player).isEmpty()).findFirst();
    }
}
