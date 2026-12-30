package io.github.minecraftwithai.japi.network;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import io.github.minecraftwithai.japi.data.Definitions;
import io.github.minecraftwithai.japi.data.Definitions.Kind;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

/** The files the server accepted, for the client to read by the same rules. */
record DefinitionsMessage(Map<Kind, Map<ResourceLocation, JsonElement>> files) {
    void write(FriendlyByteBuf buffer) {
        // As bytes: a string of the game stops at 32767 characters.
        buffer.writeMap(files, FriendlyByteBuf::writeEnum, (to, some) -> to.writeMap(some,
                FriendlyByteBuf::writeResourceLocation,
                (inside, json) -> inside.writeByteArray(json.toString().getBytes(StandardCharsets.UTF_8))));
    }

    static DefinitionsMessage read(FriendlyByteBuf buffer) {
        return new DefinitionsMessage(buffer.readMap(from -> from.readEnum(Kind.class), from -> from.readMap(
                FriendlyByteBuf::readResourceLocation,
                inside -> JsonParser.parseString(new String(inside.readByteArray(), StandardCharsets.UTF_8)))));
    }

    Definitions definitions() {
        return Definitions.read(files, (file, problem) ->
                LogUtils.getLogger().error("The server sent {}, which this client cannot read: {}", file, problem));
    }
}
