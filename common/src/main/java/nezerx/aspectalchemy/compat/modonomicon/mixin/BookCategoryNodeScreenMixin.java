package nezerx.aspectalchemy.compat.modonomicon.mixin;

import net.minecraft.util.Util;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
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
 * Adds a gentle twinkling star overlay right after Modonomicon 26.4 draws parallax background layers
 * and strictly before connection lines and entry node buttons are rendered.
 * Scoped exclusively to {@code aspectalchemy:alchemists_guide}.
 */
@Pseudo
@Mixin(targets = "com.klikli_dev.modonomicon.client.gui.book.node.BookCategoryNodeScreen", remap = false)
public abstract class BookCategoryNodeScreenMixin {
    @Unique
    private static final Identifier ASPECTALCHEMY$GUIDE_BOOK_ID =
            Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "alchemists_guide");

    @Unique
    private static final int ASPECTALCHEMY$STAR_COUNT = 48;

    @Unique private static final float[] ASPECTALCHEMY$STAR_U = new float[ASPECTALCHEMY$STAR_COUNT];
    @Unique private static final float[] ASPECTALCHEMY$STAR_V = new float[ASPECTALCHEMY$STAR_COUNT];
    @Unique private static final int[] ASPECTALCHEMY$STAR_RGB = new int[ASPECTALCHEMY$STAR_COUNT];
    @Unique private static final float[] ASPECTALCHEMY$STAR_SPEED = new float[ASPECTALCHEMY$STAR_COUNT];
    @Unique private static final float[] ASPECTALCHEMY$STAR_PHASE = new float[ASPECTALCHEMY$STAR_COUNT];
    @Unique private static final boolean[] ASPECTALCHEMY$STAR_CROSS = new boolean[ASPECTALCHEMY$STAR_COUNT];

    @Unique private static volatile boolean aspectalchemy$reflectionInitialized = false;
    @Unique private static volatile boolean aspectalchemy$reflectionFailed = false;
    @Unique private static Field aspectalchemy$categoryField;
    @Unique private static Field aspectalchemy$bookParentScreenField;
    @Unique private static Method aspectalchemy$getBookMethod;
    @Unique private static Method aspectalchemy$getIdMethod;
    @Unique private static Method aspectalchemy$getInnerXMethod;
    @Unique private static Method aspectalchemy$getInnerYMethod;
    @Unique private static Method aspectalchemy$getInnerWidthMethod;
    @Unique private static Method aspectalchemy$getInnerHeightMethod;

    @Inject(method = "renderBackground", at = @At("TAIL"), require = 0, remap = false)
    private void aspectalchemy$renderTwinklingStars(GuiGraphicsExtractor extractor, CallbackInfo ci) {
        if (aspectalchemy$reflectionFailed || !aspectalchemy$ensureReflection(this.getClass())) {
            return;
        }
        try {
            Object category = aspectalchemy$categoryField.get(this);
            if (category == null) return;
            Object book = aspectalchemy$getBookMethod.invoke(category);
            if (book == null) return;
            Object bookId = aspectalchemy$getIdMethod.invoke(book);
            if (!ASPECTALCHEMY$GUIDE_BOOK_ID.equals(bookId)) return;

            Object parent = aspectalchemy$bookParentScreenField.get(this);
            if (parent == null) return;
            int innerX = (int) aspectalchemy$getInnerXMethod.invoke(parent);
            int innerY = (int) aspectalchemy$getInnerYMethod.invoke(parent);
            int innerWidth = (int) aspectalchemy$getInnerWidthMethod.invoke(parent);
            int innerHeight = (int) aspectalchemy$getInnerHeightMethod.invoke(parent);
            if (innerWidth <= 2 || innerHeight <= 2) return;

            long now = Util.getMillis();
            extractor.enableScissor(innerX, innerY, innerX + innerWidth - 1, innerY + innerHeight - 1);
            try {
                for (int i = 0; i < ASPECTALCHEMY$STAR_COUNT; i++) {
                    int sx = innerX + Math.round(ASPECTALCHEMY$STAR_U[i] * (innerWidth - 2)) + 1;
                    int sy = innerY + Math.round(ASPECTALCHEMY$STAR_V[i] * (innerHeight - 2)) + 1;

                    float wave = 0.5f + 0.5f * (float) Math.sin(now * ASPECTALCHEMY$STAR_SPEED[i] + ASPECTALCHEMY$STAR_PHASE[i]);
                    float alpha = 0.10f + 0.80f * wave;
                    int rgb = ASPECTALCHEMY$STAR_RGB[i];
                    int centerArgb = (Math.round(alpha * 255.0f) << 24) | rgb;

                    extractor.fill(sx, sy, sx + 1, sy + 1, centerArgb);
                    if (ASPECTALCHEMY$STAR_CROSS[i]) {
                        int armAlpha = Math.round(alpha * 0.42f * 255.0f);
                        if (armAlpha > 4) {
                            int armArgb = (armAlpha << 24) | rgb;
                            extractor.fill(sx - 1, sy, sx, sy + 1, armArgb);
                            extractor.fill(sx + 1, sy, sx + 2, sy + 1, armArgb);
                            extractor.fill(sx, sy - 1, sx + 1, sy, armArgb);
                            extractor.fill(sx, sy + 1, sx + 1, sy + 2, armArgb);
                        }
                    }
                }
            } finally {
                extractor.disableScissor();
            }
        } catch (Throwable t) {
            AspectAlchemyMod.LOGGER.warn("[AspectAlchemy] Disabling BookCategoryNodeScreen star overlay after error", t);
            aspectalchemy$reflectionFailed = true;
        }
    }

    @Unique
    private static boolean aspectalchemy$ensureReflection(Class<?> screenClass) {
        if (aspectalchemy$reflectionInitialized) return !aspectalchemy$reflectionFailed;
        synchronized (BookCategoryNodeScreenMixin.class) {
            if (aspectalchemy$reflectionInitialized) return !aspectalchemy$reflectionFailed;
            try {
                Field catField = aspectalchemy$findField(screenClass, "category");
                catField.setAccessible(true);
                Field parentField = aspectalchemy$findField(screenClass, "bookParentScreen");
                parentField.setAccessible(true);

                Class<?> categoryClass = catField.getType();
                Method getBook = categoryClass.getMethod("getBook");
                Method getId = getBook.getReturnType().getMethod("getId");

                Class<?> parentClass = parentField.getType();
                aspectalchemy$categoryField = catField;
                aspectalchemy$bookParentScreenField = parentField;
                aspectalchemy$getBookMethod = getBook;
                aspectalchemy$getIdMethod = getId;
                aspectalchemy$getInnerXMethod = parentClass.getMethod("getInnerX");
                aspectalchemy$getInnerYMethod = parentClass.getMethod("getInnerY");
                aspectalchemy$getInnerWidthMethod = parentClass.getMethod("getInnerWidth");
                aspectalchemy$getInnerHeightMethod = parentClass.getMethod("getInnerHeight");

                Random rng = new Random(0xA5C3E1L);
                int[] palette = {0xE8F0FF, 0xA8C9FF, 0xF2D591};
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
                AspectAlchemyMod.LOGGER.warn("[AspectAlchemy] Disabling BookCategoryNodeScreen reflection hook after initialization error", t);
                aspectalchemy$reflectionFailed = true;
            } finally {
                aspectalchemy$reflectionInitialized = true;
            }
            return !aspectalchemy$reflectionFailed;
        }
    }

    @Unique
    private static Field aspectalchemy$findField(Class<?> type, String name) throws NoSuchFieldException {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            try { return c.getDeclaredField(name); }
            catch (NoSuchFieldException ignored) {}
        }
        throw new NoSuchFieldException(name);
    }
}
