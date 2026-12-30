package io.github.minecraftwithai.japi.api.event;

import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.Cancelable;

/** Something about a path of a player, on the Forge bus and only in the server. */
public abstract class PathEvent extends PlayerEvent {
    private final ServerPlayer player;
    private final ResourceLocation path;

    protected PathEvent(ServerPlayer player, ResourceLocation path) {
        super(player);
        this.player = player;
        this.path = path;
    }

    @Override
    public ServerPlayer getEntity() {
        return player;
    }

    public ResourceLocation path() {
        return path;
    }

    /** Before the player enters. Canceling it leaves everything as it was. */
    @Cancelable
    public static class Entering extends PathEvent {
        public Entering(ServerPlayer player, ResourceLocation path) {
            super(player, path);
        }
    }

    public static class Entered extends PathEvent {
        public Entered(ServerPlayer player, ResourceLocation path) {
            super(player, path);
        }
    }

    /** The path sleeps now. */
    public static class Left extends PathEvent {
        public Left(ServerPlayer player, ResourceLocation path) {
            super(player, path);
        }
    }

    /** The masteries changed position, and with it their caps. */
    public static class Reordered extends PathEvent {
        private final List<ResourceLocation> oldOrder;
        private final List<ResourceLocation> newOrder;

        public Reordered(ServerPlayer player, ResourceLocation path, List<ResourceLocation> oldOrder,
                         List<ResourceLocation> newOrder) {
            super(player, path);
            this.oldOrder = oldOrder;
            this.newOrder = newOrder;
        }

        public List<ResourceLocation> oldOrder() {
            return oldOrder;
        }

        public List<ResourceLocation> newOrder() {
            return newOrder;
        }
    }
}
