package io.github.minecraftwithai.japi;

import io.github.minecraftwithai.japi.api.Combat;
import io.github.minecraftwithai.japi.api.Conditions;
import io.github.minecraftwithai.japi.api.Modifiers;
import io.github.minecraftwithai.japi.api.Powers;
import io.github.minecraftwithai.japi.api.Reserves;
import io.github.minecraftwithai.japi.api.Stat;
import io.github.minecraftwithai.japi.data.DefinitionLoader;
import io.github.minecraftwithai.japi.data.ReserveDefinition;
import io.github.minecraftwithai.japi.network.JapiNetwork;
import io.github.minecraftwithai.japi.progress.PlayerData;
import io.github.minecraftwithai.japi.progress.PlayerReserves;
import java.util.List;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** What passes with time for each player: timers, recovery and the messages to the client. */
@Mod.EventBusSubscriber(modid = JapiMod.ID)
final class PlayerTicks {
    private PlayerTicks() {
    }

    @SubscribeEvent
    static void onTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        PlayerData.of(player).ifPresent(data -> {
            data.timers().tick();
            if (player.tickCount % 20 == 0 && player.isAlive()) {
                recover(player, data);
            }
            Powers.tick(player);
            // One message of each kind for everything that changed in the tick.
            if (data.takeGrowthChanged()) {
                JapiNetwork.sendGrowth(player, data);
            }
            if (data.takeStatusChanged()) {
                JapiNetwork.sendStatus(player, data);
            }
            if (player.tickCount % 10 == 0) {
                Modifiers modifiers = Modifiers.of(player);
                if (data.takeModifiersChanged(modifiers)) {
                    JapiNetwork.sendModifiers(player, modifiers);
                }
            }
        });
    }

    /** One second of recovery, for every reserve that is awake. */
    private static void recover(ServerPlayer player, PlayerData data) {
        List<ResourceLocation> awake = Reserves.all(player);
        if (awake.isEmpty()) {
            return;
        }
        Modifiers modifiers = Modifiers.of(player);
        for (ResourceLocation id : awake) {
            ReserveDefinition reserve = DefinitionLoader.current().reserve(id).orElseThrow();
            double amount = PlayerReserves.recovery(reserve, condition -> Conditions.test(condition, player));
            if (amount > 0) {
                amount = modifiers.apply(Stat.RESERVE_RECOVERY, amount, id) * JapiConfig.recovery();
                for (ResourceLocation key : reserve.keyed() ? data.reserves().keys(id) : Set.of(id)) {
                    Reserves.restore(player, id, key, amount);
                }
            }
        }
    }

    /**
     * A hit is a fight for both sides, if someone gave it: falling, burning and starving are not. It is heard before
     * the armor, because a hit that the armor stops is a fight too.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onHurt(LivingHurtEvent event) {
        LivingEntity hurt = event.getEntity();
        Entity attacker = event.getSource().getEntity();
        if (event.getAmount() <= 0 || !(attacker instanceof LivingEntity) || attacker == hurt) {
            return;
        }
        for (Entity side : List.of(hurt, attacker)) {
            if (side instanceof ServerPlayer player && PlayerData.of(player).isPresent()) {
                Combat.fight(player);
            }
        }
    }
}
