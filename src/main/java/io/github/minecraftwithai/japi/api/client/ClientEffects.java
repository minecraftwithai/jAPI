package io.github.minecraftwithai.japi.api.client;

import io.github.minecraftwithai.japi.client.effect.EffectPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Plays effects only on this client, for what the server does not need to know of. */
public final class ClientEffects {
    private ClientEffects() {
    }

    public static void play(ResourceLocation effect, Vec3 at, int ticks) {
        EffectPlayer.play(effect, at, ticks);
    }

    /** Asked again before the end, it goes on for the new time. */
    public static void follow(Entity who, ResourceLocation effect, int ticks) {
        EffectPlayer.follow(who, effect, ticks);
    }
}
