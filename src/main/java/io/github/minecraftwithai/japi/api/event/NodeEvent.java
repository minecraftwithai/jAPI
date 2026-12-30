package io.github.minecraftwithai.japi.api.event;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.Cancelable;

/** Something about a node of the tree, on the Forge bus and only in the server. */
public abstract class NodeEvent extends PlayerEvent {
    private final ServerPlayer player;
    private final ResourceLocation node;

    protected NodeEvent(ServerPlayer player, ResourceLocation node) {
        super(player);
        this.player = player;
        this.node = node;
    }

    @Override
    public ServerPlayer getEntity() {
        return player;
    }

    public ResourceLocation node() {
        return node;
    }

    public static class Discovered extends NodeEvent {
        public Discovered(ServerPlayer player, ResourceLocation node) {
            super(player, node);
        }
    }

    /** Before the catalyst is taken. Canceling it leaves everything as it was. */
    @Cancelable
    public static class Learning extends NodeEvent {
        public Learning(ServerPlayer player, ResourceLocation node) {
            super(player, node);
        }
    }

    /** It comes twice for a node that was weak and became whole. */
    public static class Learned extends NodeEvent {
        private final boolean weak;

        public Learned(ServerPlayer player, ResourceLocation node, boolean weak) {
            super(player, node);
            this.weak = weak;
        }

        public boolean weak() {
            return weak;
        }
    }

    public static class Prepared extends NodeEvent {
        public Prepared(ServerPlayer player, ResourceLocation node) {
            super(player, node);
        }
    }

    /** The points came back: what the node gave must stop. */
    public static class Collected extends NodeEvent {
        private final boolean forced;

        public Collected(ServerPlayer player, ResourceLocation node, boolean forced) {
            super(player, node);
            this.forced = forced;
        }

        /** Whether it was because the points or the bar no longer fit, and not by choice. */
        public boolean forced() {
            return forced;
        }
    }
}
