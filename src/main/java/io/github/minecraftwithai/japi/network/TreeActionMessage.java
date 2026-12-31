package io.github.minecraftwithai.japi.network;

import io.github.minecraftwithai.japi.api.NodeResult;
import io.github.minecraftwithai.japi.api.Nodes;
import io.github.minecraftwithai.japi.api.Trees;
import io.github.minecraftwithai.japi.progress.PlayerData;
import java.util.Optional;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** What the player did in the tree. Nothing in it is trusted. @param node empty for closing it */
public record TreeActionMessage(Action action, Optional<ResourceLocation> node) {
    public enum Action { LEARN, PREPARE, COLLECT, CLOSE }

    void write(FriendlyByteBuf buffer) {
        buffer.writeEnum(action).writeOptional(node, FriendlyByteBuf::writeResourceLocation);
    }

    static TreeActionMessage read(FriendlyByteBuf buffer) {
        return new TreeActionMessage(buffer.readEnum(Action.class), buffer.readOptional(FriendlyByteBuf::readResourceLocation));
    }

    public void handle(ServerPlayer player) {
        if (PlayerData.of(player).isEmpty()) {
            return;
        }
        if (action == Action.CLOSE || node.isEmpty()) {
            PlayerData.require(player).setTreePermit(null);
            return;
        }
        ResourceLocation id = node.get();
        if (!Trees.mayChange(player, id)) {
            JapiNetwork.sendTreeAnswer(player, id, Component.translatable("japi.tree.read_only"));
            return;
        }
        NodeResult result = switch (action) {
            case LEARN -> Nodes.learn(player, id);
            case PREPARE -> Nodes.prepare(player, id);
            default -> Nodes.collect(player, id);
        };
        // What worked is seen in the tree itself.
        if (!result.done()) {
            JapiNetwork.sendTreeAnswer(player, id, result.message());
        }
    }
}
