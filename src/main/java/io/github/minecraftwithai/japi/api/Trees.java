package io.github.minecraftwithai.japi.api;

import io.github.minecraftwithai.japi.data.DefinitionLoader;
import io.github.minecraftwithai.japi.data.NodeDefinition;
import io.github.minecraftwithai.japi.data.PathDefinition;
import io.github.minecraftwithai.japi.network.JapiNetwork;
import io.github.minecraftwithai.japi.progress.PlayerData;
import io.github.minecraftwithai.japi.progress.PlayerData.TreePermit;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * Opening the tree of a path. The key of the player opens it to read; where it can be changed is of the mod, which
 * opens it from there: a block, an item, a rite. A path with {@code "tree_anywhere": true} is changed anywhere.
 */
public final class Trees {
    /** As far as the game lets someone use a chest. */
    private static final double REACH = 8;

    private Trees() {
    }

    /** @return false if the player is not in the path */
    public static boolean openToRead(ServerPlayer player, ResourceLocation path) {
        return open(player, path, null);
    }

    /**
     * Opens it to learn, prepare and collect.
     *
     * @param holds asked at each change: whether the player may still do it. See {@link #near}
     * @return false if the player is not in the path
     */
    public static boolean openToChange(ServerPlayer player, ResourceLocation path, Predicate<ServerPlayer> holds) {
        return open(player, path, new TreePermit(path, holds));
    }

    private static boolean open(ServerPlayer player, ResourceLocation path, TreePermit permit) {
        if (!Progression.isIn(player, path)) {
            return false;
        }
        PlayerData.require(player).setTreePermit(permit);
        JapiNetwork.sendTree(player, path, permit != null || anywhere(path));
        return true;
    }

    /** For a tree that a block opens: true while the player is as near as to use a chest. */
    public static Predicate<ServerPlayer> near(ServerPlayer player, BlockPos block) {
        var level = player.level();
        return who -> who.level() == level && who.distanceToSqr(block.getCenter()) <= REACH * REACH;
    }

    /** Whether the player may change this node from the screen now. */
    public static boolean mayChange(ServerPlayer player, ResourceLocation node) {
        ResourceLocation path = DefinitionLoader.current().node(node).map(NodeDefinition::mastery)
                .flatMap(DefinitionLoader.current()::pathOf).map(PathDefinition::id).orElse(null);
        return path != null && (anywhere(path) || PlayerData.require(player).treePermit()
                .filter(permit -> permit.path().equals(path) && permit.holds().test(player)).isPresent());
    }

    private static boolean anywhere(ResourceLocation path) {
        return DefinitionLoader.current().path(path).filter(PathDefinition::treeAnywhere).isPresent();
    }
}
