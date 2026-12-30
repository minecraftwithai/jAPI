package io.github.minecraftwithai.japi.network;

import io.github.minecraftwithai.japi.api.Modifier;
import io.github.minecraftwithai.japi.api.Modifiers;
import io.github.minecraftwithai.japi.api.Stat;
import net.minecraft.network.FriendlyByteBuf;

/** The modifiers of the player, so that the screen shows the cost that will be paid. */
record ModifiersMessage(Modifiers modifiers) {
    void write(FriendlyByteBuf buffer) {
        buffer.writeCollection(modifiers.all(), (to, modifier) -> {
            to.writeResourceLocation(modifier.origin());
            to.writeResourceLocation(modifier.group());
            to.writeEnum(modifier.stat());
            to.writeBoolean(modifier.percent());
            to.writeDouble(modifier.amount());
            to.writeOptional(modifier.target(), FriendlyByteBuf::writeResourceLocation);
            to.writeVarInt(modifier.priority());
        });
    }

    static ModifiersMessage read(FriendlyByteBuf buffer) {
        return new ModifiersMessage(new Modifiers(buffer.readList(from -> new Modifier(from.readResourceLocation(),
                from.readResourceLocation(), from.readEnum(Stat.class), from.readBoolean(), from.readDouble(),
                from.readOptional(FriendlyByteBuf::readResourceLocation), from.readVarInt()))));
    }
}
