package io.github.minecraftwithai.japi.api.event;

import io.github.minecraftwithai.japi.api.PowerUse;
import io.github.minecraftwithai.japi.api.StopReason;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.Cancelable;

/** Something about a power, on the Forge bus and only in the server. */
public abstract class PowerEvent extends PlayerEvent {
    private final PowerUse use;

    protected PowerEvent(PowerUse use) {
        super(use.player());
        this.use = use;
    }

    @Override
    public ServerPlayer getEntity() {
        return use.player();
    }

    public PowerUse use() {
        return use;
    }

    /** Everything was checked and nothing was taken. Canceling it leaves everything as it was. */
    @Cancelable
    public static class Using extends PowerEvent {
        public Using(PowerUse use) {
            super(use);
        }
    }

    /** It was paid and happened, or began. The place to give experience. */
    public static class Used extends PowerEvent {
        public Used(PowerUse use) {
            super(use);
        }
    }

    /** One that was going on ended. */
    public static class Stopped extends PowerEvent {
        private final StopReason reason;

        public Stopped(PowerUse use, StopReason reason) {
            super(use);
            this.reason = reason;
        }

        public StopReason reason() {
            return reason;
        }
    }
}
