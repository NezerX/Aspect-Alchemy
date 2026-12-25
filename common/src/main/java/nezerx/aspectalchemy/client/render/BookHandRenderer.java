package nezerx.aspectalchemy.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.BookModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.client.ClientGuideState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Renders {@code Biblos Alchemeia} as an animated vanilla {@link BookModel} strictly in hand
 * (1st/3rd person, main &amp; offhand), displaying the last opened chapter's title and icon on the
 * open spread. Inventory/GUI/ground/item frames keep the classic 2D sprite.
 */
public final class BookHandRenderer {
    private static final ResourceLocation BOOK_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "textures/entity/biblos_alchemeia_book.png");

    private static final int PAGE_INK = 0xFF3A2E1F;
    private static final int PAGE_GOLD = 0xFFB88B30;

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

        BookModel model = getBookModel();
        float leftFlip = Mth.clamp(flip, 0.0F, 1.0F);
        float rightFlip = Mth.clamp(flip * 0.5F, 0.0F, 1.0F);
        model.setupAnim(time * 0.3F, leftFlip, rightFlip, open);

        poseStack.pushPose();
        applyHandTransform(poseStack, displayContext, leftHand, open);

        VertexConsumer vc = bufferSource.getBuffer(RenderType.entitySolid(BOOK_TEXTURE));
        model.renderToBuffer(poseStack, vc, packedLight, packedOverlay, -1);

        if (open > 0.15F) {
            float pageAlpha = Mth.clamp((open - 0.15F) / 0.35F, 0.0F, 1.0F);
            renderSpreadContent(mc, poseStack, bufferSource, packedLight, pageAlpha, time, open);
        }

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
            // Smoothly transition from an upright closed tome tucked in the palm to an open spread
            // facing upward & toward the player below the crosshair (YP(+90) * ZP(+122) keeps
            // local +X open-pages pointing (+Y, +Z), local -Y top pointing (+Y, -Z), and L/R aligned).
            poseStack.translate(
                    sign * Mth.lerp(open, 0.06F, -0.02F),
                    Mth.lerp(open, -0.02F, 0.04F),
                    Mth.lerp(open, -0.04F, 0.04F)
            );
            float yaw = 90.0F - sign * Mth.lerp(open, 14.0F, 8.0F);
            float pitchZ = Mth.lerp(open, 160.0F, 122.0F);
            float rollX = sign * Mth.lerp(open, 6.0F, 0.0F);
            poseStack.mulPose(Axis.YP.rotationDegrees(yaw));
            poseStack.mulPose(Axis.ZP.rotationDegrees(pitchZ));
            if (rollX != 0.0F) {
                poseStack.mulPose(Axis.XP.rotationDegrees(rollX));
            }
            float s = Mth.lerp(open, 0.85F, 0.98F);
            poseStack.scale(s, s, s);
        } else {
            // Third-person holding pose (mirrored across hands, pages open upward toward holder)
            poseStack.translate(0.0F, 0.04F, -0.04F);
            float yaw = 90.0F - sign * 10.0F;
            float pitchZ = Mth.lerp(open, 152.0F, 118.0F);
            poseStack.mulPose(Axis.YP.rotationDegrees(yaw));
            poseStack.mulPose(Axis.ZP.rotationDegrees(pitchZ));
            poseStack.scale(0.72F, 0.72F, 0.72F);
        }
    }

    private static void renderSpreadContent(
            Minecraft mc,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            float pageAlpha,
            float time,
            float open
    ) {
        // Match BookModel's exact open-angle math so text/icon lie flat on the open pages
        float openAngle = (Mth.sin(time * 0.3F * 0.02F) * 0.1F + 1.25F) * open;
        float pageShiftX = Mth.sin(openAngle);
        int alphaByte = Math.round(pageAlpha * 255.0F);
        if (alphaByte < 8) {
            return;
        }
        int inkColor = (alphaByte << 24) | (PAGE_INK & 0x00FFFFFF);
        int goldColor = (alphaByte << 24) | (PAGE_GOLD & 0x00FFFFFF);

        Component title = ClientGuideState.getLastEntryTitle();
        ItemStack icon = ClientGuideState.getLastEntryIcon();
        Font font = mc.font;

        // Right page plane (local -Z is the visible inner face; scale Z negative so +X reads
        // left-to-right, +Y runs down toward bottom of book, and glyph front faces the viewer).
        poseStack.pushPose();
        poseStack.translate(pageShiftX / 16.0F, 0.0F, 0.0F);
        poseStack.mulPose(Axis.YP.rotation(-openAngle));
        poseStack.translate(0.165F, 0.0F, -0.025F);
        poseStack.scale(0.0042F, 0.0042F, -0.0042F);

        if (title != null && !title.getString().isEmpty()) {
            List<FormattedCharSequence> lines = font.split(title, 54);
            int maxLines = Math.min(lines.size(), 3);
            float startY = -18.0F - (maxLines - 1) * 4.5F;
            for (int i = 0; i < maxLines; i++) {
                FormattedCharSequence line = lines.get(i);
                int w = font.width(line);
                font.drawInBatch(
                        line, -w / 2.0F, startY + i * 10.0F, inkColor, false,
                        poseStack.last().pose(), bufferSource, Font.DisplayMode.NORMAL, 0, packedLight
                );
            }
            font.drawInBatch(
                    Component.literal("✦"), -font.width("✦") / 2.0F, 18.0F, goldColor, false,
                    poseStack.last().pose(), bufferSource, Font.DisplayMode.NORMAL, 0, packedLight
            );
        } else {
            // Neutral star-rune page before any chapter is opened (or when Modonomicon is absent)
            poseStack.scale(1.6F, 1.6F, 1.6F);
            font.drawInBatch(
                    Component.literal("✦"), -font.width("✦") / 2.0F, -4.0F, goldColor, false,
                    poseStack.last().pose(), bufferSource, Font.DisplayMode.NORMAL, 0, packedLight
            );
        }
        poseStack.popPose();

        // Left page plane (local +Z is the visible inner face; rotate ZP 180 so the GUI icon
        // stands right-side up with proper +1 determinant lighting facing the viewer).
        if (!icon.isEmpty()) {
            poseStack.pushPose();
            poseStack.translate(pageShiftX / 16.0F, 0.0F, 0.0F);
            poseStack.mulPose(Axis.YP.rotation(openAngle));
            poseStack.translate(0.165F, 0.0F, 0.025F);
            poseStack.mulPose(Axis.ZP.rotationDegrees(180.0F));
            poseStack.scale(0.14F, 0.14F, 0.015F);
            mc.getItemRenderer().renderStatic(
                    icon, ItemDisplayContext.GUI, packedLight, OverlayTexture.NO_OVERLAY,
                    poseStack, bufferSource, mc.level, 0
            );
            poseStack.popPose();
        }
    }
}
