package nezerx.aspectalchemy.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.BookModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.client.ClientGuideState;
import org.jetbrains.annotations.Nullable;

/**
 * Renders {@code Biblos Alchemeia} as an animated vanilla {@link BookModel} strictly in hand
 * (1st/3rd person, main &amp; offhand) using {@code biblos_alchemeia_book.png} with no floating
 * text/icon overlays. Inventory/GUI/ground/item frames keep the classic 2D sprite.
 */
public final class BookHandRenderer {
    public static final ResourceLocation BOOK_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "textures/entity/biblos_alchemeia_book.png");

    private static @Nullable BookModel bookModel;

    private BookHandRenderer() {}

    private static BookModel getBookModel() {
        if (bookModel == null) {
            bookModel = new BookModel(Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.BOOK));
        }
        return bookModel;
    }

    public static void renderInHand(
            ItemStack stack,
            ItemDisplayContext displayContext,
            boolean leftHand,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            int packedOverlay
    ) {
        Minecraft mc = Minecraft.getInstance();
        float partialTick = mc.getTimer().getGameTimeDeltaPartialTick(false);
        float open = ClientGuideState.getOpenProgress(partialTick);
        float flip = ClientGuideState.getFlipProgress(partialTick);
        float time = (mc.level != null ? mc.level.getGameTime() : 0L) + partialTick;

        boolean firstPerson = displayContext == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                || displayContext == ItemDisplayContext.FIRST_PERSON_LEFT_HAND;

        BookModel model = getBookModel();
        // Flatten the in-hand V-fold gently (modelOpen 1.20x, flip 0.04/0.96) so both pages read clearly;
        // third-person uses the existing arched 0.1/0.9 fold and lectern stays strictly vanilla LecternRenderer.
        float modelOpen = firstPerson ? open * 1.20F : open;
        float leftFlip = firstPerson
                ? Mth.clamp(0.04F + flip * 0.88F, 0.0F, 1.0F)
                : Mth.clamp(0.1F + flip * 0.8F, 0.0F, 1.0F);
        float rightFlip = firstPerson ? 0.96F : 0.9F;
        model.setupAnim(time * 0.3F, leftFlip, rightFlip, modelOpen);

        poseStack.pushPose();
        applyHandTransform(poseStack, displayContext, leftHand, open);

        VertexConsumer vc = bufferSource.getBuffer(RenderType.entitySolid(BOOK_TEXTURE));
        model.renderToBuffer(poseStack, vc, packedLight, packedOverlay, -1);
        GuideSpreadRenderer.renderInHand(
                poseStack, bufferSource, time * 0.3F, leftFlip, rightFlip, modelOpen, open >= 0.65F, packedLight, packedOverlay
        );

        poseStack.popPose();
    }

    private static void applyHandTransform(
            PoseStack poseStack,
            ItemDisplayContext ctx,
            boolean leftHand,
            float open
    ) {
        float sign = leftHand ? -1.0F : 1.0F;
        if (ctx == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND || ctx == ItemDisplayContext.FIRST_PERSON_LEFT_HAND) {
            // Yaw toward center camera (-100 deg right / -80 deg left) & pitch 48 deg so both open pages
            // face the player evenly above the hotbar without crossing the center crosshair.
            poseStack.translate(
                    sign * Mth.lerp(open, 0.02F, -0.07F),
                    Mth.lerp(open, 0.08F, 0.22F),
                    Mth.lerp(open, -0.04F, -0.02F)
            );
            float yaw = -90.0F + sign * Mth.lerp(open, 14.0F, -10.0F);
            float pitchZ = Mth.lerp(open, 12.0F, 48.0F);
            poseStack.mulPose(Axis.YP.rotationDegrees(yaw));
            poseStack.mulPose(Axis.ZP.rotationDegrees(pitchZ));
            float s = Mth.lerp(open, 0.80F, 0.82F);
            poseStack.scale(s, s, s);
        } else {
            // Third-person holding pose (mirrored across hands, aligned with LecternRenderer axes)
            poseStack.translate(0.0F, 0.04F, -0.04F);
            float yaw = -90.0F + sign * 10.0F;
            float pitchZ = Mth.lerp(open, 16.0F, 62.0F);
            poseStack.mulPose(Axis.YP.rotationDegrees(yaw));
            poseStack.mulPose(Axis.ZP.rotationDegrees(pitchZ));
            poseStack.scale(0.72F, 0.72F, 0.72F);
        }
    }
}
