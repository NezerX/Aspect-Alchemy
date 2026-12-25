package nezerx.aspectalchemy.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import nezerx.aspectalchemy.client.ClientGuideState;
import nezerx.aspectalchemy.config.AlchemyConfig;
import nezerx.aspectalchemy.item.GuideBookmark;

/**
 * Pure-common renderer placing baked double-page Modonomicon spread textures directly onto
 * the open inner faces of vanilla {@code BookModel}'s {@code flip_page1} and {@code flip_page2}.
 */
public final class GuideSpreadRenderer {
    private static final float PX = 1.0F / 16.0F;
    private static final float PAGE_MIN_X = 0.16F * PX;
    private static final float PAGE_MAX_X = 4.84F * PX;
    private static final float PAGE_MIN_Y = -3.006F * PX;
    private static final float PAGE_MAX_Y = 3.006F * PX;
    private static final float SURFACE_OFFSET = 0.03F * PX;

    private GuideSpreadRenderer() {}

    public static void renderOnLectern(
            LecternBlockEntity blockEntity,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            int packedOverlay
    ) {
        if (!AlchemyConfig.get().renderGuidePagesOnLectern) {
            return;
        }
        GuideBookmark bookmark = GuideBookmark.get(blockEntity.getBook());
        if (bookmark == null || bookmark.entryId() == null) {
            bookmark = ClientGuideState.DEFAULT_VISUAL_BOOKMARK;
        }
        ClientGuideState.BakedSpread baked = ClientGuideState.requestOrGetBakedSpread(bookmark);
        if (baked == null) {
            return;
        }

        poseStack.pushPose();
        poseStack.translate(0.5F, 1.0625F, 0.5F);
        Direction facing = blockEntity.getBlockState().getValue(LecternBlock.FACING);
        float yRotDeg = facing.getClockWise().toYRot();
        poseStack.mulPose(Axis.YP.rotationDegrees(-yRotDeg));
        poseStack.mulPose(Axis.ZP.rotationDegrees(67.5F));
        poseStack.translate(0.0F, -0.125F, 0.0F);

        renderOpenSpreadQuads(poseStack, bufferSource, baked, 0.0F, 0.1F, 0.9F, 1.2F, packedLight, packedOverlay);
        poseStack.popPose();
    }

    public static void renderInHand(
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            float time,
            float leftFlip,
            float rightFlip,
            float modelOpen,
            boolean showPages,
            int packedLight,
            int packedOverlay
    ) {
        if (!AlchemyConfig.get().renderGuidePagesInHand || !showPages) {
            return;
        }
        GuideBookmark bookmark = ClientGuideState.getLastBookmark();
        if (bookmark == null) {
            bookmark = ClientGuideState.DEFAULT_VISUAL_BOOKMARK;
        }
        ClientGuideState.BakedSpread baked = ClientGuideState.requestOrGetBakedSpread(bookmark);
        if (baked == null) {
            return;
        }
        renderOpenSpreadQuads(poseStack, bufferSource, baked, time, leftFlip, rightFlip, modelOpen, packedLight, packedOverlay);
    }

    private static void renderOpenSpreadQuads(
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            ClientGuideState.BakedSpread baked,
            float time,
            float leftFlip,
            float rightFlip,
            float open,
            int packedLight,
            int packedOverlay
    ) {
        float openAngle = (Mth.sin(time * 0.02F) * 0.1F + 1.25F) * open;
        float pageShiftX = Mth.sin(openAngle) * PX;
        float flip1YRot = openAngle - 2.0F * openAngle * leftFlip;
        float flip2YRot = openAngle - 2.0F * openAngle * rightFlip;

        VertexConsumer vc = bufferSource.getBuffer(RenderType.entityTranslucent(baked.textureId()));

        // Right physical face (+X, +Z inner normal): sample atlas right half [0.5, 1.0].
        poseStack.pushPose();
        poseStack.translate(pageShiftX, 0.0F, 0.0F);
        poseStack.mulPose(Axis.YP.rotation(flip1YRot));
        PoseStack.Pose leftPose = poseStack.last();
        vc.vertex(leftPose.pose(), PAGE_MAX_X, PAGE_MAX_Y, SURFACE_OFFSET)
                .color(255, 255, 255, 255).uv(1.0F, 1.0F)
                .overlayCoords(packedOverlay).uv2(packedLight).normal(leftPose.normal(), 0.0F, 0.0F, 1.0F).endVertex();
        vc.vertex(leftPose.pose(), PAGE_MAX_X, PAGE_MIN_Y, SURFACE_OFFSET)
                .color(255, 255, 255, 255).uv(1.0F, 0.0F)
                .overlayCoords(packedOverlay).uv2(packedLight).normal(leftPose.normal(), 0.0F, 0.0F, 1.0F).endVertex();
        vc.vertex(leftPose.pose(), PAGE_MIN_X, PAGE_MIN_Y, SURFACE_OFFSET)
                .color(255, 255, 255, 255).uv(0.5F, 0.0F)
                .overlayCoords(packedOverlay).uv2(packedLight).normal(leftPose.normal(), 0.0F, 0.0F, 1.0F).endVertex();
        vc.vertex(leftPose.pose(), PAGE_MIN_X, PAGE_MAX_Y, SURFACE_OFFSET)
                .color(255, 255, 255, 255).uv(0.5F, 1.0F)
                .overlayCoords(packedOverlay).uv2(packedLight).normal(leftPose.normal(), 0.0F, 0.0F, 1.0F).endVertex();
        poseStack.popPose();

        // Left physical face (-X, -Z inner normal): sample atlas left half [0.0, 0.5].
        poseStack.pushPose();
        poseStack.translate(pageShiftX, 0.0F, 0.0F);
        poseStack.mulPose(Axis.YP.rotation(flip2YRot));
        PoseStack.Pose rightPose = poseStack.last();
        vc.vertex(rightPose.pose(), PAGE_MIN_X, PAGE_MAX_Y, -SURFACE_OFFSET)
                .color(255, 255, 255, 255).uv(0.5F, 1.0F)
                .overlayCoords(packedOverlay).uv2(packedLight).normal(rightPose.normal(), 0.0F, 0.0F, -1.0F).endVertex();
        vc.vertex(rightPose.pose(), PAGE_MIN_X, PAGE_MIN_Y, -SURFACE_OFFSET)
                .color(255, 255, 255, 255).uv(0.5F, 0.0F)
                .overlayCoords(packedOverlay).uv2(packedLight).normal(rightPose.normal(), 0.0F, 0.0F, -1.0F).endVertex();
        vc.vertex(rightPose.pose(), PAGE_MAX_X, PAGE_MIN_Y, -SURFACE_OFFSET)
                .color(255, 255, 255, 255).uv(0.0F, 0.0F)
                .overlayCoords(packedOverlay).uv2(packedLight).normal(rightPose.normal(), 0.0F, 0.0F, -1.0F).endVertex();
        vc.vertex(rightPose.pose(), PAGE_MAX_X, PAGE_MAX_Y, -SURFACE_OFFSET)
                .color(255, 255, 255, 255).uv(0.0F, 1.0F)
                .overlayCoords(packedOverlay).uv2(packedLight).normal(rightPose.normal(), 0.0F, 0.0F, -1.0F).endVertex();
        poseStack.popPose();
    }
}
