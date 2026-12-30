package io.github.minecraftwithai.japi.data;

import com.google.gson.JsonElement;
import java.util.List;
import java.util.OptionalInt;
import net.minecraft.Util;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * {@code data/<mod>/japi/path/<name>.json}: what a player becomes.
 *
 * @param masteries     in the order of who has not chosen one yet
 * @param exclusive     whether it refuses to live with other paths
 * @param combatSeconds how long a fight lasts after the last hit; empty uses the server configuration
 */
public record PathDefinition(ResourceLocation id, List<ResourceLocation> masteries, boolean exclusive,
                             OptionalInt combatSeconds) {
    public static PathDefinition read(ResourceLocation id, JsonElement json) throws DataException {
        Fields fields = Fields.of(json, "");
        PathDefinition path = new PathDefinition(id, fields.ids("masteries"), fields.bool("exclusive", false),
                fields.has("combat_seconds") ? OptionalInt.of(fields.integer("combat_seconds", 0, 0, 3600)) : OptionalInt.empty());
        fields.end();
        return path;
    }

    public Component name() {
        return Component.translatable(Util.makeDescriptionId("path", id));
    }
}
