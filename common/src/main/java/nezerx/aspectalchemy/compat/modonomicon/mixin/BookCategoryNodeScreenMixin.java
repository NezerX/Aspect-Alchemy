package nezerx.aspectalchemy.compat.modonomicon.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import nezerx.aspectalchemy.AspectAlchemyMod;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Random;

/**
 * Optional, strictly scoped twinkling-stars overlay for {@code aspectalchemy:alchemists_guide}
 * on Modonomicon 1.79.3's {@code BookCategoryScreen}.
 *
 * <p>Uses {@code @Pseudo}, {@code remap = false}, {@code require = 0}, and reflection so
 * Aspect Alchemy boots cleanly without Modonomicon or across Modonomicon updates.
 */
@Pseudo
@Mixin(targets = "com.klikli_dev.modonomicon.client.gui.book.BookCategoryScreen", remap = false)
public class BookCategoryNodeScreenMixin {
    @Unique
    private static final String ASPECTALCHEMY$GUIDE_BOOK_ID = "aspectalchemy:alchemists_guide";
    @Unique
    private static final int ASPECTALCHEMY$STAR_COUNT = 48;

    @Unique
    private static volatile boolean aspectalchemy$reflectionInitialized = false;
    @Unique
    private static volatile boolean aspectalchemy$reflectionFailed = false;

    @Unique
    private static Field aspectalchemy$categoryField;
    @Unique
    private static Field aspectalchemy$bookOverviewScreenField;
    @Unique
    private static Method aspectalchemy$getBookMethod;
    @Unique
    private static Method aspectalchemy$getIdMethod;
    @Unique
    private static Method aspectalchemy$getInnerXMethod;
    @Unique
    private static Method aspectalchemy$getInnerYMethod;
    @Unique
    private static Method aspectalchemy$getInnerWidthMethod;
    @Unique
    private static Method aspectalchemy$getInnerHeightMethod;

    @Unique
    private static final float[] ASPECTALCHEMY$STAR_U = new float[ASPECTALCHEMY$STAR_COUNT];
    @Unique
    private static final float[] ASPECTALCHEMY$STAR_V = new float[ASPECTALCHEMY$STAR_COUNT];
    @Unique
    private static final int[] ASPECTALCHEMY$STAR_RGB = new int[ASPECTALCHEMY$STAR_COUNT];
    @Unique
    private static final float[] ASPECTALCHEMY$STAR_SPEED = new float[ASPECTALCHEMY$STAR_COUNT];
    @Unique
    private static final float[] ASPECTALCHEMY$STAR_PHASE = new float[ASPECTALCHEMY$STAR_COUNT];
    @Unique
    private static final boolean[] ASPECTALCHEMY$STAR_CROSS = new boolean[ASPECTALCHEMY$STAR_COUNT];

    @Inject(method = "renderBackground", at = @At("TAIL"), remap = false, require = 0)
    private void aspectalchemy$renderTwinklingStars(GuiGraphics guiGraphics, CallbackInfo ci) {
        if (!aspectalchemy$ensureReflection(this.getClass())) {
            return;
        }
        try {
            Object category = aspectalchemy$categoryField.get(this);
            if (category == null) {
                return;
            }
            Object book = aspectalchemy$getBookMethod.invoke(category);
            if (book == null) {
                return;
            }
            Object bookId = aspectalchemy$getIdMethod.invoke(book);
            if (bookId == null || !ASPECTALCHEMY$GUIDE_BOOK_ID.equals(bookId.toString())) {
                return;
            }

            Object overviewScreen = aspectalchemy$bookOverviewScreenField.get(this);
            if (overviewScreen == null) {
                return;
            }
            int innerX = (Integer) aspectalchemy$getInnerXMethod.invoke(overviewScreen);
            int innerY = (Integer) aspectalchemy$getInnerYMethod.invoke(overviewScreen);
            int innerWidth = (Integer) aspectalchemy$getInnerWidthMethod.invoke(overviewScreen);
            int innerHeight = (Integer) aspectalchemy$getInnerHeightMethod.invoke(overviewScreen);
            if (innerWidth <= 4 || innerHeight <= 4) {
                return;
            }

            long now = Util.getMillis();
            RenderSystem.enableBlend();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            guiGraphics.enableScissor(innerX, innerY, innerX + innerWidth - 1, innerY + innerHeight - 1);
            try {
                for (int i = 0; i < ASPECTALCHEMY$STAR_COUNT; i++) {
                    int sx = innerX + Math.round(ASPECTALCHEMY$STAR_U[i] * (innerWidth - 2)) + 1;
                    int sy = innerY + Math.round(ASPECTALCHEMY$STAR_V[i] * (innerHeight - 2)) + 1;

                    float wave = 0.5f + 0.5f * (float) Math.sin(now * ASPECTALCHEMY$STAR_SPEED[i] + ASPECTALCHEMY$STAR_PHASE[i]);
                    float alpha = 0.10f + 0.80f * wave;
                    int rgb = ASPECTALCHEMY$STAR_RGB[i];
                    int centerArgb = (Math.round(alpha * 255.0f) << 24) | rgb;

                    guiGraphics.fill(sx, sy, sx + 1, sy + 1, centerArgb);
                    if (ASPECTALCHEMY$STAR_CROSS[i]) {
                        int armAlpha = Math.round(alpha * 0.42f * 255.0f);
                        if (armAlpha > 4) {
                            int armArgb = (armAlpha << 24) | rgb;
                            guiGraphics.fill(sx - 1, sy, sx, sy + 1, armArgb);
                            guiGraphics.fill(sx + 1, sy, sx + 2, sy + 1, armArgb);
                            guiGraphics.fill(sx, sy - 1, sx + 1, sy, armArgb);
                            guiGraphics.fill(sx, sy + 1, sx + 1, sy + 2, armArgb);
                        }
                    }
                }
            } finally {
                guiGraphics.disableScissor();
                RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
                RenderSystem.enableBlend();
            }
        } catch (Throwable t) {
            aspectalchemy$reflectionFailed = true;
            AspectAlchemyMod.LOGGER.warn("[AspectAlchemy] Disabled Modonomicon twinkling-stars overlay due to error: {}", t.toString());
        }
    }

    @Unique
    private static boolean aspectalchemy$ensureReflection(Class<?> screenClass) {
        if (aspectalchemy$reflectionInitialized) {
            return !aspectalchemy$reflectionFailed;
        }
        synchronized (BookCategoryNodeScreenMixin.class) {
            if (aspectalchemy$reflectionInitialized) {
                return !aspectalchemy$reflectionFailed;
            }
            try {
                Field catField = aspectalchemy$findField(screenClass, "category");
                catField.setAccessible(true);
                Field overviewField = aspectalchemy$findField(screenClass, "bookOverviewScreen");
                overviewField.setAccessible(true);

                Class<?> categoryClass = catField.getType();
                Method getBook = categoryClass.getMethod("getBook");
                Method getId = getBook.getReturnType().getMethod("getId");

                Class<?> overviewClass = overviewField.getType();
                Method getInnerX = overviewClass.getMethod("getInnerX");
                Method getInnerY = overviewClass.getMethod("getInnerY");
                Method getInnerWidth = overviewClass.getMethod("getInnerWidth");
                Method getInnerHeight = overviewClass.getMethod("getInnerHeight");

                aspectalchemy$categoryField = catField;
                aspectalchemy$bookOverviewScreenField = overviewField;
                aspectalchemy$getBookMethod = getBook;
                aspectalchemy$getIdMethod = getId;
                aspectalchemy$getInnerXMethod = getInnerX;
                aspectalchemy$getInnerYMethod = getInnerY;
                aspectalchemy$getInnerWidthMethod = getInnerWidth;
                aspectalchemy$getInnerHeightMethod = getInnerHeight;

                Random rng = new Random(0xA5C3E1L);
                int[] palette = {
                        0xE8F0FF, // cool white
                        0xA8C9FF, // pale ice-blue
                        0xF2D591  // sparse pale gold
                };
                for (int i = 0; i < ASPECTALCHEMY$STAR_COUNT; i++) {
                    ASPECTALCHEMY$STAR_U[i] = 0.03f + rng.nextFloat() * 0.94f;
                    ASPECTALCHEMY$STAR_V[i] = 0.03f + rng.nextFloat() * 0.94f;
                    float roll = rng.nextFloat();
                    ASPECTALCHEMY$STAR_RGB[i] = roll < 0.56f ? palette[0] : (roll < 0.85f ? palette[1] : palette[2]);
                    ASPECTALCHEMY$STAR_SPEED[i] = 0.0005f + rng.nextFloat() * 0.0013f;
                    ASPECTALCHEMY$STAR_PHASE[i] = rng.nextFloat() * (float) (Math.PI * 2.0);
                    ASPECTALCHEMY$STAR_CROSS[i] = rng.nextFloat() < 0.25f;
                }
            } catch (Throwable t) {
                aspectalchemy$reflectionFailed = true;
                AspectAlchemyMod.LOGGER.warn("[AspectAlchemy] Modonomicon reflection setup failed; starry overlay disabled: {}", t.toString());
            } finally {
                aspectalchemy$reflectionInitialized = true;
            }
            return !aspectalchemy$reflectionFailed;
        }
    }

    @Unique
    private static Field aspectalchemy$findField(Class<?> type, String name) throws NoSuchFieldException {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            try {
                return c.getDeclaredField(name);
            } catch (NoSuchFieldException ignored) {
                // Walk superclass hierarchy if subclassed.
            }
        }
        throw new NoSuchFieldException(name);
    }
}
