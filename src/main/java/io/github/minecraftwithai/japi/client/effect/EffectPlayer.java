package io.github.minecraftwithai.japi.client.effect;

import io.github.minecraftwithai.japi.client.effect.EffectFiles.Effect;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Makes the bursts of the effects that are playing. */
public final class EffectPlayer {
    private static final List<Playing> PLAYING = new ArrayList<>();

    /** One effect, from its first burst to its last one. */
    private static final class Playing {
        private final ResourceLocation id;
        private final Entity who;
        private final Supplier<Vec3> center;
        private int age;
        private int left;

        /** @param who null for one that stays in its place */
        private Playing(ResourceLocation id, Entity who, Supplier<Vec3> center, int left) {
            this.id = id;
            this.who = who;
            this.center = center;
            this.left = left;
        }

        /** @return false at the end */
        private boolean tick(ClientLevel level) {
            if (left <= 0 || who != null && (who.isRemoved() || who.level() != level)) {
                return false;
            }
            // Read each time: the files may be loaded again while it plays.
            Effect effect = EffectFiles.get(id).orElse(null);
            if (effect == null) {
                return false;
            }
            int every = effect.motion().every();
            if (every == 0 ? age == 0 : age % every == 0) {
                burst(level, effect, center.get());
            }
            age++;
            left--;
            return true;
        }
    }

    private EffectPlayer() {
    }

    /** For {@code ticks}, in one place. */
    public static void play(ResourceLocation effect, Vec3 at, int ticks) {
        PLAYING.add(new Playing(effect, null, () -> at, ticks));
    }

    /** On someone; what is already playing there goes on for the new time. */
    public static void follow(Entity who, ResourceLocation effect, int ticks) {
        for (Playing playing : PLAYING) {
            if (playing.who == who && playing.id.equals(effect)) {
                playing.left = ticks;
                return;
            }
        }
        if (ticks > 0) {
            PLAYING.add(new Playing(effect, who, () -> who.getBoundingBox().getCenter(), ticks));
        }
    }

    public static boolean isOn(Entity who, ResourceLocation effect) {
        return PLAYING.stream().anyMatch(playing -> playing.who == who && playing.id.equals(effect) && playing.left > 0);
    }

    public static void tick() {
        ClientLevel level = Minecraft.getInstance().level;
        PLAYING.removeIf(playing -> !playing.tick(level));
    }

    public static void clear() {
        PLAYING.clear();
    }

    /** The option of the player counts as for the particles of the game: fewer is two in three, minimal is none. */
    private static void burst(ClientLevel level, Effect effect, Vec3 center) {
        Minecraft game = Minecraft.getInstance();
        ParticleStatus status = game.options.particles().get();
        RandomSource random = level.getRandom();
        for (int i = 0; i < effect.motion().count(); i++) {
            if (status == ParticleStatus.ALL || status == ParticleStatus.DECREASED && random.nextInt(3) > 0) {
                game.particleEngine.add(new EffectParticle(level, center, effect));
            }
        }
    }
}
