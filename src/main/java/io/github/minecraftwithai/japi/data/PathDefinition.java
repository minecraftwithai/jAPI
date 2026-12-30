package io.github.minecraftwithai.japi.data;

import com.google.gson.JsonElement;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.Util;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * {@code data/<mod>/japi/path/<name>.json}: what a player becomes.
 *
 * @param masteries     in the order of who has not chosen one yet
 * @param exclusive     whether it refuses to live with other paths
 * @param slots         how many places the bar has; empty is no limit
 * @param collects      how many nodes may be collected in a day; empty is no limit
 * @param bar           the screen file of its bar, {@code gui_screens/<name>.json}; empty is the one of jAPI
 * @param focus         the item to be held for the bar to show and the keys to work
 * @param tree          the screen file of its tree
 * @param treeDetails   the screen file of the text of a node
 * @param treeAnywhere  whether the key opens the tree to change it, and not only to read it
 * @param combatSeconds how long a fight lasts after the last hit; empty uses the server configuration
 */
public record PathDefinition(ResourceLocation id, List<ResourceLocation> masteries, boolean exclusive,
                             OptionalInt slots, OptionalInt collects, OptionalInt combatSeconds,
                             Optional<ResourceLocation> bar, Optional<Ingredient> focus,
                             Optional<ResourceLocation> tree, Optional<ResourceLocation> treeDetails, boolean treeAnywhere) {
    public static PathDefinition read(ResourceLocation id, JsonElement json) throws DataException {
        Fields fields = Fields.of(json, "");
        PathDefinition path = new PathDefinition(id, fields.ids("masteries"), fields.bool("exclusive", false),
                limit(fields, "slots", 100), limit(fields, "collects_per_day", 1000), limit(fields, "combat_seconds", 3600),
                screen(fields, "bar"),
                fields.has("focus") ? Optional.of(ItemList.ingredient(fields.get("focus"), "focus")) : Optional.empty(),
                screen(fields, "tree"), screen(fields, "tree_details"), fields.bool("tree_anywhere", false));
        fields.end();
        return path;
    }

    private static Optional<ResourceLocation> screen(Fields fields, String name) throws DataException {
        return fields.has(name) ? Optional.of(fields.id(name)) : Optional.empty();
    }

    private static OptionalInt limit(Fields fields, String name, int max) throws DataException {
        return fields.has(name) ? OptionalInt.of(fields.integer(name, 0, 0, max)) : OptionalInt.empty();
    }

    public Component name() {
        return Component.translatable(Util.makeDescriptionId("path", id));
    }
}
