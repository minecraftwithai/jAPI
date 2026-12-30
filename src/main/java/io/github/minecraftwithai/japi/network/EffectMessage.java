package io.github.minecraftwithai.japi.network;

import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * An effect to play: on a place or on someone.
 *
 * @param ticks for how long; 0 ends the one that is on someone
 */
public record EffectMessage(ResourceLocation effect, Optional<Vec3> at, OptionalInt on, int ticks) {
    public static EffectMessage at(ResourceLocation effect, Vec3 at, int ticks) {
        return new EffectMessage(effect, Optional.of(at), OptionalInt.empty(), ticks);
    }

    public static EffectMessage on(ResourceLocation effect, Entity who, int ticks) {
        return new EffectMessage(effect, Optional.empty(), OptionalInt.of(who.getId()), ticks);
    }

    void write(FriendlyByteBuf buffer) {
        buffer.writeResourceLocation(effect).writeVarInt(ticks).writeBoolean(at.isPresent());
        at.ifPresentOrElse(place -> buffer.writeDouble(place.x).writeDouble(place.y).writeDouble(place.z),
                () -> buffer.writeVarInt(on.orElseThrow()));
    }

    static EffectMessage read(FriendlyByteBuf buffer) {
        ResourceLocation effect = buffer.readResourceLocation();
        int ticks = buffer.readVarInt();
        return buffer.readBoolean()
                ? new EffectMessage(effect, Optional.of(new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble())), OptionalInt.empty(), ticks)
                : new EffectMessage(effect, Optional.empty(), OptionalInt.of(buffer.readVarInt()), ticks);
    }
}
