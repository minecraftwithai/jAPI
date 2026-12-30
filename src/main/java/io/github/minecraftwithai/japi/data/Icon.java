package io.github.minecraftwithai.japi.data;

import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * What a power, a node or a mastery looks like in the screens.
 *
 * @param item whether the id is of an item; if not, it is of a piece of a sheet: {@code mod:sheet/piece}
 */
public record Icon(boolean item, ResourceLocation id) {
    static Optional<Icon> read(Fields fields) throws DataException {
        if (!fields.has("icon")) {
            return Optional.empty();
        }
        if (!fields.get("icon").isJsonObject()) {
            ResourceLocation piece = fields.id("icon");
            if (piece.getPath().indexOf('/') < 0) {
                throw new DataException("'icon' must be a piece, such as \"mod:sheet/piece\", or {\"item\": \"mod:name\"}, not " + piece);
            }
            return Optional.of(new Icon(false, piece));
        }
        Fields inside = fields.object("icon");
        Icon icon = new Icon(true, inside.id("item"));
        inside.end();
        if (!ForgeRegistries.ITEMS.containsKey(icon.id())) {
            throw new DataException("'icon.item': there is no item " + icon.id());
        }
        return Optional.of(icon);
    }
}
