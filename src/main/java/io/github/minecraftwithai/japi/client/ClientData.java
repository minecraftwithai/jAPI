package io.github.minecraftwithai.japi.client;

import io.github.minecraftwithai.japi.api.Modifiers;
import io.github.minecraftwithai.japi.data.Definitions;
import io.github.minecraftwithai.japi.progress.PlayerData;
import net.minecraft.nbt.CompoundTag;

/**
 * What the server told this client. It has no class of the client game, so the server may load it; it only stays
 * empty there. It is not in the player because the game makes another player on each death and dimension.
 */
public final class ClientData {
    private static final PlayerData PLAYER = new PlayerData();
    private static Definitions definitions = Definitions.EMPTY;
    private static Modifiers modifiers = Modifiers.NONE;

    private ClientData() {
    }

    public static PlayerData player() {
        return PLAYER;
    }

    public static Definitions definitions() {
        return definitions;
    }

    public static Modifiers modifiers() {
        return modifiers;
    }

    public static void setDefinitions(Definitions received) {
        definitions = received;
    }

    public static void setModifiers(Modifiers received) {
        modifiers = received;
    }

    /** On leaving a world: the next one has other rules and another player. */
    static void clear() {
        definitions = Definitions.EMPTY;
        modifiers = Modifiers.NONE;
        PLAYER.load(new CompoundTag());
        PLAYER.loadStatus(new CompoundTag());
    }
}
