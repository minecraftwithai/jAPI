package io.github.minecraftwithai.japi.api;

import io.github.minecraftwithai.japi.network.EffectMessage;
import io.github.minecraftwithai.japi.network.JapiNetwork;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Plays the particle effects of the files, {@code assets/<mod>/particle_motion/<name>.json}, for who is near. The
 * server only says which one and where: the particles are of each client, which may show fewer or none.
 */
public final class Effects {
    private Effects() {
    }

    /** Plays it once: one burst. */
    public static void play(ServerLevel level, ResourceLocation effect, Vec3 at) {
        play(level, effect, at, 1);
    }

    /** Plays it for a time, in ticks, with as many bursts as its file says. */
    public static void play(ServerLevel level, ResourceLocation effect, Vec3 at, int ticks) {
        JapiNetwork.sendNear(level, at, EffectMessage.at(effect, at, ticks));
    }

    /**
     * Plays it for a time on the middle of someone, wherever they go. Asked again before the end, it goes on for the
     * new time, with no jump.
     */
    public static void follow(Entity who, ResourceLocation effect, int ticks) {
        JapiNetwork.sendTracking(who, EffectMessage.on(effect, who, ticks));
    }

    /** Ends what {@link #follow} began. The particles that are already out live their life. */
    public static void stop(Entity who, ResourceLocation effect) {
        follow(who, effect, 0);
    }
}
