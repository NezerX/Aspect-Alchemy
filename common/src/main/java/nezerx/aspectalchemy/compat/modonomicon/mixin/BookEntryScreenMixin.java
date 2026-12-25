package nezerx.aspectalchemy.compat.modonomicon.mixin;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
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
 * Isolated Modonomicon 2.29.0 hook recording the last opened entry of
 * {@code aspectalchemy:alchemists_guide} into {@link ClientGuideState} (pure common) so the
 * hand-held 3D {@code BookModel} and lectern sync reflect the active chapter &amp; page.
 */
@Pseudo
@Mixin(targets = "com.klikli_dev.modonomicon.client.gui.book.entry.BookEntryScreen", remap = false)
public abstract class BookEntryScreenMixin {
    @Unique
    private static final Identifier ASPECTALCHEMY$GUIDE_BOOK_ID =
            Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "alchemists_guide");

    @Unique
    private static volatile boolean aspectalchemy$reflectionInitialized = false;
    @Unique
    private static volatile boolean aspectalchemy$reflectionFailed = false;
    @Unique
    private static volatile boolean aspectalchemy$warnedIconRead = false;
    @Unique
    private static volatile boolean aspectalchemy$warnedPageRead = false;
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
    private static Field aspectalchemy$cachedIconStackField;
    @Unique
    private static Field aspectalchemy$iconTemplateField;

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
            Identifier entryId = (Identifier) aspectalchemy$getEntryIdMethod.invoke(entry);
            String rawName = (String) aspectalchemy$getEntryNameMethod.invoke(entry);
            Component title = (rawName == null || rawName.isEmpty())
                    ? Component.empty()
                    : Component.translatable(rawName);
            ItemStack iconStack = aspectalchemy$readIconStack(entry);
            if (entryId != null) {
                int page = aspectalchemy$readCurrentPage(this);
                ClientGuideState.setLastEntry(entryId, title, iconStack, page);
            }
        } catch (Throwable t) {
            AspectAlchemyMod.LOGGER.warn("[AspectAlchemy] Disabling BookEntryScreen guide bookmark sync after error", t);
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
                Identifier entryId = (Identifier) aspectalchemy$getEntryIdMethod.invoke(entry);
                int page = aspectalchemy$readCurrentPage(this);
                if (entryId != null) {
                    ClientGuideState.recordPageChanged(entryId, page);
                }
            }
        } catch (Throwable t) {
            AspectAlchemyMod.LOGGER.warn("[AspectAlchemy] Disabling BookEntryScreen page-turn bookmark sync after error", t);
            aspectalchemy$reflectionFailed = true;
        }
    }

    @Unique
    private static ItemStack aspectalchemy$readIconStack(Object entry) {
        try {
            Object icon = aspectalchemy$getEntryIconMethod.invoke(entry);
            if (icon == null) {
                return ItemStack.EMPTY;
            }
            if (aspectalchemy$cachedIconStackField != null) {
                Object val = aspectalchemy$cachedIconStackField.get(icon);
                if (val instanceof ItemStack stack && !stack.isEmpty()) {
                    return stack;
                }
            }
            if (aspectalchemy$iconTemplateField != null) {
                Object val = aspectalchemy$iconTemplateField.get(icon);
                if (val instanceof ItemStackTemplate template) {
                    ItemStack stack = template.create();
                    if (!stack.isEmpty()) {
                        return stack;
                    }
                }
            }
        } catch (Throwable t) {
            if (!aspectalchemy$warnedIconRead) {
                aspectalchemy$warnedIconRead = true;
                AspectAlchemyMod.LOGGER.warn("[AspectAlchemy] Failed to read Modonomicon entry icon stack", t);
            }
        }
        return ItemStack.EMPTY;
    }

    @Unique
    private static int aspectalchemy$readCurrentPage(Object screen) {
        try {
            if (aspectalchemy$getCurrentPageNumberMethod != null) {
                Object val = aspectalchemy$getCurrentPageNumberMethod.invoke(screen);
                if (val instanceof Integer i) {
                    return Math.max(0, i);
                }
            }
        } catch (Throwable t) {
            if (!aspectalchemy$warnedPageRead) {
                aspectalchemy$warnedPageRead = true;
                AspectAlchemyMod.LOGGER.warn("[AspectAlchemy] Failed to read Modonomicon current page index", t);
            }
        }
        return 0;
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
                aspectalchemy$entryField = aspectalchemy$findField(screenClass, "entry");
                aspectalchemy$entryField.setAccessible(true);
                Class<?> entryClass = Class.forName("com.klikli_dev.modonomicon.book.entries.BookEntry");
                Class<?> bookClass = Class.forName("com.klikli_dev.modonomicon.book.Book");
                Class<?> iconClass = Class.forName("com.klikli_dev.modonomicon.book.BookIcon");
                aspectalchemy$getBookMethod = entryClass.getMethod("getBook");
                aspectalchemy$getBookIdMethod = bookClass.getMethod("getId");
                aspectalchemy$getEntryIdMethod = entryClass.getMethod("getId");
                aspectalchemy$getEntryNameMethod = entryClass.getMethod("getName");
                aspectalchemy$getEntryIconMethod = entryClass.getMethod("getIcon");
                try {
                    aspectalchemy$getCurrentPageNumberMethod = aspectalchemy$findMethod(screenClass, "getCurrentPageNumber");
                    aspectalchemy$getCurrentPageNumberMethod.setAccessible(true);
                } catch (NoSuchMethodException ignored) {
                    aspectalchemy$getCurrentPageNumberMethod = null;
                }
                try {
                    aspectalchemy$cachedIconStackField = iconClass.getDeclaredField("cachedItemStack");
                    aspectalchemy$cachedIconStackField.setAccessible(true);
                } catch (NoSuchFieldException ignored) {
                    aspectalchemy$cachedIconStackField = null;
                }
                try {
                    aspectalchemy$iconTemplateField = iconClass.getDeclaredField("itemStackTemplate");
                    aspectalchemy$iconTemplateField.setAccessible(true);
                } catch (NoSuchFieldException ignored) {
                    aspectalchemy$iconTemplateField = null;
                }
            } catch (Throwable t) {
                AspectAlchemyMod.LOGGER.warn("[AspectAlchemy] Disabling BookEntryScreen reflection hook after initialization error", t);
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
            try {
                return c.getDeclaredField(name);
            } catch (NoSuchFieldException ignored) {
            }
        }
        throw new NoSuchFieldException(name);
    }

    @Unique
    private static Method aspectalchemy$findMethod(Class<?> type, String name) throws NoSuchMethodException {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            try {
                return c.getDeclaredMethod(name);
            } catch (NoSuchMethodException ignored) {
            }
        }
        throw new NoSuchMethodException(name);
    }
}
