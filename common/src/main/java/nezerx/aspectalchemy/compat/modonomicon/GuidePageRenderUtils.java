package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.api.multiblock.Multiblock;
import com.klikli_dev.modonomicon.client.gui.book.entry.BookEntryScreen;
import com.klikli_dev.modonomicon.client.render.state.pip.GuiMultiblockRenderState;
import com.klikli_dev.modonomicon.multiblock.DenseMultiblock;
import com.klikli_dev.modonomicon.multiblock.matcher.DisplayOnlyMatcher;
import com.mojang.datafixers.util.Pair;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.data.AspectAlchemyData;
import nezerx.aspectalchemy.util.RomanNumerals;
import org.joml.Matrix3x2fStack;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Shared client-side drawing helpers for custom Modonomicon 26.4 guidebook pages.
 */
final class GuidePageRenderUtils {
    static final int INK_COLOR = 0xFF3A2E1F;
    static final int MUTED_INK_COLOR = 0xFF6E5B43;
    static final int GOLD_LABEL_COLOR = 0xFF8A5A00;
    static final int CHECK_COLOR = 0xFF2D7A32;
    static final int CROSS_COLOR = 0xFFA32626;
    static final int GOLD_BORDER = 0xFFE6B422;
    static final int GOLD_FILL = 0x33FFD54A;
    static final int CARD_FILL = 0x1A8B6F47;
    static final int CARD_BORDER = 0x456B5030;
    static final int SLOT_FILL = 0x1E8B6F47;
    static final int SLOT_FILL_HOVER = 0x488B6F47;
    static final int SLOT_BORDER = 0x486B5030;
    static final int SLOT_BORDER_HOVER = 0x886B5030;

    static final FontDescription.Resource ALT_FONT_DESC =
            new FontDescription.Resource(Identifier.withDefaultNamespace("alt"));

    private static final SpriteId WATER_STILL_SPRITE =
            new SpriteId(TextureAtlas.LOCATION_BLOCKS, Identifier.withDefaultNamespace("block/water_still"));

    private static final RandomSource RANDOM = RandomSource.create();

    private static final Identifier INLINE_EMPTY_CAULDRON_ID =
            Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "inline_empty_cauldron");
    private static final Identifier INLINE_LAVA_CAULDRON_ID =
            Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "inline_lava_cauldron");

    private static volatile Multiblock EMPTY_CAULDRON_MB;
    private static volatile Multiblock LAVA_CAULDRON_MB;
    private static final Map<BlockPos, BlockEntity> EMPTY_BE_CACHE = new HashMap<>();
    private static final Set<BlockEntity> EMPTY_ERRORED_BE = new HashSet<>();
    private static final Map<BlockPos, BlockEntity> LAVA_BE_CACHE = new HashMap<>();
    private static final Set<BlockEntity> LAVA_ERRORED_BE = new HashSet<>();

    private static volatile boolean pipFieldsInit = false;
    private static volatile boolean pipFieldsFailed = false;
    private static volatile boolean pipRuntimeLogged = false;
    private static Field scissorStackField;
    private static Field guiRenderStateField;
    private static Method scissorPeekMethod;

    private GuidePageRenderUtils() {}

    static void drawCard(GuiGraphicsExtractor extractor, int x, int y, int width, int height) {
        extractor.fill(x, y, x + width, y + height, CARD_FILL);
        drawBorder(extractor, x, y, width, height, CARD_BORDER);
    }

    static void drawSlot(GuiGraphicsExtractor extractor, int x, int y, int size, boolean hovered, boolean goldHighlight) {
        int fill = goldHighlight ? (hovered ? 0x55FFD54A : GOLD_FILL) : (hovered ? SLOT_FILL_HOVER : SLOT_FILL);
        int border = goldHighlight ? GOLD_BORDER : (hovered ? SLOT_BORDER_HOVER : SLOT_BORDER);
        extractor.fill(x, y, x + size, y + size, fill);
        drawBorder(extractor, x, y, size, size, border);
    }

    static void drawBorder(GuiGraphicsExtractor extractor, int x, int y, int width, int height, int color) {
        extractor.fill(x, y, x + width, y + 1, color);
        extractor.fill(x, y + height - 1, x + width, y + height, color);
        extractor.fill(x, y, x + 1, y + height, color);
        extractor.fill(x + width - 1, y, x + width, y + height, color);
    }

    static void drawScaledItem(GuiGraphicsExtractor extractor, ItemStack stack, int slotX, int slotY, int slotSize, float scale) {
        if (stack.isEmpty()) {
            return;
        }
        float itemPx = 16.0f * scale;
        float drawX = slotX + (slotSize - itemPx) / 2.0f;
        float drawY = slotY + (slotSize - itemPx) / 2.0f;
        Matrix3x2fStack pose = extractor.pose();
        pose.pushMatrix();
        pose.translate(drawX, drawY);
        pose.scale(scale, scale);
        extractor.item(stack, 0, 0);
        pose.popMatrix();
    }

    static void drawArrow(GuiGraphicsExtractor extractor, int x, int y, int color) {
        extractor.fill(x, y + 2, x + 6, y + 3, color);
        extractor.fill(x + 4, y + 1, x + 5, y + 4, color);
        extractor.fill(x + 3, y, x + 4, y + 1, color);
        extractor.fill(x + 3, y + 4, x + 4, y + 5, color);
        extractor.fill(x + 5, y + 2, x + 7, y + 3, color);
    }

    static void drawPlus(GuiGraphicsExtractor extractor, int x, int y, int color) {
        extractor.fill(x + 2, y, x + 3, y + 5, color);
        extractor.fill(x, y + 2, x + 5, y + 3, color);
    }

    static void drawDoubleArrow(GuiGraphicsExtractor extractor, int x, int y, int color) {
        extractor.fill(x + 1, y + 2, x + 8, y + 3, color);
        extractor.fill(x, y + 2, x + 1, y + 3, color);
        extractor.fill(x + 1, y + 1, x + 2, y + 4, color);
        extractor.fill(x + 2, y, x + 3, y + 1, color);
        extractor.fill(x + 2, y + 4, x + 3, y + 5, color);
        extractor.fill(x + 8, y + 2, x + 9, y + 3, color);
        extractor.fill(x + 7, y + 1, x + 8, y + 4, color);
        extractor.fill(x + 6, y, x + 7, y + 1, color);
        extractor.fill(x + 6, y + 4, x + 7, y + 5, color);
    }

    static void drawDownArrow(GuiGraphicsExtractor extractor, int x, int y, int color) {
        extractor.fill(x + 2, y, x + 3, y + 6, color);
        extractor.fill(x + 1, y + 4, x + 4, y + 5, color);
        extractor.fill(x, y + 3, x + 1, y + 4, color);
        extractor.fill(x + 4, y + 3, x + 5, y + 4, color);
        extractor.fill(x + 2, y + 5, x + 3, y + 7, color);
    }

    static void drawCheck(GuiGraphicsExtractor extractor, int x, int y, int color) {
        extractor.fill(x, y + 3, x + 1, y + 4, color);
        extractor.fill(x + 1, y + 4, x + 2, y + 5, color);
        extractor.fill(x + 2, y + 5, x + 3, y + 6, color);
        extractor.fill(x + 3, y + 4, x + 4, y + 5, color);
        extractor.fill(x + 4, y + 3, x + 5, y + 4, color);
        extractor.fill(x + 5, y + 2, x + 6, y + 3, color);
        extractor.fill(x + 6, y + 1, x + 7, y + 2, color);
        extractor.fill(x + 2, y + 4, x + 3, y + 5, color);
        extractor.fill(x + 3, y + 3, x + 4, y + 4, color);
        extractor.fill(x + 4, y + 2, x + 5, y + 3, color);
        extractor.fill(x + 5, y + 1, x + 6, y + 2, color);
    }

    static void drawCross(GuiGraphicsExtractor extractor, int x, int y, int color) {
        for (int i = 0; i < 5; i++) {
            extractor.fill(x + i, y + i, x + i + 1, y + i + 1, color);
            extractor.fill(x + (4 - i), y + i, x + (5 - i), y + i + 1, color);
        }
    }

    static void drawMinus(GuiGraphicsExtractor extractor, int x, int y, int color) {
        extractor.fill(x, y + 2, x + 7, y + 3, color);
    }

    static void drawEquals(GuiGraphicsExtractor extractor, int x, int y, int color) {
        extractor.fill(x, y + 1, x + 7, y + 2, color);
        extractor.fill(x, y + 3, x + 7, y + 4, color);
    }

    static void drawDivider(GuiGraphicsExtractor extractor, int x, int y, int width) {
        extractor.fill(x, y, x + width, y + 1, CARD_BORDER);
    }

    static void drawScaledCenteredText(GuiGraphicsExtractor extractor, Font font, Component text, int centerX, int y, float scale, int color) {
        int width = font.width(text);
        Matrix3x2fStack pose = extractor.pose();
        pose.pushMatrix();
        pose.translate(centerX - (width * scale) / 2.0f, y);
        pose.scale(scale, scale);
        extractor.text(font, text, 0, 0, color, false);
        pose.popMatrix();
    }

    static void drawScaledText(GuiGraphicsExtractor extractor, Font font, Component text, int x, int y, float scale, int color) {
        Matrix3x2fStack pose = extractor.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(scale, scale);
        extractor.text(font, text, 0, 0, color, false);
        pose.popMatrix();
    }

    static void drawWrappedText(GuiGraphicsExtractor extractor, Font font, Component text, int x, int y, int width, int height, float scale, int lineStep, int maxLines, int color) {
        int wrapW = Math.round(width / scale);
        List<FormattedCharSequence> lines = font.split(text, wrapW);
        int visible = Math.min(lines.size(), maxLines);
        int startY = y + Math.max(0, (height - visible * lineStep) / 2);
        Matrix3x2fStack pose = extractor.pose();
        for (int i = 0; i < visible; i++) {
            pose.pushMatrix();
            pose.translate(x, startY + i * lineStep);
            pose.scale(scale, scale);
            extractor.text(font, lines.get(i), 0, 0, color, false);
            pose.popMatrix();
        }
    }

    static void drawMobEffectIcon(GuiGraphicsExtractor extractor, Holder<MobEffect> effectHolder, int x, int y, int size, boolean sharedHighlight) {
        if (sharedHighlight) {
            extractor.fill(x - 1, y - 1, x + size + 1, y + size + 1, GOLD_FILL);
            drawBorder(extractor, x - 1, y - 1, size + 2, size + 2, GOLD_BORDER);
        }
        Identifier id = BuiltInRegistries.MOB_EFFECT.getKey(effectHolder.value());
        Identifier spriteId = id != null
                ? Identifier.fromNamespaceAndPath(id.getNamespace(), "mob_effect/" + id.getPath())
                : Identifier.withDefaultNamespace("mob_effect/speed");
        extractor.blitSprite(GuiPipeline.TEXTURED, spriteId, x, y, size, size);
    }

    static void drawMultiblock3D(
            GuiGraphicsExtractor extractor,
            BookEntryScreen parentScreen,
            int pageLeft,
            int pageTop,
            Multiblock multiblock,
            Collection<Multiblock.SimulateResult> results,
            Map<BlockPos, BlockEntity> blockEntityCache,
            Set<BlockEntity> erroredBlockEntities,
            int x0,
            int y0,
            int x1,
            int y1,
            float scale,
            float rotationTime
    ) {
        if (multiblock == null || results == null || !ensurePipFields(extractor.getClass())) {
            return;
        }
        int originX = parentScreen != null ? parentScreen.getBookLeft() + pageLeft : pageLeft;
        int originY = parentScreen != null ? parentScreen.getBookTop() + pageTop : pageTop;

        GuiRenderState renderState;
        ScreenRectangle scissor;
        try {
            renderState = (GuiRenderState) guiRenderStateField.get(extractor);
            Object scissorStack = scissorStackField.get(extractor);
            scissor = (scissorStack != null && scissorPeekMethod != null)
                    ? (ScreenRectangle) scissorPeekMethod.invoke(scissorStack)
                    : null;
        } catch (ReflectiveOperationException e) {
            pipFieldsFailed = true;
            AspectAlchemyMod.LOGGER.error("Failed reading GuiGraphicsExtractor fields for 3D multiblock preview", e);
            return;
        }

        try {
            Vec3i size = multiblock.getSize();
            GuiMultiblockRenderState pip = new GuiMultiblockRenderState(
                    multiblock,
                    results,
                    size,
                    rotationTime,
                    Rotation.NONE,
                    null,
                    blockEntityCache,
                    erroredBlockEntities,
                    RANDOM,
                    originX + x0,
                    originY + y0,
                    originX + x1,
                    originY + y1,
                    scale,
                    scissor
            );
            renderState.addPicturesInPictureState(pip);
        } catch (RuntimeException e) {
            if (!pipRuntimeLogged) {
                pipRuntimeLogged = true;
                AspectAlchemyMod.LOGGER.error("Failed submitting 3D multiblock preview state for {}", multiblock.getId(), e);
            }
        }
    }

    static void drawLavaCauldron3D(
            GuiGraphicsExtractor extractor,
            BookEntryScreen parentScreen,
            int pageLeft,
            int pageTop,
            int centerX,
            int centerY,
            int sizePx
    ) {
        if (LAVA_CAULDRON_MB == null) {
            Map<Character, com.klikli_dev.modonomicon.api.multiblock.StateMatcher> targets = new HashMap<>();
            targets.put('0', new DisplayOnlyMatcher(Blocks.LAVA_CAULDRON.defaultBlockState()));
            DenseMultiblock mb = new DenseMultiblock(new String[][]{{"0"}}, targets);
            mb.setId(INLINE_LAVA_CAULDRON_ID);
            LAVA_CAULDRON_MB = mb;
        }
        Pair<BlockPos, Collection<Multiblock.SimulateResult>> sim =
                LAVA_CAULDRON_MB.simulate(null, BlockPos.ZERO, Rotation.NONE, true, false);
        float scale = sizePx * 0.49f;
        int pipCenterY = centerY + Math.round(0.317f * scale);
        int half = Math.max(11, Math.round(1.22f * scale));
        drawMultiblock3D(extractor, parentScreen, pageLeft, pageTop,
                LAVA_CAULDRON_MB, sim.getSecond(), LAVA_BE_CACHE, LAVA_ERRORED_BE,
                centerX - half, pipCenterY - half, centerX + half, pipCenterY + half, scale, 0.0f);
    }

    /**
     * Renders a 3D isometric cauldron via Modonomicon 26.4's native {@link GuiMultiblockRenderState}
     * centered inside its slot and overlays a dynamically tinted {@code block/water_still} quad
     * projected onto the exact upper inner rim ({@code y = 15/16}, {@code x/z = 2/16..14/16}).
     */
    static void drawTintedCauldron3D(
            GuiGraphicsExtractor extractor,
            BookEntryScreen parentScreen,
            int pageLeft,
            int pageTop,
            int centerX,
            int centerY,
            int sizePx,
            int argbColor,
            float yawDeg,
            float pitchDeg,
            boolean showEmpty
    ) {
        if (EMPTY_CAULDRON_MB == null) {
            Map<Character, com.klikli_dev.modonomicon.api.multiblock.StateMatcher> targets = new HashMap<>();
            targets.put('0', new DisplayOnlyMatcher(Blocks.CAULDRON.defaultBlockState()));
            DenseMultiblock mb = new DenseMultiblock(new String[][]{{"0"}}, targets);
            mb.setId(INLINE_EMPTY_CAULDRON_ID);
            EMPTY_CAULDRON_MB = mb;
        }
        Pair<BlockPos, Collection<Multiblock.SimulateResult>> sim =
                EMPTY_CAULDRON_MB.simulate(null, BlockPos.ZERO, Rotation.NONE, true, false);
        // GuiMultiblockRenderer adds +45 deg internally to rotationTime and shifts the 1x1x1 block
        // center +0.317*scale toward the top of its PiP box; compensate so the cauldron sits dead-center.
        float rotTime = yawDeg - 45.0f;
        float scale = sizePx * 0.49f;
        int pipCenterY = centerY + Math.round(0.317f * scale);
        int half = Math.max(11, Math.round(1.22f * scale));
        drawMultiblock3D(extractor, parentScreen, pageLeft, pageTop,
                EMPTY_CAULDRON_MB, sim.getSecond(), EMPTY_BE_CACHE, EMPTY_ERRORED_BE,
                centerX - half, pipCenterY - half, centerX + half, pipCenterY + half, scale, rotTime);

        if (!showEmpty) {
            // Inset the water quad ~12.5% inside the 2/16..14/16 rim and nudge slightly upward
            // so the bottom corner never overlaps the dark front rim edge at small or large sizes.
            float waterCenterY = centerY - 0.415f * scale;
            float spriteScale = (0.328f * scale) / 8.0f;
            int alpha = ((argbColor >> 24) & 0xFF) == 0 ? 235 : ((argbColor >> 24) & 0xFF);
            int tint = (alpha << 24) | (argbColor & 0x00FFFFFF);
            extractor.nextStratum();
            Matrix3x2fStack pose = extractor.pose();
            pose.pushMatrix();
            pose.translate(centerX, waterCenterY);
            pose.scale(1.0f, 0.50f);
            pose.rotate((float) Math.toRadians(-yawDeg));
            pose.scale(spriteScale, spriteScale);
            TextureAtlasSprite sprite = extractor.getSprite(WATER_STILL_SPRITE);
            if (sprite != null) {
                extractor.blitSprite(GuiPipeline.TEXTURED, sprite, -8, -8, 16, 16, tint);
            } else {
                extractor.fill(-8, -8, 8, 8, tint);
            }
            pose.popMatrix();
        }
    }

    static boolean isHovered(int mouseX, int mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    static List<Component> buildUnfoggedAspectTooltip(Item item) {
        ItemStack stack = new ItemStack(item);
        List<Component> lines = new ArrayList<>();
        lines.add(stack.getHoverName().copy().withStyle(s -> s.withColor(0xFFAA00)));
        for (AspectAlchemyData.AspectEntry entry : AspectAlchemyData.getGroupedAspects(item)) {
            String power = entry.power() > 1 ? " (" + RomanNumerals.format(entry.power()) + ")" : "";
            lines.add(Component.literal("- ")
                    .append(entry.effect().value().getDisplayName())
                    .append(power)
                    .withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }

    private static boolean ensurePipFields(Class<?> cls) {
        if (pipFieldsInit) {
            return !pipFieldsFailed;
        }
        synchronized (GuidePageRenderUtils.class) {
            if (pipFieldsInit) {
                return !pipFieldsFailed;
            }
            try {
                Field sc = cls.getDeclaredField("scissorStack");
                sc.setAccessible(true);
                Field gs = cls.getDeclaredField("guiRenderState");
                gs.setAccessible(true);
                Method peek = sc.getType().getMethod("peek");
                peek.setAccessible(true);
                scissorStackField = sc;
                guiRenderStateField = gs;
                scissorPeekMethod = peek;
            } catch (ReflectiveOperationException t) {
                pipFieldsFailed = true;
                AspectAlchemyMod.LOGGER.error("Failed initializing GuiGraphicsExtractor reflection for 3D multiblock preview", t);
            } finally {
                pipFieldsInit = true;
            }
            return !pipFieldsFailed;
        }
    }
}
