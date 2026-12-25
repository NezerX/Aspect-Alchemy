package nezerx.aspectalchemy.client.render;

import nezerx.aspectalchemy.item.GuideBookmark;
import org.jetbrains.annotations.Nullable;

/**
 * Duck interface implemented on {@code LecternRenderState} via mixin so {@code LecternRenderer}
 * can pass guidebook presence and bookmark from {@code extractRenderState} to {@code submit}.
 */
public interface LecternRenderStateAccess {
    boolean aspectalchemy$isGuideBook();
    void aspectalchemy$setGuideBook(boolean value);
    @Nullable GuideBookmark aspectalchemy$getBookmark();
    void aspectalchemy$setBookmark(@Nullable GuideBookmark bookmark);
}
