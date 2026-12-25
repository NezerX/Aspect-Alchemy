package nezerx.aspectalchemy.compat.modonomicon.mixin;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.client.ClientGuideState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Tracks opened chapters and page flips inside Modonomicon 1.79.3's {@code BookContentScreen}
 * for {@code aspectalchemy:alchemists_guide}, keeping {@link ClientGuideState} and lectern
 * bookmarks in sync for non-catalog entries.
 *
 * <p>Uses {@code @Pseudo}, {@code remap = false}, {@code require = 0}, and reflection so
 * Aspect Alchemy never leaks Modonomicon references or crashes without Modonomicon.</p>
 */
@Pseudo
@Mixin(targets = "com.klikli_dev.modonomicon.client.gui.book.BookContentScreen", remap = false)
public class BookContentScreenMixin {
    @Unique
    private static final String ASPECTALCHEMY$GUIDE_BOOK_ID = "aspectalchemy:alchemists_guide";

    @Unique
    private static volatile boolean aspectalchemy$reflectionInitialized = false;
    @Unique
    private static volatile boolean aspectalchemy$reflectionFailed = false;

    @Unique
    private static Field aspectalchemy$entryField;
    @Unique
    private static Field aspectalchemy$openPagesIndexField;
    @Unique
    private static Method aspectalchemy$entryGetIdMethod;
    @Unique
    private static Method aspectalchemy$entryGetBookMethod;
    @Unique
    private static Method aspectalchemy$entryGetNameMethod;
    @Unique
    private static Method aspectalchemy$entryGetIconMethod;
    @Unique
    private static Method aspectalchemy$bookGetIdMethod;
    @Unique
    private static Field aspectalchemy$iconItemStackField;

    @Inject(method = "beginDisplayPages", at = @At("TAIL"), remap = false, require = 0)
    private void aspectalchemy$recordDisplayedSpread(CallbackInfo ci) {
        if (ClientGuideState.isBakingSpread()) {
            return;
        }
        if (!aspectalchemy$ensureReflection(this.getClass())) {
            return;
        }
        try {
            Object entry = aspectalchemy$entryField.get(this);
            if (entry == null) {
                return;
            }
            Object book = aspectalchemy$entryGetBookMethod.invoke(entry);
            if (book == null) {
                return;
            }
            Object bookId = aspectalchemy$bookGetIdMethod.invoke(book);
            if (bookId == null || !ASPECTALCHEMY$GUIDE_BOOK_ID.equals(bookId.toString())) {
                return;
            }

            Object rawEntryId = aspectalchemy$entryGetIdMethod.invoke(entry);
            if (!(rawEntryId instanceof ResourceLocation entryId)) {
                return;
            }
            int openPagesIndex = aspectalchemy$openPagesIndexField.getInt(this);
            Object rawName = aspectalchemy$entryGetNameMethod.invoke(entry);
            Component title = rawName instanceof String key ? Component.translatable(key) : Component.empty();
            ItemStack iconStack = ItemStack.EMPTY;
            if (aspectalchemy$entryGetIconMethod != null && aspectalchemy$iconItemStackField != null) {
                Object icon = aspectalchemy$entryGetIconMethod.invoke(entry);
                if (icon != null) {
                    Object stackObj = aspectalchemy$iconItemStackField.get(icon);
                    if (stackObj instanceof ItemStack stack && !stack.isEmpty()) {
                        iconStack = stack;
                    }
                }
            }

            ClientGuideState.setLastEntry(entryId, title, iconStack, openPagesIndex);
        } catch (Throwable t) {
            aspectalchemy$reflectionFailed = true;
            AspectAlchemyMod.LOGGER.warn("[AspectAlchemy] Disabled Modonomicon bookmark tracking due to error: {}", t.toString());
        }
    }

    @Unique
    private static boolean aspectalchemy$ensureReflection(Class<?> screenClass) {
        if (aspectalchemy$reflectionInitialized) {
            return !aspectalchemy$reflectionFailed;
        }
        synchronized (BookContentScreenMixin.class) {
            if (aspectalchemy$reflectionInitialized) {
                return !aspectalchemy$reflectionFailed;
            }
            try {
                Field entryField = aspectalchemy$findField(screenClass, "entry");
                entryField.setAccessible(true);
                Field openPagesIndexField = aspectalchemy$findField(screenClass, "openPagesIndex");
                openPagesIndexField.setAccessible(true);

                Class<?> entryClass = entryField.getType();
                Method entryGetId = entryClass.getMethod("getId");
                Method entryGetBook = entryClass.getMethod("getBook");
                Method entryGetName = entryClass.getMethod("getName");
                Method entryGetIcon = entryClass.getMethod("getIcon");
                Method bookGetId = entryGetBook.getReturnType().getMethod("getId");

                Field iconStackField = null;
                try {
                    iconStackField = aspectalchemy$findField(entryGetIcon.getReturnType(), "itemStack");
                    iconStackField.setAccessible(true);
                } catch (NoSuchFieldException ignored) {
                    // Icon preview is optional; fall back to ItemStack.EMPTY.
                }

                aspectalchemy$entryField = entryField;
                aspectalchemy$openPagesIndexField = openPagesIndexField;
                aspectalchemy$entryGetIdMethod = entryGetId;
                aspectalchemy$entryGetBookMethod = entryGetBook;
                aspectalchemy$entryGetNameMethod = entryGetName;
                aspectalchemy$entryGetIconMethod = entryGetIcon;
                aspectalchemy$bookGetIdMethod = bookGetId;
                aspectalchemy$iconItemStackField = iconStackField;
            } catch (Throwable t) {
                aspectalchemy$reflectionFailed = true;
                AspectAlchemyMod.LOGGER.warn("[AspectAlchemy] Modonomicon BookContentScreen reflection setup failed; bookmark tracking disabled: {}", t.toString());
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
