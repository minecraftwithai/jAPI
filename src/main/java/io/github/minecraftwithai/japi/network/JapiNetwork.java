package io.github.minecraftwithai.japi.network;

import io.github.minecraftwithai.japi.JapiMod;
import io.github.minecraftwithai.japi.api.Modifiers;
import io.github.minecraftwithai.japi.client.ClientData;
import io.github.minecraftwithai.japi.client.ClientMessages;
import io.github.minecraftwithai.japi.data.DefinitionLoader;
import io.github.minecraftwithai.japi.progress.PlayerData;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** What the server tells the client, and the keys the client tells the server. */
public final class JapiNetwork {
    /** Add one when a message changes: a client and a server that disagree must not connect. */
    private static final String PROTOCOL = "5";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            ResourceLocation.fromNamespaceAndPath(JapiMod.ID, "main"), () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);
    /** In blocks. */
    private static final double EFFECT_DISTANCE = 64;
    private static int messages;

    /** Paths, levels, experience, nodes and the bar. */
    private record GrowthMessage(CompoundTag tag) {
    }

    /** Reserves, cooldowns, the fight and what is on. */
    private record StatusMessage(CompoundTag tag) {
    }

    /** @param change whether it may be changed, and not only read */
    private record TreeMessage(ResourceLocation path, boolean change) {
    }

    /** Why the server did not do what the player asked in the tree. */
    private record TreeAnswerMessage(ResourceLocation node, Component why) {
    }

    private JapiNetwork() {
    }

    public static void register() {
        toClient(DefinitionsMessage.class, DefinitionsMessage::write, DefinitionsMessage::read,
                message -> ClientData.setDefinitions(message.definitions()));
        toClient(GrowthMessage.class, (message, buffer) -> buffer.writeNbt(message.tag()),
                buffer -> new GrowthMessage(tag(buffer)), message -> ClientData.player().loadGrowth(message.tag()));
        toClient(StatusMessage.class, (message, buffer) -> buffer.writeNbt(message.tag()),
                buffer -> new StatusMessage(tag(buffer)), message -> ClientData.player().loadStatus(message.tag()));
        toClient(ModifiersMessage.class, ModifiersMessage::write, ModifiersMessage::read,
                message -> ClientData.setModifiers(message.modifiers()));
        CHANNEL.messageBuilder(BarMessage.class, messages++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(BarMessage::write).decoder(BarMessage::read).consumerMainThread((message, context) ->
                        message.handle(Objects.requireNonNull(context.get().getSender()))).add();
        CHANNEL.messageBuilder(TreeActionMessage.class, messages++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(TreeActionMessage::write).decoder(TreeActionMessage::read).consumerMainThread((message, context) ->
                        message.handle(Objects.requireNonNull(context.get().getSender()))).add();
        toClient(TreeMessage.class, (message, buffer) -> buffer.writeResourceLocation(message.path()).writeBoolean(message.change()),
                buffer -> new TreeMessage(buffer.readResourceLocation(), buffer.readBoolean()),
                message -> ClientMessages.openTree(message.path(), message.change()));
        toClient(TreeAnswerMessage.class, (message, buffer) -> buffer.writeResourceLocation(message.node()).writeComponent(message.why()),
                buffer -> new TreeAnswerMessage(buffer.readResourceLocation(), buffer.readComponent()),
                message -> ClientMessages.answerTree(message.node(), message.why()));
        toClient(EffectMessage.class, EffectMessage::write, EffectMessage::read,
                message -> ClientMessages.playEffect(message));
    }

    public static void sendToServer(BarMessage message) {
        CHANNEL.sendToServer(message);
    }

    public static void sendToServer(TreeActionMessage message) {
        CHANNEL.sendToServer(message);
    }

    public static void sendTree(ServerPlayer player, ResourceLocation path, boolean change) {
        send(player, new TreeMessage(path, change));
    }

    static void sendTreeAnswer(ServerPlayer player, ResourceLocation node, Component why) {
        send(player, new TreeAnswerMessage(node, why));
    }

    public static void sendNear(ServerLevel level, Vec3 at, EffectMessage message) {
        CHANNEL.send(PacketDistributor.NEAR.with(PacketDistributor.TargetPoint.p(at.x, at.y, at.z, EFFECT_DISTANCE, level.dimension())), message);
    }

    /** To who sees someone, and to them. */
    public static void sendTracking(Entity who, EffectMessage message) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> who), message);
    }

    public static void sendDefinitions(ServerPlayer player) {
        send(player, new DefinitionsMessage(DefinitionLoader.current().files()));
    }

    public static void sendGrowth(ServerPlayer player, PlayerData data) {
        send(player, new GrowthMessage(data.saveGrowth()));
    }

    public static void sendStatus(ServerPlayer player, PlayerData data) {
        send(player, new StatusMessage(data.saveStatus()));
    }

    public static void sendModifiers(ServerPlayer player, Modifiers modifiers) {
        send(player, new ModifiersMessage(modifiers));
    }

    private static <T> void toClient(Class<T> type, BiConsumer<T, FriendlyByteBuf> write, Function<FriendlyByteBuf, T> read,
                                     Consumer<T> handle) {
        CHANNEL.messageBuilder(type, messages++, NetworkDirection.PLAY_TO_CLIENT).encoder(write).decoder(read)
                .consumerMainThread((message, context) -> handle.accept(message)).add();
    }

    private static void send(ServerPlayer player, Object message) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), message);
    }

    private static CompoundTag tag(FriendlyByteBuf buffer) {
        CompoundTag tag = buffer.readNbt();
        return tag == null ? new CompoundTag() : tag;
    }
}
