package io.github.minecraftwithai.japi.client;

import io.github.minecraftwithai.japi.client.effect.EffectPlayer;
import io.github.minecraftwithai.japi.client.gui.TreeScreen;
import io.github.minecraftwithai.japi.network.EffectMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

/** What the server asks this client to show. Apart from ClientData, because the server may load that one. */
public final class ClientMessages {
    private ClientMessages() {
    }

    public static void openTree(ResourceLocation path, boolean change) {
        if (Minecraft.getInstance().screen instanceof TreeScreen tree) {
            tree.replaced();
        }
        Minecraft.getInstance().setScreen(new TreeScreen(path, change));
    }

    public static void answerTree(ResourceLocation node, Component why) {
        if (Minecraft.getInstance().screen instanceof TreeScreen tree) {
            tree.answer(node, why);
        }
    }

    public static void playEffect(EffectMessage message) {
        Minecraft game = Minecraft.getInstance();
        if (game.level == null) {
            return;
        }
        message.at().ifPresent(place -> EffectPlayer.play(message.effect(), place, message.ticks()));
        message.on().ifPresent(id -> {
            Entity who = game.level.getEntity(id);
            if (who != null) {
                EffectPlayer.follow(who, message.effect(), message.ticks());
            }
        });
    }
}
