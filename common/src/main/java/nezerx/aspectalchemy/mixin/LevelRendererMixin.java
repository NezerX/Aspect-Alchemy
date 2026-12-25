package nezerx.aspectalchemy.mixin;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import nezerx.aspectalchemy.client.ClientGuideState;
import nezerx.aspectalchemy.client.render.CauldronFloatingSignsRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {

    @Inject(method = "submitFeatures", at = @At("HEAD"))
    private void aspectalchemy$bakePendingGuideSpreads(
            LevelRenderState levelRenderState,
            SubmitNodeCollector collector,
            boolean renderBlockOutline,
            CallbackInfo ci
    ) {
        ClientGuideState.processPendingSpreadBake();
    }

    @Inject(method = "submitFeatures", at = @At("TAIL"))
    private void aspectalchemy$submitFloatingCauldronSigns(
            LevelRenderState levelRenderState,
            SubmitNodeCollector collector,
            boolean renderBlockOutline,
            CallbackInfo ci
    ) {
        CauldronFloatingSignsRenderer.submit(levelRenderState, collector);
    }
}
