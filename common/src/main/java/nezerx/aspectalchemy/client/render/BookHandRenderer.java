package nezerx.aspectalchemy.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.object.book.BookModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.client.ClientGuideState;
import org.jetbrains.annotations.Nullable;

/**
 * Renders {@code Biblos Alchemeia} as an animated vanilla {@link BookModel} strictly in hand
 * (1st/3rd person, main &amp; offhand) using {@code biblos_alchemeia_book.png} via 26.4's
 * {@link SubmitNodeCollector}. Inventory/GUI/ground/item frames keep the classic 2D sprite.
 */
public final class BookHandRenderer {
    public static final Identifier BOOK_TEXTURE =
            Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "textures/entity/biblos_alchemeia_book.png");

    private static @Nullable BookModel bookModel;

    private BookHandRenderer() {}

    private static BookModel getBookModel() {
        if (bookModel == null) {
            bookModel = new BookModel(Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.BOOK));
        }
        return bookModel;
    }

    public static void submitFirstPerson(
            boolean leftHand,
            float equipProgress,
            float swingProgress,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            int packedLight
    ) {
        Minecraft mc = Minecraft.getInstance();
        float partialTick = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float open = ClientGuideState.getOpenProgress(partialTick);
        float flip = ClientGuideState.getFlipProgress(partialTick);
        float time = (mc.level != null ? mc.level.getGameTime() : 0L) + partialTick;
        float sign = leftHand ? -1.0F : 1.0F;

        float modelOpen = open * 1.20F;
        float leftFlip = Math.clamp(0.04F + flip * 0.85F, 0.0F, 1.0F);
        float rightFlip = 0.96F;
        BookModel.State bookState = BookModel.State.forAnimation(time, leftFlip, rightFlip, modelOpen);

        poseStack.pushPose();
        // Vanilla first-person arm placement + gentle equip bob
        poseStack.translate(sign * 0.56F, -0.52F + equipProgress * -0.6F, -0.72F);
        if (swingProgress > 0.0F) {
            float swingSqrt = Mth.sqrt(swingProgress);
            poseStack.translate(
                    sign * (-0.4F * Mth.sin(swingSqrt * (float) Math.PI)),
                    0.2F * Mth.sin(swingSqrt * ((float) Math.PI * 2.0F)),
                    -0.2F * Mth.sin(swingProgress * (float) Math.PI)
            );
        }

        // Raised above hotbar, yawed toward the player, gently flattened V-fold
        float tx = Mth.lerp(open, 0.02F, -0.10F) * sign;
        float ty = Mth.lerp(open, 0.08F, 0.22F);
        float tz = Mth.lerp(open, -0.02F, 0.05F);
        poseStack.translate(tx, ty, tz);
        float yaw = -90.0F + sign * Mth.lerp(open, 10.0F, 18.0F);
        float pitchZ = Mth.lerp(open, 12.0F, 48.0F);
        poseStack.rotateDegrees(Axis.YP, yaw);
        poseStack.rotateDegrees(Axis.ZP, pitchZ);
        float s = Mth.lerp(open, 0.78F, 0.76F);
        poseStack.scale(s, s, s);

        BookModel model = getBookModel();
        collector.submitModel(
                model,
                bookState,
                poseStack,
                RenderTypes.entitySolid(BOOK_TEXTURE),
                packedLight,
                OverlayTexture.NO_OVERLAY,
                -1,
                null,
                0
        );
        GuideSpreadRenderer.submitInHand(poseStack, collector, bookState, open > 0.15F, packedLight, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();
    }

    public static void submitThirdPerson(
            boolean leftHand,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            int packedLight
    ) {
        Minecraft mc = Minecraft.getInstance();
        float partialTick = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float open = ClientGuideState.getOpenProgress(partialTick);
        float flip = ClientGuideState.getFlipProgress(partialTick);
        float time = (mc.level != null ? mc.level.getGameTime() : 0L) + partialTick;
        float sign = leftHand ? -1.0F : 1.0F;

        float modelOpen = open * 0.90F;
        float leftFlip = Math.clamp(0.1F + flip * 0.85F, 0.0F, 1.0F);
        float rightFlip = 0.9F;
        BookModel.State bookState = BookModel.State.forAnimation(time, leftFlip, rightFlip, modelOpen);

        poseStack.pushPose();
        poseStack.translate(0.0F, 0.04F, -0.04F);
        float yaw = -90.0F + sign * 10.0F;
        float pitchZ = Mth.lerp(open, 16.0F, 62.0F);
        poseStack.rotateDegrees(Axis.YP, yaw);
        poseStack.rotateDegrees(Axis.ZP, pitchZ);
        poseStack.scale(0.72F, 0.72F, 0.72F);

        BookModel model = getBookModel();
        collector.submitModel(
                model,
                bookState,
                poseStack,
                RenderTypes.entitySolid(BOOK_TEXTURE),
                packedLight,
                OverlayTexture.NO_OVERLAY,
                -1,
                null,
                0
        );
        GuideSpreadRenderer.submitInHand(poseStack, collector, bookState, open > 0.15F, packedLight, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();
    }
}
