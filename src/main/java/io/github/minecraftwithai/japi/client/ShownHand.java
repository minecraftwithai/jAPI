package io.github.minecraftwithai.japi.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.minecraftwithai.japi.JapiMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Quaternionf;

/**
 * The game hides the arm that holds an item, in first person. The items of a tag show it, with the skin of the player.
 * The model of the item says how it lies on the palm, in its own first person pose.
 */
@Mod.EventBusSubscriber(modid = JapiMod.ID, value = Dist.CLIENT)
final class ShownHand {
    private static final TagKey<Item> SHOWN =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(JapiMod.ID, "shown_hand"));

    // Numbers of the right hand, in blocks from the eyes. The left one is its reflection.
    private static final float PALM_X = 0.44F;
    private static final float PALM_Y = -0.32F;
    private static final float PALM_Z = -0.8F;
    /** How the arm turns, so that the palm is seen from above. */
    private static final float TURN_X = 171.8F;
    private static final float TURN_Y = -16.5F;
    private static final float TURN_Z = 138.1F;
    /** The palm in the model of the player: 16 are one block. */
    private static final float MODEL_PALM_X = -7F / 16;
    private static final float MODEL_PALM_Y = 11.85F / 16;

    /** Where the game puts any item, before the pose of its model. */
    private static final float ITEM_X = 0.56F;
    private static final float ITEM_Y = -0.52F;
    private static final float ITEM_Z = -0.72F;
    /** How far down it waits while the item changes. */
    private static final float LOWERED = -0.6F;

    // A swing turns the hand and the item together, around the elbow.
    private static final float ELBOW_X = 0.8F;
    private static final float ELBOW_Y = -0.9F;
    private static final float ELBOW_Z = -0.5F;
    private static final float SWING_DOWN = -14F;
    private static final float SWING_IN = 16F;

    private ShownHand() {
    }

    @SubscribeEvent
    static void onHand(RenderHandEvent event) {
        Minecraft game = Minecraft.getInstance();
        LocalPlayer player = game.player;
        if (player == null || player.isScoping() || !event.getItemStack().is(SHOWN)
                || !(game.getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer)) {
            return;
        }
        event.setCanceled(true);
        HumanoidArm arm = event.getHand() == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
        boolean left = arm == HumanoidArm.LEFT;
        int side = left ? -1 : 1;
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(0, LOWERED * event.getEquipProgress(), 0);
        swing(pose, side, event.getSwingProgress());
        if (!player.isInvisible()) {
            pose.pushPose();
            pose.translate(side * PALM_X, PALM_Y, PALM_Z);
            pose.mulPose(new Quaternionf().rotationXYZ(
                    TURN_X * Mth.DEG_TO_RAD, side * TURN_Y * Mth.DEG_TO_RAD, side * TURN_Z * Mth.DEG_TO_RAD));
            pose.translate(-side * MODEL_PALM_X, -MODEL_PALM_Y, 0);
            if (left) {
                renderer.renderLeftHand(pose, event.getMultiBufferSource(), event.getPackedLight(), player);
            } else {
                renderer.renderRightHand(pose, event.getMultiBufferSource(), event.getPackedLight(), player);
            }
            pose.popPose();
        }
        pose.translate(side * ITEM_X, ITEM_Y, ITEM_Z);
        game.gameRenderer.itemInHandRenderer.renderItem(player, event.getItemStack(),
                left ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, left,
                pose, event.getMultiBufferSource(), event.getPackedLight());
        pose.popPose();
    }

    /** Fast at the start and slow on the way back. */
    private static void swing(PoseStack pose, int side, float progress) {
        float reach = Mth.sin(Mth.sqrt(progress) * Mth.PI);
        pose.translate(side * ELBOW_X, ELBOW_Y, ELBOW_Z);
        pose.mulPose(Axis.YP.rotationDegrees(side * SWING_IN * reach));
        pose.mulPose(Axis.XP.rotationDegrees(SWING_DOWN * reach));
        pose.translate(-side * ELBOW_X, -ELBOW_Y, -ELBOW_Z);
    }
}
