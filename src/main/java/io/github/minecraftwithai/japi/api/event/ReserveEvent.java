package io.github.minecraftwithai.japi.api.event;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;

/** A reserve got to one of its ends. On the Forge bus and only in the server. */
public abstract class ReserveEvent extends PlayerEvent {
    private final ServerPlayer player;
    private final ResourceLocation reserve;
    private final ResourceLocation key;

    protected ReserveEvent(ServerPlayer player, ResourceLocation reserve, ResourceLocation key) {
        super(player);
        this.player = player;
        this.reserve = reserve;
        this.key = key;
    }

    @Override
    public ServerPlayer getEntity() {
        return player;
    }

    public ResourceLocation reserve() {
        return reserve;
    }

    /** The thing it is for, in a keyed reserve; in the others, the reserve itself. */
    public ResourceLocation key() {
        return key;
    }

    /** Nothing is left to use: the mana is over, or the heat is at the top. */
    public static class Exhausted extends ReserveEvent {
        public Exhausted(ServerPlayer player, ResourceLocation reserve, ResourceLocation key) {
            super(player, reserve, key);
        }
    }

    /** It is back at rest: the mana is full, or the heat is gone. */
    public static class Rested extends ReserveEvent {
        public Rested(ServerPlayer player, ResourceLocation reserve, ResourceLocation key) {
            super(player, reserve, key);
        }
    }
}
