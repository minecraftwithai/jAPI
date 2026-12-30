package io.github.minecraftwithai.japi.client.effect;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.minecraftwithai.japi.client.effect.EffectFiles.Effect;
import io.github.minecraftwithai.japi.data.EffectMotion;
import io.github.minecraftwithai.japi.data.EffectMotion.Curve;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** One particle of an effect. It goes through blocks, as in the preview. */
final class EffectParticle extends TextureSheetParticle {
    /** Adds light to what is behind it. */
    private static final ParticleRenderType ADDITIVE = new ParticleRenderType() {
        @Override
        public void begin(BufferBuilder builder, TextureManager textures) {
            PARTICLE_SHEET_TRANSLUCENT.begin(builder, textures);
            RenderSystem.depthMask(false);
            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        }

        @Override
        public void end(Tesselator tesselator) {
            tesselator.end();
            RenderSystem.defaultBlendFunc();
            RenderSystem.depthMask(true);
        }

        @Override
        public String toString() {
            return "JAPI_ADDITIVE";
        }
    };

    private final EffectMotion motion;
    private final List<TextureAtlasSprite> images;
    private final Vec3 center;
    /** From the center. */
    private Vec3 place;
    private Vec3 speed;
    private final float spin;
    private final double picked;

    EffectParticle(ClientLevel level, Vec3 center, Effect effect) {
        super(level, center.x, center.y, center.z);
        this.motion = effect.motion();
        this.images = effect.images();
        this.center = center;
        this.place = motion.born(random);
        this.speed = motion.push(place, random);
        this.spin = (float) Math.toRadians(motion.pickSpin(random));
        this.picked = random.nextDouble();
        this.hasPhysics = false;
        setLifetime(motion.pickLife(random));
        move();
        xo = x;
        yo = y;
        zo = z;
        setSprite(images.get(motion.frame(0, lifetime, picked, images.size())));
    }

    private void move() {
        setPos(center.x + place.x, center.y + place.y, center.z + place.z);
    }

    @Override
    public void tick() {
        xo = x;
        yo = y;
        zo = z;
        oRoll = roll;
        if (++age >= lifetime) {
            remove();
            return;
        }
        speed = motion.fall(speed);
        place = motion.turn(place.add(speed));
        speed = motion.slow(speed);
        roll += spin;
        move();
        setSprite(images.get(motion.frame(age, lifetime, picked, images.size())));
    }

    /** How much of its life it lived, from 0 to 1. The place on the screen is between the last tick and this one. */
    private double life(float partialTick) {
        return Mth.clamp((age - 1 + partialTick) / Math.max(lifetime - 1, 1), 0, 1);
    }

    @Override
    public void render(VertexConsumer buffer, Camera camera, float partialTick) {
        double life = life(partialTick);
        List<Curve> tint = motion.tint();
        if (!tint.isEmpty()) {
            setColor((float) tint.get(0).value(life), (float) tint.get(1).value(life), (float) tint.get(2).value(life));
        }
        double opacity = motion.alpha().value(life);
        setAlpha(motion.blend() == EffectMotion.Blend.CUTOUT && opacity > 0 ? 1 : (float) opacity);
        super.render(buffer, camera, partialTick);
    }

    /** Half of a side. At the size 1, a pixel of the image is as large as one of a block. */
    @Override
    public float getQuadSize(float partialTick) {
        return (float) motion.scale().value(life(partialTick)) * sprite.contents().width() / 32;
    }

    @Override
    protected int getLightColor(float partialTick) {
        return motion.glow() ? LightTexture.FULL_BRIGHT : super.getLightColor(partialTick);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return switch (motion.blend()) {
            case CUTOUT -> ParticleRenderType.PARTICLE_SHEET_OPAQUE;
            case TRANSLUCENT -> ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
            case ADDITIVE -> ADDITIVE;
        };
    }
}
