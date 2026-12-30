package io.github.minecraftwithai.japi.api;

import io.github.minecraftwithai.japi.api.event.MasteryLevelEvent;
import io.github.minecraftwithai.japi.api.event.PathEvent;
import io.github.minecraftwithai.japi.client.ClientProgress;
import io.github.minecraftwithai.japi.data.DefinitionLoader;
import io.github.minecraftwithai.japi.data.Definitions;
import io.github.minecraftwithai.japi.data.PathDefinition;
import io.github.minecraftwithai.japi.progress.Clock;
import io.github.minecraftwithai.japi.progress.PlayerProgress;
import io.github.minecraftwithai.japi.progress.ProgressCapability;
import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.MinecraftForge;

/**
 * The door of a mod to paths, masteries, levels and experience.
 *
 * <p>Reading works on both sides; a client only knows its own player, and for the others the answer is that of
 * someone in no path. Changing takes a {@link ServerPlayer}, because only the server decides.
 */
public final class Progression {
    private Progression() {
    }

    // Reading

    public static boolean isIn(Player player, ResourceLocation path) {
        return read(player, (progress, definitions) -> progress.isIn(definitions, path)).orElse(false);
    }

    /** The paths the player is in now. The ones that sleep are not here. */
    public static List<ResourceLocation> paths(Player player) {
        return read(player, (progress, definitions) ->
                progress.activePaths(definitions).stream().map(PathDefinition::id).toList()).orElse(List.of());
    }

    /** The masteries of a path, from the first position to the last. Empty if no data file has the path. */
    public static List<ResourceLocation> order(Player player, ResourceLocation path) {
        return read(player, (progress, definitions) -> definitions.path(path).map(progress::order).orElse(List.of()))
                .orElse(List.of());
    }

    public static Optional<MasteryView> mastery(Player player, ResourceLocation mastery) {
        return read(player, (progress, definitions) -> progress.mastery(definitions, mastery)).flatMap(view -> view);
    }

    /** The level that counts for rules: 0 for who is not in the path. */
    public static int activeLevel(Player player, ResourceLocation mastery) {
        return mastery(player, mastery).map(MasteryView::activeLevel).orElse(0);
    }

    // Changing

    /** Enters with the order the player had before, or the one of the path file. */
    public static PathResult enter(ServerPlayer player, ResourceLocation path) {
        return enter(player, path, List.of());
    }

    /** @param order every mastery of the path once, from the first position to the last */
    public static PathResult enter(ServerPlayer player, ResourceLocation path, List<ResourceLocation> order) {
        PlayerProgress progress = progress(player);
        PathResult result = progress.canEnter(definitions(), path, order);
        if (!result.done()) {
            return result;
        }
        if (MinecraftForge.EVENT_BUS.post(new PathEvent.Entering(player, path))) {
            return PathResult.CANCELED;
        }
        // Asked again: who heard the event may have changed the player.
        result = progress.enter(definitions(), path, order);
        if (result.done()) {
            MinecraftForge.EVENT_BUS.post(new PathEvent.Entered(player, path));
        }
        return result;
    }

    /** The path sleeps: levels and experience stay saved for when the player comes back. */
    public static PathResult leave(ServerPlayer player, ResourceLocation path) {
        PathResult result = progress(player).leave(definitions(), path);
        if (result.done()) {
            MinecraftForge.EVENT_BUS.post(new PathEvent.Left(player, path));
        }
        return result;
    }

    /** Changes the positions. The price and the place of doing it are of the mod. */
    public static PathResult reorder(ServerPlayer player, ResourceLocation path, List<ResourceLocation> order) {
        List<ResourceLocation> before = order(player, path);
        PathResult result = progress(player).reorder(definitions(), path, order);
        if (result.done() && !before.equals(order)) {
            MinecraftForge.EVENT_BUS.post(new PathEvent.Reordered(player, path, before, List.copyOf(order)));
        }
        return result;
    }

    /** The player did something: gives the amount the mastery file has for this source. */
    public static ExperienceResult giveExperience(ServerPlayer player, ResourceLocation mastery, ResourceLocation source) {
        double amount = definitions().mastery(mastery).map(found -> found.source(source).amount()).orElse(0.0);
        return giveExperience(player, mastery, source, amount);
    }

    /** The same with an amount of the mod. The repetition and the limit of the source still count. */
    public static ExperienceResult giveExperience(ServerPlayer player, ResourceLocation mastery, ResourceLocation source,
                                                  double amount) {
        ExperienceResult result = progress(player).give(definitions(), mastery, source, amount, Clock.of(player.server));
        if (result.leveledUp()) {
            MinecraftForge.EVENT_BUS.post(new MasteryLevelEvent(player, mastery, result.oldLevel(), result.newLevel()));
        }
        return result;
    }

    /**
     * Makes sure the player has at least this level, up to the cap of the position: "starts at level 2". Doing it
     * again gives nothing, so a bonus cannot be earned twice.
     *
     * @return whether the level went up
     */
    public static boolean raiseLevel(ServerPlayer player, ResourceLocation mastery, int level) {
        MasteryView view = mastery(player, mastery).orElse(null);
        return view != null && Math.min(level, view.cap()) > view.storedLevel()
                && setLevel(player, mastery, Math.min(level, view.cap()));
    }

    /**
     * Puts the stored level at a number, up or down, for commands and tests. The experience towards the next level
     * goes back to 0.
     *
     * @return false if the player is not in the path of the mastery
     */
    public static boolean setLevel(ServerPlayer player, ResourceLocation mastery, int level) {
        Optional<Integer> before = progress(player).setLevel(definitions(), mastery, level);
        before.ifPresent(old -> {
            int now = mastery(player, mastery).orElseThrow().storedLevel();
            if (now != old) {
                MinecraftForge.EVENT_BUS.post(new MasteryLevelEvent(player, mastery, old, now));
            }
        });
        return before.isPresent();
    }

    private static <T> Optional<T> read(Player player, BiFunction<PlayerProgress, Definitions, T> question) {
        if (player instanceof ServerPlayer server) {
            return ProgressCapability.of(server).map(progress -> question.apply(progress, definitions()));
        }
        return player.isLocalPlayer()
                ? Optional.of(question.apply(ClientProgress.progress(), ClientProgress.definitions()))
                : Optional.empty();
    }

    private static Definitions definitions() {
        return DefinitionLoader.current();
    }

    private static PlayerProgress progress(ServerPlayer player) {
        return ProgressCapability.of(player).orElseThrow(() -> new IllegalStateException(
                "the player was removed: change the progress of the one that took its place"));
    }
}
