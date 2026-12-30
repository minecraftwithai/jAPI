package io.github.minecraftwithai.japi.api.event;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;

/** The stored level of a mastery changed, by one or by many. On the Forge bus and only in the server. */
public final class MasteryLevelEvent extends PlayerEvent {
    private final ServerPlayer player;
    private final ResourceLocation mastery;
    private final int oldLevel;
    private final int newLevel;

    public MasteryLevelEvent(ServerPlayer player, ResourceLocation mastery, int oldLevel, int newLevel) {
        super(player);
        this.player = player;
        this.mastery = mastery;
        this.oldLevel = oldLevel;
        this.newLevel = newLevel;
    }

    @Override
    public ServerPlayer getEntity() {
        return player;
    }

    public ResourceLocation mastery() {
        return mastery;
    }

    public int oldLevel() {
        return oldLevel;
    }

    public int newLevel() {
        return newLevel;
    }
}
