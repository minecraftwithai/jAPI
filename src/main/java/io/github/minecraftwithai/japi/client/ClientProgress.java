package io.github.minecraftwithai.japi.client;

import io.github.minecraftwithai.japi.data.Definitions;
import io.github.minecraftwithai.japi.progress.PlayerProgress;
import net.minecraft.nbt.CompoundTag;

/**
 * What the server told this client. It has no class of the client game, so the server may load it; it only stays
 * empty there. It is not in the player because the game makes another player on each death and dimension.
 */
public final class ClientProgress {
    private static Definitions definitions = Definitions.EMPTY;
    private static final PlayerProgress PROGRESS = new PlayerProgress();

    private ClientProgress() {
    }

    public static Definitions definitions() {
        return definitions;
    }

    public static PlayerProgress progress() {
        return PROGRESS;
    }

    public static void setDefinitions(Definitions received) {
        definitions = received;
    }

    public static void setProgress(CompoundTag received) {
        PROGRESS.load(received);
    }

    /** On leaving a world: the next one has other rules and another player. */
    public static void clear() {
        definitions = Definitions.EMPTY;
        PROGRESS.load(new CompoundTag());
    }
}
