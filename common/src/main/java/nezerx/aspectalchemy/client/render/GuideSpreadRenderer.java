package nezerx.aspectalchemy.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.object.book.BookModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.state.LecternRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import nezerx.aspectalchemy.client.ClientGuideState;
import nezerx.aspectalchemy.config.AlchemyConfig;
import nezerx.aspectalchemy.item.GuideBookmark;
import org.jetbrains.annotations.Nullable;

/**
 * Pure-common renderer placing baked double-page Modonomicon spread textures directly onto
 * the open inner faces of vanilla {@code BookModel}'s {@code flip_page1} and {@code flip_page2}
 * via 26.4's {@link SubmitNodeCollector}.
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

    public static void submitOnLectern(
            LecternRenderState state,
            @Nullable GuideBookmark bookmark,
            PoseStack poseStack,
            SubmitNodeCollector collector
    ) {
        if (!AlchemyConfig.get().renderGuidePagesOnLectern) {
            return;
        }
        GuideBookmark effective = (bookmark == null || bookmark.entryId() == null)
                ? ClientGuideState.DEFAULT_VISUAL_BOOKMARK
                : bookmark;
        ClientGuideState.BakedSpread baked = ClientGuideState.requestOrGetBakedSpread(effective);
        if (baked == null) {
            return;
        }

        poseStack.pushPose();
        // Match vanilla LecternRenderer transform identically
        poseStack.translate(0.5F, 1.0625F, 0.5F);
        poseStack.rotateDegrees(Axis.YP, -state.yRot);
        poseStack.rotateDegrees(Axis.ZP, 67.5F);
        poseStack.translate(0.0F, -0.125F, 0.0F);

        // Matches LecternRenderer.BOOK_STATE = BookModel.State.forAnimation(0.0F, 0.1F, 0.9F, 1.2F)
        BookModel.State bookState = BookModel.State.forAnimation(0.0F, 0.1F, 0.9F, 1.2F);
        submitOpenSpreadQuads(poseStack, collector, baked, bookState, state.lightCoords, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();
    }

    public static void submitInHand(
            PoseStack poseStack,
            SubmitNodeCollector collector,
            BookModel.State bookState,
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
        submitOpenSpreadQuads(poseStack, collector, baked, bookState, packedLight, packedOverlay);
    }

    private static void submitOpenSpreadQuads(
            PoseStack poseStack,
            SubmitNodeCollector collector,
            ClientGuideState.BakedSpread baked,
            BookModel.State bookState,
            int packedLight,
            int packedOverlay
    ) {
        float openAngle = bookState.openness();
        float pageShiftX = Mth.sin(openAngle) * PX;
        float flip1YRot = openAngle - 2.0F * openAngle * bookState.pageFlip1();
        float flip2YRot = openAngle - 2.0F * openAngle * bookState.pageFlip2();

        // flip_page1 sits on the physical RIGHT side (+X in camera space, +Z inner normal).
        // Sample right atlas half [0.5, 1.0]: spine (PAGE_MIN_X) = 0.5, outer right (PAGE_MAX_X) = 1.0.
        poseStack.pushPose();
        poseStack.translate(pageShiftX, 0.0F, 0.0F);
        poseStack.rotate(Axis.YP, flip1YRot);
        collector.submitCustomGeometry(
                poseStack,
                RenderTypes.entityTranslucent(baked.textureId()),
                (pose, vc) -> emitRightPageQuad(pose, vc, packedLight, packedOverlay)
        );
        poseStack.popPose();

        // flip_page2 sits on the physical LEFT side (-X in camera space, -Z inner normal).
        // Sample left atlas half [0.0, 0.5]: spine (PAGE_MIN_X) = 0.5, outer left (PAGE_MAX_X) = 0.0.
        poseStack.pushPose();
        poseStack.translate(pageShiftX, 0.0F, 0.0F);
        poseStack.rotate(Axis.YP, flip2YRot);
        collector.submitCustomGeometry(
                poseStack,
                RenderTypes.entityTranslucent(baked.textureId()),
                (pose, vc) -> emitLeftPageQuad(pose, vc, packedLight, packedOverlay)
        );
        poseStack.popPose();
    }

    // CCW winding matching outward normals so MC 26.4 entity.vsh PER_FACE_LIGHTING picks
    // gl_FrontFacing (vertexPerFaceColorFront) instead of negated vertexPerFaceColorBack (~0.40 ambient).
    private static void emitRightPageQuad(PoseStack.Pose pose, VertexConsumer vc, int packedLight, int packedOverlay) {
        vc.addVertex(pose, PAGE_MIN_X, PAGE_MAX_Y, SURFACE_OFFSET)
                .setColor(255, 255, 255, 255).setUv(0.5F, 1.0F)
                .setOverlay(packedOverlay).setLight(packedLight).setNormal(pose, 0.0F, 0.0F, 1.0F);
        vc.addVertex(pose, PAGE_MIN_X, PAGE_MIN_Y, SURFACE_OFFSET)
                .setColor(255, 255, 255, 255).setUv(0.5F, 0.0F)
                .setOverlay(packedOverlay).setLight(packedLight).setNormal(pose, 0.0F, 0.0F, 1.0F);
        vc.addVertex(pose, PAGE_MAX_X, PAGE_MIN_Y, SURFACE_OFFSET)
                .setColor(255, 255, 255, 255).setUv(1.0F, 0.0F)
                .setOverlay(packedOverlay).setLight(packedLight).setNormal(pose, 0.0F, 0.0F, 1.0F);
        vc.addVertex(pose, PAGE_MAX_X, PAGE_MAX_Y, SURFACE_OFFSET)
                .setColor(255, 255, 255, 255).setUv(1.0F, 1.0F)
                .setOverlay(packedOverlay).setLight(packedLight).setNormal(pose, 0.0F, 0.0F, 1.0F);
    }

    private static void emitLeftPageQuad(PoseStack.Pose pose, VertexConsumer vc, int packedLight, int packedOverlay) {
        vc.addVertex(pose, PAGE_MAX_X, PAGE_MAX_Y, -SURFACE_OFFSET)
                .setColor(255, 255, 255, 255).setUv(0.0F, 1.0F)
                .setOverlay(packedOverlay).setLight(packedLight).setNormal(pose, 0.0F, 0.0F, -1.0F);
        vc.addVertex(pose, PAGE_MAX_X, PAGE_MIN_Y, -SURFACE_OFFSET)
                .setColor(255, 255, 255, 255).setUv(0.0F, 0.0F)
                .setOverlay(packedOverlay).setLight(packedLight).setNormal(pose, 0.0F, 0.0F, -1.0F);
        vc.addVertex(pose, PAGE_MIN_X, PAGE_MIN_Y, -SURFACE_OFFSET)
                .setColor(255, 255, 255, 255).setUv(0.5F, 0.0F)
                .setOverlay(packedOverlay).setLight(packedLight).setNormal(pose, 0.0F, 0.0F, -1.0F);
        vc.addVertex(pose, PAGE_MIN_X, PAGE_MAX_Y, -SURFACE_OFFSET)
                .setColor(255, 255, 255, 255).setUv(0.5F, 1.0F)
                .setOverlay(packedOverlay).setLight(packedLight).setNormal(pose, 0.0F, 0.0F, -1.0F);
    }
}
