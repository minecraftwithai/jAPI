package io.github.minecraftwithai.japi.api;

import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;

/**
 * What came out of using a power. If it is not done, nothing was taken.
 *
 * @param reasons what to show to the player; empty when it is done
 */
public record UseResult(Kind kind, List<Component> reasons) {
    public enum Kind {
        DONE,
        /** No data file has the node, or it teaches no power. */
        NO_POWER,
        NOT_IN_PATH,
        NOT_PREPARED,
        /** Prepared, but the level is too low now. */
        SEALED,
        /** Dead, or only watching. */
        UNABLE,
        /** The path asks for an item in the hand. */
        NO_FOCUS,
        ALREADY_ON,
        COOLDOWN,
        /** A condition of the file, or one of the mod. */
        CONDITION,
        /** The world does not let powers change the terrain. */
        WORLD_RULE,
        COST,
        /** A mod canceled the event. */
        CANCELED
    }

    static final UseResult DONE = new UseResult(Kind.DONE, List.of());

    static UseResult of(Kind kind, Object... values) {
        return new UseResult(kind, List.of(Component.translatable("japi.use." + kind.name().toLowerCase(Locale.ROOT), values)));
    }

    public boolean done() {
        return kind == Kind.DONE;
    }
}
