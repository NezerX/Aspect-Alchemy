package nezerx.aspectalchemy.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import nezerx.aspectalchemy.alchemy.CauldronManager;
import nezerx.aspectalchemy.alchemy.CauldronVisualState;
import nezerx.aspectalchemy.alchemy.DyeMixer;
import nezerx.aspectalchemy.client.ClientCauldronCache;
import nezerx.aspectalchemy.client.ClientGuideState;
import nezerx.aspectalchemy.util.RomanNumerals;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws compact floating world-space signs above the active cauldron currently targeted
 * while holding {@code Biblos Alchemeia} in main or offhand.
 */
public final class CauldronFloatingSignsRenderer {
    private static final int FULL_BRIGHT = 0xF000F0;
    private static final int BG_COLOR = 0xB80E172E;
    private static final int GOLD_TRIM = 0xE0C8A252;
    private static final int DIVIDER_COLOR = 0x90C8A252;
    private static final int TEXT_LIGHT = 0xFFF2E8D0;
    private static final int TEXT_TIMER = 0xFF7AD7F0;
    private static final PoseStack POSE_STACK = new PoseStack();
    private static final List<ItemStack> INGREDIENT_BUFFER = new ArrayList<>();

    private CauldronFloatingSignsRenderer() {}

    public static void render(Camera camera, Matrix4f frustumMatrix, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.screen != null) {
            return;
        }
        if (!ClientGuideState.isHoldingGuide(mc)) {
            return;
        }
        BlockPos pos = ClientGuideState.getLookedAtActiveCauldron(mc);
        if (pos == null) {
            return;
        }
        ResourceLocation dim = mc.level.dimension().location();
        CauldronVisualState visual = ClientCauldronCache.get(dim, pos);
        if (visual == null) {
            return;
        }

        List<ItemStack> ingredients = resolveIngredients(visual);
        List<CauldronVisualState.EffectSummary> effects = visual.effects();
        boolean hasDye = visual.hasLoadedDye();
        int heatMult = Math.max(1, CauldronManager.getHeatMultiplier(mc.level, pos));
        int boilSeconds = visual.getRemainingBoilSeconds(heatMult);

        if (ingredients.isEmpty() && effects.isEmpty() && !hasDye && boilSeconds <= 0) {
            return;
        }

        Vec3 camPos = camera.getPosition();
        float time = mc.level.getGameTime() + partialTick;
        double bob = Math.sin(time * 0.08D) * 0.025D;

        POSE_STACK.setIdentity();
        POSE_STACK.pushPose();
        try {
            POSE_STACK.mulPoseMatrix(frustumMatrix);
            POSE_STACK.translate(
                    pos.getX() + 0.5D - camPos.x,
                    pos.getY() + 1.50D + bob - camPos.y,
                    pos.getZ() + 0.5D - camPos.z
            );
            POSE_STACK.mulPose(camera.rotation());
            POSE_STACK.scale(0.022F, 0.022F, 0.022F);

            MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
            Font font = mc.font;

            RenderSystem.enableDepthTest();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();

            if (hasDye) {
                renderDyeSign(POSE_STACK, buffers, font, visual, dim, pos, mc.level.getGameTime());
            } else {
                renderBrewSign(mc, POSE_STACK, buffers, font, ingredients, effects, boilSeconds);
            }

            buffers.endBatch();
        } finally {
            POSE_STACK.popPose();
        }
    }

    private static void renderDyeSign(
            PoseStack poseStack,
            MultiBufferSource.BufferSource buffers,
            Font font,
            CauldronVisualState visual,
            ResourceLocation dim,
            BlockPos pos,
            long gameTime
    ) {
        int rgb = ClientCauldronCache.resolveDyeColor(dim, pos, visual.waterColor(), visual.waterColor(), gameTime);
        String dyeName = DyeMixer.findNearestDyeColor(rgb).getName();
        Component label = Component.translatable("color.minecraft." + dyeName);
        int textW = font.width(label);
        float swatchW = 9.0F;
        float gap = 4.0F;
        float totalW = swatchW + gap + textW;
        float padX = 5.0F;
        float halfW = totalW / 2.0F + padX;
        float halfH = 8.5F;

        drawCard(poseStack, buffers, -halfW, -halfH, halfW, halfH);

        float x0 = -totalW / 2.0F;
        drawSolidQuad(poseStack, buffers, x0, -4.5F, x0 + swatchW, 4.5F, -0.05F, 0xFF000000 | rgb);

        poseStack.pushPose();
        poseStack.translate(x0 + swatchW + gap, 4.0F, -0.08F);
        poseStack.scale(1.0F, -1.0F, 1.0F);
        font.drawInBatch(
                label, 0.0F, 0.0F, TEXT_LIGHT, false,
                poseStack.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, FULL_BRIGHT
        );
        poseStack.popPose();
    }

    private static void renderBrewSign(
            Minecraft mc,
            PoseStack poseStack,
            MultiBufferSource.BufferSource buffers,
            Font font,
            List<ItemStack> ingredients,
            List<CauldronVisualState.EffectSummary> effects,
            int boilSeconds
    ) {
        float itemStep = 14.0F;
        float effStep = 15.0F;
        float itemsW = ingredients.size() * itemStep;
        float dividerW = (!ingredients.isEmpty() && !effects.isEmpty()) ? 6.0F : 0.0F;
        float effsW = effects.size() * effStep;
        String timerStr = boilSeconds > 0 ? boilSeconds + "s" : "";
        float timerW = timerStr.isEmpty() ? 0.0F : (font.width(timerStr) + 6.0F);

        float totalW = itemsW + dividerW + effsW + timerW;
        float padX = 5.0F;
        float halfW = totalW / 2.0F + padX;
        float halfH = 9.0F;

        drawCard(poseStack, buffers, -halfW, -halfH, halfW, halfH);

        float cursor = -totalW / 2.0F;
        for (ItemStack stack : ingredients) {
            poseStack.pushPose();
            poseStack.translate(cursor + 6.5F, 0.0F, -0.25F);
            poseStack.scale(12.0F, 12.0F, 0.2F);
            mc.getItemRenderer().renderStatic(
                    stack, ItemDisplayContext.GUI, FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    poseStack, buffers, mc.level, 0
            );
            poseStack.popPose();
            cursor += itemStep;
        }

        if (dividerW > 0.0F) {
            drawSolidQuad(poseStack, buffers, cursor + 2.5F, -6.0F, cursor + 3.5F, 6.0F, -0.05F, DIVIDER_COLOR);
            cursor += dividerW;
        }

        for (CauldronVisualState.EffectSummary eff : effects) {
            ResourceLocation tex = new ResourceLocation(
                    eff.effectId().getNamespace(),
                    "textures/mob_effect/" + eff.effectId().getPath() + ".png"
            );
            drawTexturedQuad(poseStack, buffers, tex, cursor + 1.0F, -6.0F, cursor + 13.0F, 6.0F, -0.08F);
            if (eff.amplifier() > 0) {
                String num = RomanNumerals.format(Mth.clamp(eff.amplifier() + 1, 1, 10));
                poseStack.pushPose();
                poseStack.translate(cursor + 11.5F, -1.0F, -0.15F);
                poseStack.scale(0.65F, -0.65F, 1.0F);
                font.drawInBatch(
                        num, -font.width(num) / 2.0F, 0.0F, TEXT_LIGHT, true,
                        poseStack.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, FULL_BRIGHT
                );
                poseStack.popPose();
            }
            cursor += effStep;
        }

        if (!timerStr.isEmpty()) {
            poseStack.pushPose();
            poseStack.translate(cursor + 3.0F, 4.0F, -0.08F);
            poseStack.scale(1.0F, -1.0F, 1.0F);
            font.drawInBatch(
                    timerStr, 0.0F, 0.0F, TEXT_TIMER, false,
                    poseStack.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, FULL_BRIGHT
            );
            poseStack.popPose();
        }
    }

    private static List<ItemStack> resolveIngredients(CauldronVisualState visual) {
        INGREDIENT_BUFFER.clear();
        for (ResourceLocation id : visual.ingredients()) {
            Item item = BuiltInRegistries.ITEM.get(id);
            ItemStack stack = new ItemStack(item);
            if (!stack.isEmpty()) {
                INGREDIENT_BUFFER.add(stack);
            }
        }
        return INGREDIENT_BUFFER;
    }

    private static void drawCard(PoseStack poseStack, MultiBufferSource.BufferSource buffers, float x0, float y0, float x1, float y1) {
        drawSolidQuad(poseStack, buffers, x0, y0, x1, y1, 0.0F, BG_COLOR);
        drawSolidQuad(poseStack, buffers, x0, y1 - 1.0F, x1, y1, -0.02F, GOLD_TRIM);
        drawSolidQuad(poseStack, buffers, x0, y0, x1, y0 + 1.0F, -0.02F, GOLD_TRIM);
        buffers.endBatch(RenderType.textBackground());
    }

    private static void drawSolidQuad(
            PoseStack poseStack,
            MultiBufferSource buffers,
            float x0, float y0, float x1, float y1, float z,
            int argb
    ) {
        int a = (argb >> 24) & 0xFF;
        int r = (argb >> 16) & 0xFF;
        int g = (argb >> 8) & 0xFF;
        int b = argb & 0xFF;
        Matrix4f mat = poseStack.last().pose();
        VertexConsumer vc = buffers.getBuffer(RenderType.textBackground());
        vc.vertex(mat, x0, y0, z).color(r, g, b, a).uv2(FULL_BRIGHT).endVertex();
        vc.vertex(mat, x0, y1, z).color(r, g, b, a).uv2(FULL_BRIGHT).endVertex();
        vc.vertex(mat, x1, y1, z).color(r, g, b, a).uv2(FULL_BRIGHT).endVertex();
        vc.vertex(mat, x1, y0, z).color(r, g, b, a).uv2(FULL_BRIGHT).endVertex();
    }

    private static void drawTexturedQuad(
            PoseStack poseStack,
            MultiBufferSource buffers,
            ResourceLocation texture,
            float x0, float y0, float x1, float y1, float z
    ) {
        PoseStack.Pose pose = poseStack.last();
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(texture));
        vc.vertex(pose.pose(), x0, y0, z).color(255, 255, 255, 255).uv(0.0F, 1.0F).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(FULL_BRIGHT).normal(pose.normal(), 0.0F, 0.0F, -1.0F).endVertex();
        vc.vertex(pose.pose(), x0, y1, z).color(255, 255, 255, 255).uv(0.0F, 0.0F).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(FULL_BRIGHT).normal(pose.normal(), 0.0F, 0.0F, -1.0F).endVertex();
        vc.vertex(pose.pose(), x1, y1, z).color(255, 255, 255, 255).uv(1.0F, 0.0F).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(FULL_BRIGHT).normal(pose.normal(), 0.0F, 0.0F, -1.0F).endVertex();
        vc.vertex(pose.pose(), x1, y0, z).color(255, 255, 255, 255).uv(1.0F, 1.0F).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(FULL_BRIGHT).normal(pose.normal(), 0.0F, 0.0F, -1.0F).endVertex();
    }
}
