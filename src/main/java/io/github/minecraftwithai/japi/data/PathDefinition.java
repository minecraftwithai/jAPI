package io.github.minecraftwithai.japi.data;

import com.google.gson.JsonElement;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * {@code data/<mod>/japi/path/<name>.json}: what a player becomes.
 *
 * @param masteries in the order of who has not chosen one yet
 * @param exclusive whether it refuses to live with other paths
 */
public record PathDefinition(ResourceLocation id, List<ResourceLocation> masteries, boolean exclusive) {
    public static PathDefinition read(ResourceLocation id, JsonElement json) throws DataException {
        Fields fields = Fields.of(json, "");
        PathDefinition path = new PathDefinition(id, fields.ids("masteries"), fields.bool("exclusive", false));
        fields.end();
        return path;
    }

    public Component name() {
        return Component.translatable(Util.makeDescriptionId("path", id));
    }
}
