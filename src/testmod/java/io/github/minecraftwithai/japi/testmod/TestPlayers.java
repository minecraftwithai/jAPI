package io.github.minecraftwithai.japi.testmod;

import com.mojang.authlib.GameProfile;
import io.github.minecraftwithai.japi.api.NodeView;
import io.github.minecraftwithai.japi.api.Nodes;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;

/** What every game test needs. */
final class TestPlayers {
    private TestPlayers() {
    }

    /** A player that came in as any other. The one of the game has no channel, and Forge cannot send it anything. */
    static ServerPlayer join(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // The players of every test come in at the same point, and the game hurts who is in a crowd.
        level.getGameRules().getRule(GameRules.RULE_MAX_ENTITY_CRAMMING).set(0, level.getServer());
        UUID id = UUID.randomUUID();
        ServerPlayer player = new ServerPlayer(level.getServer(), level, new GameProfile(id, "t" + id.toString().substring(0, 8)));
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player);
        return player;
    }

    /** The time of a player passes when its connection is ticked, and this one has nobody to do it. */
    static ServerPlayer joinInTime(GameTestHelper helper) {
        ServerPlayer player = join(helper);
        helper.onEachTick(player::doTick);
        return player;
    }

    static boolean learned(Player player, ResourceLocation node) {
        return Nodes.get(player, node).filter(NodeView::learned).isPresent();
    }

    static int run(ServerPlayer player, String command) {
        return player.server.getCommands().performPrefixedCommand(player.server.createCommandSourceStack(), command);
    }

    static void equal(GameTestHelper helper, Object expected, Object actual, String what) {
        helper.assertTrue(expected.equals(actual), what + ": expected " + expected + ", got " + actual);
    }
}
