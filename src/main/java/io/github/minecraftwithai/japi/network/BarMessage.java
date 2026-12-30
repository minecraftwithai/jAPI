package io.github.minecraftwithai.japi.network;

import io.github.minecraftwithai.japi.api.Powers;
import io.github.minecraftwithai.japi.api.UseResult;
import io.github.minecraftwithai.japi.data.DefinitionLoader;
import io.github.minecraftwithai.japi.data.NodeDefinition;
import io.github.minecraftwithai.japi.data.PathDefinition;
import io.github.minecraftwithai.japi.progress.PlayerData;
import java.util.Optional;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * What the player did with the keys. Nothing in it is trusted.
 *
 * @param id   the node to press or release, or the path to select in or to show
 * @param slot the place to select
 */
public record BarMessage(Action action, ResourceLocation id, int slot) {
    public enum Action { PRESS, RELEASE, SELECT, SHOW }

    void write(FriendlyByteBuf buffer) {
        buffer.writeEnum(action).writeResourceLocation(id).writeVarInt(slot);
    }

    static BarMessage read(FriendlyByteBuf buffer) {
        return new BarMessage(buffer.readEnum(Action.class), buffer.readResourceLocation(), buffer.readVarInt());
    }

    void handle(ServerPlayer player) {
        PlayerData data = PlayerData.of(player).orElse(null);
        if (data == null) {
            return;
        }
        switch (action) {
            case PRESS -> press(player);
            case RELEASE -> Powers.release(player, id);
            // The client already shows it: an answer could undo what the player did since.
            case SELECT -> DefinitionLoader.current().path(id)
                    .ifPresent(path -> data.bars().select(DefinitionLoader.current(), path, slot));
            case SHOW -> data.bars().show(DefinitionLoader.current(), id);
        }
    }

    /** Only what is in a bar: a power that takes no place in it is for the mod to use. */
    private void press(ServerPlayer player) {
        Optional<PathDefinition> path = DefinitionLoader.current().node(id).map(NodeDefinition::mastery)
                .flatMap(DefinitionLoader.current()::pathOf);
        if (path.isPresent() && Powers.bar(player, path.get().id()).contains(Optional.of(id))) {
            UseResult result = Powers.press(player, id);
            result.reasons().stream().findFirst().ifPresent(reason -> player.displayClientMessage(reason, true));
        }
    }
}
