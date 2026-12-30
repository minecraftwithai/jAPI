package io.github.minecraftwithai.japi.network;

import io.github.minecraftwithai.japi.JapiMod;
import io.github.minecraftwithai.japi.client.ClientProgress;
import io.github.minecraftwithai.japi.data.DefinitionLoader;
import io.github.minecraftwithai.japi.progress.PlayerProgress;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** What the server tells the client. The client asks for nothing yet. */
public final class JapiNetwork {
    /** Add one when a message changes: a client and a server that disagree must not connect. */
    private static final String PROTOCOL = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            ResourceLocation.fromNamespaceAndPath(JapiMod.ID, "main"), () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    private JapiNetwork() {
    }

    public static void register() {
        CHANNEL.messageBuilder(DefinitionsMessage.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(DefinitionsMessage::write).decoder(DefinitionsMessage::read)
                .consumerMainThread((message, context) -> ClientProgress.setDefinitions(message.definitions())).add();
        CHANNEL.messageBuilder(ProgressMessage.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ProgressMessage::write).decoder(ProgressMessage::read)
                .consumerMainThread((message, context) -> ClientProgress.setProgress(message.progress())).add();
    }

    public static void sendDefinitions(ServerPlayer player) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new DefinitionsMessage(DefinitionLoader.current()));
    }

    public static void sendProgress(ServerPlayer player, PlayerProgress progress) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new ProgressMessage(progress.saveForClient()));
    }

    private record ProgressMessage(CompoundTag progress) {
        void write(FriendlyByteBuf buffer) {
            buffer.writeNbt(progress);
        }

        static ProgressMessage read(FriendlyByteBuf buffer) {
            CompoundTag tag = buffer.readNbt();
            return new ProgressMessage(tag == null ? new CompoundTag() : tag);
        }
    }
}
