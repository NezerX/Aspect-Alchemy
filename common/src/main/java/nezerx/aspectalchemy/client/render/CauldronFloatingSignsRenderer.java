package nezerx.aspectalchemy.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import nezerx.aspectalchemy.alchemy.CauldronVisualState;
import nezerx.aspectalchemy.client.ClientCauldronCache;
import nezerx.aspectalchemy.client.ClientGuideState;
import nezerx.aspectalchemy.util.RomanNumerals;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws compact floating world-space signs above the active cauldron currently targeted
 * while holding {@code Biblos Alchemeia} in main or offhand, submitted natively via
 * 26.4's {@link SubmitNodeCollector}. Complements Jade without hiding or replacing it.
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
    private static final ItemStackRenderState ITEM_RENDER_STATE = new ItemStackRenderState();

    private CauldronFloatingSignsRenderer() {}

    public static void submit(LevelRenderState levelRenderState, SubmitNodeCollector collector) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.gui.screen() != null) {
            return;
        }
        if (!ClientGuideState.isHoldingGuide(mc)) {
            return;
        }
        BlockPos pos = ClientGuideState.getLookedAtActiveCauldron(mc);
        if (pos == null) {
            return;
        }
        Identifier dim = mc.level.dimension().identifier();
        CauldronVisualState visual = ClientCauldronCache.get(dim, pos);
        if (visual == null) {
            return;
        }

        List<ItemStack> ingredients = resolveIngredients(visual);
        List<CauldronVisualState.EffectEntry> effects = visual.brewedEffects();
        boolean hasDye = visual.hasLoadedDye() && !visual.loadedDyeName().isEmpty();
        int boilSeconds = visual.getRemainingBoilSeconds();

        if (ingredients.isEmpty() && effects.isEmpty() && !hasDye && boilSeconds <= 0) {
            return;
        }

        CameraRenderState cam = levelRenderState.cameraRenderState;
        if (cam == null || cam.pos == null || cam.orientation == null) {
            return;
        }
        Vec3 camPos = cam.pos;
        float time = levelRenderState.gameTime + levelRenderState.worldPartialTicks;
        double bob = Math.sin(time * 0.08D) * 0.025D;

        POSE_STACK.setIdentity();
        POSE_STACK.pushPose();
        try {
            POSE_STACK.translate(
                    pos.getX() + 0.5D - camPos.x,
                    pos.getY() + 1.50D + bob - camPos.y,
                    pos.getZ() + 0.5D - camPos.z
            );
            POSE_STACK.rotate(cam.orientation);
            POSE_STACK.scale(0.022F, 0.022F, 0.022F);

            Font font = mc.font;
            if (hasDye) {
                submitDyeSign(POSE_STACK, collector, font, visual, dim, pos, levelRenderState.gameTime);
            } else {
                submitBrewSign(mc, POSE_STACK, collector, font, ingredients, effects, boilSeconds);
            }
        } finally {
            POSE_STACK.popPose();
        }
    }

    private static void submitDyeSign(
            PoseStack poseStack,
            SubmitNodeCollector collector,
            Font font,
            CauldronVisualState visual,
            Identifier dim,
            BlockPos pos,
            long gameTime
    ) {
        int rgb = ClientCauldronCache.resolveDyeColor(dim, pos, visual.waterColor(), visual.waterColor(), gameTime);
        Component label = Component.translatable("color.minecraft." + visual.loadedDyeName());
        int textW = font.width(label);
        float swatchW = 9.0F;
        float gap = 4.0F;
        float totalW = swatchW + gap + textW;
        float halfW = totalW / 2.0F + 5.0F;
        float halfH = 8.0F;

        submitCard(poseStack, collector, -halfW, -halfH, halfW, halfH);

        float sx = -totalW / 2.0F;
        collector.submitTextBackground(poseStack, sx, -4.5F, sx + swatchW, 4.5F, 0xFF000000 | (rgb & 0x00FFFFFF), Font.DisplayMode.NORMAL, FULL_BRIGHT);

        poseStack.pushPose();
        poseStack.translate(sx + swatchW + gap, 4.0F, 0.08F);
        poseStack.scale(1.0F, -1.0F, 1.0F);
        collector.submitText(poseStack, 0.0F, 0.0F, label.getVisualOrderText(), false, Font.DisplayMode.NORMAL, FULL_BRIGHT, TEXT_LIGHT, 0, 0);
        poseStack.popPose();
    }

    private static void submitBrewSign(
            Minecraft mc,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            Font font,
            List<ItemStack> ingredients,
            List<CauldronVisualState.EffectEntry> effects,
            int boilSeconds
    ) {
        float itemStep = 14.0F;
        float effStep = 16.0F;
        float dividerW = (!ingredients.isEmpty() && !effects.isEmpty()) ? 6.0F : 0.0F;
        String timerStr = boilSeconds > 0 ? boilSeconds + "s" : "";
        float timerW = timerStr.isEmpty() ? 0.0F : (font.width(timerStr) + 6.0F);

        float totalW = ingredients.size() * itemStep + dividerW + effects.size() * effStep + timerW;
        if (totalW <= 0.0F) {
            return;
        }
        float halfW = totalW / 2.0F + 4.0F;
        float halfH = 8.5F;

        submitCard(poseStack, collector, -halfW, -halfH, halfW, halfH);

        float cursor = -totalW / 2.0F;

        // Ingredient item icons
        for (ItemStack stack : ingredients) {
            ITEM_RENDER_STATE.clear();
            mc.getItemModelResolver().updateForTopItem(
                    ITEM_RENDER_STATE, stack, ItemDisplayContext.GUI, mc.level, null, 0
            );
            poseStack.pushPose();
            poseStack.translate(cursor + 6.5F, 0.0F, 0.12F);
            poseStack.scale(12.0F, 12.0F, 0.5F);
            ITEM_RENDER_STATE.submit(poseStack, collector, FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();
            cursor += itemStep;
        }

        // Divider between ingredients and brewed effects
        if (dividerW > 0.0F) {
            collector.submitTextBackground(poseStack, cursor + 2.5F, -6.0F, cursor + 3.5F, 6.0F, DIVIDER_COLOR, Font.DisplayMode.NORMAL, FULL_BRIGHT);
            cursor += dividerW;
        }

        // Brewed effects (mob_effect sprite + compact Roman numeral)
        for (CauldronVisualState.EffectEntry eff : effects) {
            Identifier tex = Identifier.fromNamespaceAndPath(
                    eff.id().getNamespace(),
                    "textures/mob_effect/" + eff.id().getPath() + ".png"
            );
            float x0 = cursor + 1.0F;
            float x1 = cursor + 13.0F;
            collector.submitCustomGeometry(
                    poseStack,
                    RenderTypes.entityTranslucent(tex),
                    (pose, vc) -> emitSpriteQuad(pose, vc, x0, -6.0F, x1, 6.0F, 0.08F)
            );
            if (eff.amplifier() > 0) {
                String num = RomanNumerals.format(Math.clamp(eff.amplifier() + 1, 1, 10));
                Component numComp = Component.literal(num);
                poseStack.pushPose();
                poseStack.translate(cursor + 11.5F, -1.0F, 0.15F);
                poseStack.scale(0.65F, -0.65F, 1.0F);
                collector.submitText(
                        poseStack,
                        -font.width(num) / 2.0F,
                        0.0F,
                        numComp.getVisualOrderText(),
                        true,
                        Font.DisplayMode.NORMAL,
                        FULL_BRIGHT,
                        TEXT_LIGHT,
                        0,
                        0
                );
                poseStack.popPose();
            }
            cursor += effStep;
        }

        // Compact boiling countdown
        if (!timerStr.isEmpty()) {
            Component timerComp = Component.literal(timerStr);
            poseStack.pushPose();
            poseStack.translate(cursor + 3.0F, 4.0F, 0.08F);
            poseStack.scale(1.0F, -1.0F, 1.0F);
            collector.submitText(poseStack, 0.0F, 0.0F, timerComp.getVisualOrderText(), false, Font.DisplayMode.NORMAL, FULL_BRIGHT, TEXT_TIMER, 0, 0);
            poseStack.popPose();
        }
    }

    private static List<ItemStack> resolveIngredients(CauldronVisualState visual) {
        INGREDIENT_BUFFER.clear();
        for (Identifier id : visual.ingredientIds()) {
            Item item = BuiltInRegistries.ITEM.getValue(id);
            ItemStack stack = new ItemStack(item);
            if (!stack.isEmpty()) {
                INGREDIENT_BUFFER.add(stack);
            }
        }
        return INGREDIENT_BUFFER;
    }

    private static void submitCard(
            PoseStack poseStack,
            SubmitNodeCollector collector,
            float x0, float y0, float x1, float y1
    ) {
        collector.submitTextBackground(poseStack, x0, y0, x1, y1, BG_COLOR, Font.DisplayMode.NORMAL, FULL_BRIGHT);
        poseStack.pushPose();
        poseStack.translate(0.0F, 0.0F, 0.02F);
        collector.submitTextBackground(poseStack, x0, y1 - 1.0F, x1, y1, GOLD_TRIM, Font.DisplayMode.NORMAL, FULL_BRIGHT);
        collector.submitTextBackground(poseStack, x0, y0, x1, y0 + 1.0F, GOLD_TRIM, Font.DisplayMode.NORMAL, FULL_BRIGHT);
        poseStack.popPose();
    }

    private static void emitSpriteQuad(
            PoseStack.Pose pose,
            VertexConsumer vc,
            float x0, float y0, float x1, float y1, float z
    ) {
        vc.addVertex(pose, x0, y0, z).setColor(255, 255, 255, 255).setUv(0.0F, 1.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0.0F, 0.0F, 1.0F);
        vc.addVertex(pose, x1, y0, z).setColor(255, 255, 255, 255).setUv(1.0F, 1.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0.0F, 0.0F, 1.0F);
        vc.addVertex(pose, x1, y1, z).setColor(255, 255, 255, 255).setUv(1.0F, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0.0F, 0.0F, 1.0F);
        vc.addVertex(pose, x0, y1, z).setColor(255, 255, 255, 255).setUv(0.0F, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0.0F, 0.0F, 1.0F);
    }
}
