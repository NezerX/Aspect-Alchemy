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
 * Isolated Modonomicon hook recording the last opened entry of {@code aspectalchemy:alchemists_guide}
 * into {@link ClientGuideState} (pure common) so the hand-held 3D {@code BookModel} displays it.
 */
@Pseudo
@Mixin(targets = "com.klikli_dev.modonomicon.client.gui.book.entry.BookEntryScreen", remap = false)
public abstract class BookEntryScreenMixin {
    @Unique
    private static final ResourceLocation ASPECTALCHEMY$GUIDE_BOOK_ID =
            ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "alchemists_guide");

    @Unique
    private static volatile boolean aspectalchemy$reflectionInitialized = false;
    @Unique
    private static volatile boolean aspectalchemy$reflectionFailed = false;
    @Unique
    private static Field aspectalchemy$entryField;
    @Unique
    private static Method aspectalchemy$getBookMethod;
    @Unique
    private static Method aspectalchemy$getBookIdMethod;
    @Unique
    private static Method aspectalchemy$getEntryIdMethod;
    @Unique
    private static Method aspectalchemy$getEntryNameMethod;
    @Unique
    private static Method aspectalchemy$getEntryIconMethod;
    @Unique
    private static Method aspectalchemy$getCurrentPageNumberMethod;
    @Unique
    private static Field aspectalchemy$iconStackField;

    @Inject(method = "initNavigationButtons", at = @At("TAIL"), require = 0, remap = false)
    private void aspectalchemy$recordLastOpenedEntry(CallbackInfo ci) {
        if (aspectalchemy$reflectionFailed || !aspectalchemy$ensureReflection(this.getClass())) {
            return;
        }
        try {
            Object entry = aspectalchemy$entryField.get(this);
            if (entry == null) {
                return;
            }
            Object book = aspectalchemy$getBookMethod.invoke(entry);
            if (book == null || !ASPECTALCHEMY$GUIDE_BOOK_ID.equals(aspectalchemy$getBookIdMethod.invoke(book))) {
                return;
            }
            ResourceLocation entryId = (ResourceLocation) aspectalchemy$getEntryIdMethod.invoke(entry);
            String rawName = (String) aspectalchemy$getEntryNameMethod.invoke(entry);
            Component title = (rawName == null || rawName.isEmpty())
                    ? Component.empty()
                    : Component.translatable(rawName);
            ItemStack iconStack = ItemStack.EMPTY;
            Object icon = aspectalchemy$getEntryIconMethod.invoke(entry);
            if (icon != null && aspectalchemy$iconStackField != null) {
                Object val = aspectalchemy$iconStackField.get(icon);
                if (val instanceof ItemStack stack && !stack.isEmpty()) {
                    iconStack = stack;
                }
            }
            if (entryId != null) {
                int page = aspectalchemy$readCurrentPage(this);
                ClientGuideState.setLastEntry(entryId, title, iconStack, page);
            }
        } catch (Throwable ignored) {
            aspectalchemy$reflectionFailed = true;
        }
    }

    @Inject(method = "onPageChanged", at = @At("TAIL"), require = 0, remap = false)
    private void aspectalchemy$keepGuideActiveOnPageTurn(CallbackInfo ci) {
        if (aspectalchemy$reflectionFailed || !aspectalchemy$ensureReflection(this.getClass())) {
            return;
        }
        try {
            Object entry = aspectalchemy$entryField.get(this);
            if (entry == null) {
                return;
            }
            Object book = aspectalchemy$getBookMethod.invoke(entry);
            if (book != null && ASPECTALCHEMY$GUIDE_BOOK_ID.equals(aspectalchemy$getBookIdMethod.invoke(book))) {
                ResourceLocation entryId = (ResourceLocation) aspectalchemy$getEntryIdMethod.invoke(entry);
                int page = aspectalchemy$readCurrentPage(this);
                if (entryId != null) {
                    ClientGuideState.recordPageChanged(entryId, page);
                }
            }
        } catch (Throwable ignored) {
            aspectalchemy$reflectionFailed = true;
        }
    }

    @Unique
    private static boolean aspectalchemy$ensureReflection(Class<?> screenClass) {
        if (aspectalchemy$reflectionInitialized) {
            return !aspectalchemy$reflectionFailed;
        }
        synchronized (BookEntryScreenMixin.class) {
            if (aspectalchemy$reflectionInitialized) {
                return !aspectalchemy$reflectionFailed;
            }
            try {
                Field entryField = aspectalchemy$findField(screenClass, "entry");
                entryField.setAccessible(true);

                Class<?> entryClass = entryField.getType();
                Method getBook = entryClass.getMethod("getBook");
                Method getBookId = getBook.getReturnType().getMethod("getId");
                Method getEntryId = entryClass.getMethod("getId");
                Method getEntryName = entryClass.getMethod("getName");
                Method getEntryIcon = entryClass.getMethod("getIcon");

                Method getCurrentPage = null;
                try {
                    getCurrentPage = screenClass.getMethod("getCurrentPageNumber");
                } catch (NoSuchMethodException ignored) {
                    // Older/changed Modonomicon builds fall back to page 0 cleanly.
                }

                Field iconStackField = null;
                try {
                    iconStackField = aspectalchemy$findField(getEntryIcon.getReturnType(), "itemStack");
                    iconStackField.setAccessible(true);
                } catch (NoSuchFieldException ignored) {
                    // Texture-only icons or future Modonomicon layout changes fall back cleanly.
                }

                aspectalchemy$entryField = entryField;
                aspectalchemy$getBookMethod = getBook;
                aspectalchemy$getBookIdMethod = getBookId;
                aspectalchemy$getEntryIdMethod = getEntryId;
                aspectalchemy$getEntryNameMethod = getEntryName;
                aspectalchemy$getEntryIconMethod = getEntryIcon;
                aspectalchemy$getCurrentPageNumberMethod = getCurrentPage;
                aspectalchemy$iconStackField = iconStackField;
            } catch (Throwable t) {
                aspectalchemy$reflectionFailed = true;
            } finally {
                aspectalchemy$reflectionInitialized = true;
            }
            return !aspectalchemy$reflectionFailed;
        }
    }

    @Unique
    private static int aspectalchemy$readCurrentPage(Object screen) {
        if (aspectalchemy$getCurrentPageNumberMethod == null) {
            return 0;
        }
        try {
            Object val = aspectalchemy$getCurrentPageNumberMethod.invoke(screen);
            return val instanceof Integer i ? Math.max(0, i) : 0;
        } catch (Throwable ignored) {
            return 0;
        }
    }

    @Unique
    private static Field aspectalchemy$findField(Class<?> type, String name) throws NoSuchFieldException {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            try {
                return c.getDeclaredField(name);
            } catch (NoSuchFieldException ignored) {
                // Walk superclass hierarchy.
            }
        }
        throw new NoSuchFieldException(name);
    }
}
