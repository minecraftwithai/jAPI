package io.github.minecraftwithai.japi.testmod;

import io.github.minecraftwithai.japi.api.PowerType;
import io.github.minecraftwithai.japi.api.PowerTypes;
import io.github.minecraftwithai.japi.api.PowerUse;
import io.github.minecraftwithai.japi.api.StopReason;
import io.github.minecraftwithai.japi.api.WorldRules;
import java.util.Comparator;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** What the powers of the mage and of the smith do. */
final class TestPowers {
    private TestPowers() {
    }

    static void register() {
        PowerTypes.register(TestMod.id("effect"), new Effect());
        PowerTypes.register(TestMod.id("hurt"), new Hurt());
        PowerTypes.register(TestMod.id("repair"), new Repair());
        PowerTypes.register(TestMod.id("dig"), use ->
                WorldRules.breakBlock(use.player(), use.player().blockPosition().below(), false));
    }

    /** The player glows while it is on. */
    private static final class Effect implements PowerType {
        @Override
        public void start(PowerUse use) {
            use.player().addEffect(new MobEffectInstance(MobEffects.GLOWING, MobEffectInstance.INFINITE_DURATION));
        }

        @Override
        public void stop(PowerUse use, StopReason reason) {
            use.player().removeEffect(MobEffects.GLOWING);
        }
    }

    /** Hurts who is nearest, and costs more from far. */
    private static final class Hurt implements PowerType {
        private static Optional<LivingEntity> target(PowerUse use) {
            return use.level().getEntitiesOfClass(LivingEntity.class, use.player().getBoundingBox().inflate(use.value("range", 4)),
                            other -> other != use.player() && WorldRules.canHarm(use.player(), other)).stream()
                    .min(Comparator.comparingDouble(use.player()::distanceTo));
        }

        @Override
        public Optional<Component> refuse(PowerUse use) {
            Optional<LivingEntity> target = target(use);
            target.ifPresent(found -> use.with("distance", Math.floor(use.player().distanceTo(found))));
            return target.isPresent() ? Optional.empty() : Optional.of(Component.translatable("japi_test.no_target"));
        }

        @Override
        public void start(PowerUse use) {
            target(use).ifPresent(found -> {
                found.hurt(use.player().damageSources().indirectMagic(use.player(), use.player()), (float) use.value("strength", 1));
                use.hit(found);
            });
        }
    }

    /** Mends what is in the hand. */
    private static final class Repair implements PowerType {
        @Override
        public Optional<Component> refuse(PowerUse use) {
            return use.player().getMainHandItem().isDamaged() ? Optional.empty()
                    : Optional.of(Component.translatable("japi_test.nothing_to_repair"));
        }

        @Override
        public void start(PowerUse use) {
            ItemStack held = use.player().getMainHandItem();
            held.setDamageValue(held.getDamageValue() - (int) use.value("strength", 1));
        }
    }
}
