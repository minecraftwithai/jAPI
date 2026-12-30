package io.github.minecraftwithai.japi.api;

import io.github.minecraftwithai.japi.JapiConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.event.ForgeEventFactory;

/** What the world lets a power do. Mods that protect terrain hear these as if the player did it by hand. */
public final class WorldRules {
    private WorldRules() {
    }

    /** Whether a bad effect may reach someone: between players, the server and the teams decide. */
    public static boolean canHarm(ServerPlayer player, Entity target) {
        return target == player || !(target instanceof Player other) || player.canHarmPlayer(other);
    }

    /**
     * Whether powers may explode, burn and flood: the rule {@code mobGriefing} of the world and the configuration of
     * jAPI. A power whose file says {@code "griefing": true} is refused without it.
     */
    public static boolean canGrief(ServerPlayer player) {
        return JapiConfig.griefing() && ForgeEventFactory.getMobGriefingEvent(player.level(), player);
    }

    /** Breaks a block as the player would. @return false, with nothing changed, if the player could not */
    public static boolean breakBlock(ServerPlayer player, BlockPos pos, boolean drops) {
        ServerLevel level = player.serverLevel();
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || !level.mayInteract(player, pos) || state.getDestroySpeed(level, pos) < 0 && !player.isCreative()
                || ForgeHooks.onBlockBreakEvent(level, player.gameMode.getGameModeForPlayer(), player, pos) < 0) {
            return false;
        }
        return level.destroyBlock(pos, drops, player);
    }

    /** Puts a block where another can be replaced, as the player would. @return false, with nothing changed, if the player could not */
    public static boolean placeBlock(ServerPlayer player, BlockPos pos, BlockState state) {
        ServerLevel level = player.serverLevel();
        if (!level.mayInteract(player, pos) || !player.mayBuild() || !level.getBlockState(pos).canBeReplaced()) {
            return false;
        }
        BlockSnapshot before = BlockSnapshot.create(level.dimension(), level, pos);
        if (!level.setBlockAndUpdate(pos, state)) {
            return false;
        }
        if (ForgeEventFactory.onBlockPlace(player, before, Direction.UP)) {
            before.restore(true, false);
            return false;
        }
        return true;
    }
}
