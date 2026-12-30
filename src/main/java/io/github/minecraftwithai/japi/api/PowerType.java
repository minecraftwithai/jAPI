package io.github.minecraftwithai.japi.api;

import java.util.Optional;
import net.minecraft.network.chat.Component;

/**
 * What a power does in the world. Only in the server, and only after jAPI checked and took the cost. Several power files
 * may use the same type with other numbers.
 */
@FunctionalInterface
public interface PowerType {
    /**
     * What only the mod knows, asked before anything is taken: there is a target, there is room. It is also the place to
     * tell the cost its numbers, with {@link PowerUse#with}. It must change nothing in the world.
     *
     * @return why it cannot be used, for the player to read
     */
    default Optional<Component> refuse(PowerUse use) {
        return Optional.empty();
    }

    /** The use, or the beginning of one that goes on. */
    void start(PowerUse use);

    /** Each tick of one that goes on, from the one after the start. @return false to end it */
    default boolean tick(PowerUse use) {
        return true;
    }

    /** The end of one that goes on, whatever the reason: undo here what {@link #start} did. */
    default void stop(PowerUse use, StopReason reason) {
    }
}
