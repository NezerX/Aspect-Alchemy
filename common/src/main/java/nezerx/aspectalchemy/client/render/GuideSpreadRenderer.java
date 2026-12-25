package nezerx.aspectalchemy.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import nezerx.aspectalchemy.client.ClientGuideState;
import nezerx.aspectalchemy.config.AlchemyConfig;
import nezerx.aspectalchemy.init.ModDataComponents;
import nezerx.aspectalchemy.item.GuideBookmark;

/**
 * Pure-common renderer placing baked double-page Modonomicon spread textures directly onto
 * the open inner faces of vanilla {@code BookModel}'s {@code flip_page1} and {@code flip_page2}.
 */
public final class GuideSpreadRenderer {
    // Preserve exact padded baked-cell aspect ratio 130:167 inside the 5x8 model-pixel page face
    // (124x155 logical page + 3px side, 8px top, 4px bottom transparent padding).
    private static final float PX = 1.0F / 16.0F;
    private static final float PAGE_MIN_X = 0.16F * PX;
    private static final float PAGE_MAX_X = 4.84F * PX;
    private static final float PAGE_MIN_Y = -3.006F * PX;
    private static final float PAGE_MAX_Y = 3.006F * PX;
    private static final float SURFACE_OFFSET = 0.03F * PX; // ~0.0019 blocks to avoid Z-fighting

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
        GuideBookmark bookmark = blockEntity.getBook().get(ModDataComponents.GUIDE_BOOKMARK.get());
        if (bookmark == null || bookmark.entryId() == null) {
            // Purely visual fallback: do not persist a bookmark onto the lectern or ItemStack.
            bookmark = ClientGuideState.DEFAULT_VISUAL_BOOKMARK;
        }
        ClientGuideState.BakedSpread baked = ClientGuideState.requestOrGetBakedSpread(bookmark);
        if (baked == null) {
            return;
        }

        poseStack.pushPose();
        // Match vanilla LecternRenderer transform identically
        poseStack.translate(0.5F, 1.0625F, 0.5F);
        Direction facing = blockEntity.getBlockState().getValue(LecternBlock.FACING);
        float yRotDeg = facing.getClockWise().toYRot();
        poseStack.mulPose(Axis.YP.rotationDegrees(-yRotDeg));
        poseStack.mulPose(Axis.ZP.rotationDegrees(67.5F));
        poseStack.translate(0.0F, -0.125F, 0.0F);

        // Matches BookModel.setupAnim(0, 0.1f, 0.9f, 1.2f)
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
            // Purely visual fallback: do not mutate ClientGuideState or held ItemStack.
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

        // flip_page1 sits on the physical RIGHT side (+X in camera space, +Z inner normal).
        // Sample right atlas half [0.5, 1.0]: spine (PAGE_MIN_X) = 0.5, outer right (PAGE_MAX_X) = 1.0.
        poseStack.pushPose();
        poseStack.translate(pageShiftX, 0.0F, 0.0F);
        poseStack.mulPose(Axis.YP.rotation(flip1YRot));
        PoseStack.Pose leftPose = poseStack.last();
        vc.addVertex(leftPose, PAGE_MAX_X, PAGE_MAX_Y, SURFACE_OFFSET)
                .setColor(255, 255, 255, 255).setUv(1.0F, 1.0F)
                .setOverlay(packedOverlay).setLight(packedLight).setNormal(leftPose, 0.0F, 0.0F, 1.0F);
        vc.addVertex(leftPose, PAGE_MAX_X, PAGE_MIN_Y, SURFACE_OFFSET)
                .setColor(255, 255, 255, 255).setUv(1.0F, 0.0F)
                .setOverlay(packedOverlay).setLight(packedLight).setNormal(leftPose, 0.0F, 0.0F, 1.0F);
        vc.addVertex(leftPose, PAGE_MIN_X, PAGE_MIN_Y, SURFACE_OFFSET)
                .setColor(255, 255, 255, 255).setUv(0.5F, 0.0F)
                .setOverlay(packedOverlay).setLight(packedLight).setNormal(leftPose, 0.0F, 0.0F, 1.0F);
        vc.addVertex(leftPose, PAGE_MIN_X, PAGE_MAX_Y, SURFACE_OFFSET)
                .setColor(255, 255, 255, 255).setUv(0.5F, 1.0F)
                .setOverlay(packedOverlay).setLight(packedLight).setNormal(leftPose, 0.0F, 0.0F, 1.0F);
        poseStack.popPose();

        // flip_page2 sits on the physical LEFT side (-X in camera space, -Z inner normal).
        // Sample left atlas half [0.0, 0.5]: spine (PAGE_MIN_X) = 0.5, outer left (PAGE_MAX_X) = 0.0.
        poseStack.pushPose();
        poseStack.translate(pageShiftX, 0.0F, 0.0F);
        poseStack.mulPose(Axis.YP.rotation(flip2YRot));
        PoseStack.Pose rightPose = poseStack.last();
        vc.addVertex(rightPose, PAGE_MIN_X, PAGE_MAX_Y, -SURFACE_OFFSET)
                .setColor(255, 255, 255, 255).setUv(0.5F, 1.0F)
                .setOverlay(packedOverlay).setLight(packedLight).setNormal(rightPose, 0.0F, 0.0F, -1.0F);
        vc.addVertex(rightPose, PAGE_MIN_X, PAGE_MIN_Y, -SURFACE_OFFSET)
                .setColor(255, 255, 255, 255).setUv(0.5F, 0.0F)
                .setOverlay(packedOverlay).setLight(packedLight).setNormal(rightPose, 0.0F, 0.0F, -1.0F);
        vc.addVertex(rightPose, PAGE_MAX_X, PAGE_MIN_Y, -SURFACE_OFFSET)
                .setColor(255, 255, 255, 255).setUv(0.0F, 0.0F)
                .setOverlay(packedOverlay).setLight(packedLight).setNormal(rightPose, 0.0F, 0.0F, -1.0F);
        vc.addVertex(rightPose, PAGE_MAX_X, PAGE_MAX_Y, -SURFACE_OFFSET)
                .setColor(255, 255, 255, 255).setUv(0.0F, 1.0F)
                .setOverlay(packedOverlay).setLight(packedLight).setNormal(rightPose, 0.0F, 0.0F, -1.0F);
        poseStack.popPose();
    }
}
