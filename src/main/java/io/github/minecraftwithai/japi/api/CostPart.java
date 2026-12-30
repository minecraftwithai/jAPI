package io.github.minecraftwithai.japi.api;

import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * One thing a cost takes. A mod adds its own kinds with {@link CostTypes}.
 *
 * <p>Every part is asked before any is paid. So {@link #missing} must be right: what it accepts,
 * {@link #pay} must be able to take.
 */
public interface CostPart {
    /** What to tell a player that cannot pay; empty for one that can. It takes nothing. */
    Optional<Component> missing(ServerPlayer player, CostContext context);

    void pay(ServerPlayer player, CostContext context);
}
