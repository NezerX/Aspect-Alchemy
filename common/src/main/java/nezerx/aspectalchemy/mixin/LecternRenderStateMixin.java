package nezerx.aspectalchemy.mixin;

import net.minecraft.client.renderer.blockentity.state.LecternRenderState;
import nezerx.aspectalchemy.client.render.LecternRenderStateAccess;
import nezerx.aspectalchemy.item.GuideBookmark;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(LecternRenderState.class)
public abstract class LecternRenderStateMixin implements LecternRenderStateAccess {
    @Unique
    private boolean aspectalchemy$isGuideBook = false;
    @Unique
    private @Nullable GuideBookmark aspectalchemy$bookmark = null;

    @Override
    public boolean aspectalchemy$isGuideBook() {
        return this.aspectalchemy$isGuideBook;
    }

    @Override
    public void aspectalchemy$setGuideBook(boolean value) {
        this.aspectalchemy$isGuideBook = value;
    }

    @Override
    public @Nullable GuideBookmark aspectalchemy$getBookmark() {
        return this.aspectalchemy$bookmark;
    }

    @Override
    public void aspectalchemy$setBookmark(@Nullable GuideBookmark bookmark) {
        this.aspectalchemy$bookmark = bookmark;
    }
}
