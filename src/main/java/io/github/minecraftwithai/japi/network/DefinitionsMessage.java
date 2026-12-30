package io.github.minecraftwithai.japi.network;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import io.github.minecraftwithai.japi.data.Definitions;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

/** The files the server accepted, for the client to read by the same rules. */
record DefinitionsMessage(Map<ResourceLocation, JsonElement> paths, Map<ResourceLocation, JsonElement> masteries) {
    DefinitionsMessage(Definitions definitions) {
        this(definitions.pathFiles(), definitions.masteryFiles());
    }

    void write(FriendlyByteBuf buffer) {
        write(buffer, paths);
        write(buffer, masteries);
    }

    static DefinitionsMessage read(FriendlyByteBuf buffer) {
        return new DefinitionsMessage(files(buffer), files(buffer));
    }

    Definitions definitions() {
        return Definitions.read(paths, masteries, (file, problem) ->
                LogUtils.getLogger().error("The server sent {}, which this client cannot read: {}", file, problem));
    }

    private static void write(FriendlyByteBuf buffer, Map<ResourceLocation, JsonElement> files) {
        // As bytes: a string of the game stops at 32767 characters.
        buffer.writeMap(files, FriendlyByteBuf::writeResourceLocation,
                (to, json) -> to.writeByteArray(json.toString().getBytes(StandardCharsets.UTF_8)));
    }

    private static Map<ResourceLocation, JsonElement> files(FriendlyByteBuf buffer) {
        return buffer.readMap(FriendlyByteBuf::readResourceLocation,
                from -> JsonParser.parseString(new String(from.readByteArray(), StandardCharsets.UTF_8)));
    }
}
