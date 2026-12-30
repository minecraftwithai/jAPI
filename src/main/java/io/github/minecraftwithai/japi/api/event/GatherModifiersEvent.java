package io.github.minecraftwithai.japi.api.event;

import io.github.minecraftwithai.japi.api.Modifier;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;

/**
 * jAPI asks which modifiers a player has now. Look at the player (what is worn, held or prepared) and add them.
 *
 * <p>It is posted often, so answer quickly. While it runs, {@link io.github.minecraftwithai.japi.api.Modifiers#of} is
 * empty for the player: a modifier cannot depend on another. On the Forge bus and only in the server.
 */
public final class GatherModifiersEvent extends PlayerEvent {
    private final ServerPlayer player;
    private final List<Modifier> found;

    public GatherModifiersEvent(ServerPlayer player, List<Modifier> found) {
        super(player);
        this.player = player;
        this.found = found;
    }

    @Override
    public ServerPlayer getEntity() {
        return player;
    }

    public void add(Modifier modifier) {
        found.add(modifier);
    }
}
