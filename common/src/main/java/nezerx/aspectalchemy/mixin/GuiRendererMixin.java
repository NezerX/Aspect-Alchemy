package nezerx.aspectalchemy.mixin;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.renderpearl.api.commands.RenderPass;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.Projection;
import net.minecraft.client.renderer.state.WindowRenderState;
import nezerx.aspectalchemy.client.render.GuideSpreadBakeContext;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GuiRenderer.class)
public abstract class GuiRendererMixin {

    @Redirect(
            method = "draw",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/Projection;setupOrtho(FFFFZ)V"
            )
    )
    private void aspectalchemy$overrideBakeProjection(
            Projection projection,
            float zNear,
            float zFar,
            float width,
            float height,
            boolean invertY
    ) {
        if (GuideSpreadBakeContext.isActive()) {
            projection.setupOrtho(
                    zNear,
                    zFar,
                    GuideSpreadBakeContext.getLogicalWidth(),
                    GuideSpreadBakeContext.getLogicalHeight(),
                    invertY
            );
            return;
        }
        projection.setupOrtho(zNear, zFar, width, height, invertY);
    }

    @Redirect(
            method = "draw",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/GameRenderer;mainRenderTarget()Lcom/mojang/blaze3d/pipeline/RenderTarget;"
            )
    )
    private RenderTarget aspectalchemy$overrideBakeTarget(GameRenderer gameRenderer) {
        if (GuideSpreadBakeContext.isActive()) {
            RenderTarget target = GuideSpreadBakeContext.getTarget();
            if (target != null) {
                return target;
            }
        }
        return gameRenderer.mainRenderTarget();
    }

    @Inject(method = "getGuiScaleInvalidatingItemAtlasIfChanged", at = @At("HEAD"), cancellable = true)
    private void aspectalchemy$overrideBakeGuiScale(CallbackInfoReturnable<Integer> cir) {
        if (GuideSpreadBakeContext.isActive()) {
            cir.setReturnValue(GuideSpreadBakeContext.getGuiScale());
        }
    }

    @Redirect(
            method = "preparePictureInPicture",
            at = @At(
                    value = "FIELD",
                    target = "Lnet/minecraft/client/renderer/state/WindowRenderState;guiScale:I",
                    opcode = Opcodes.GETFIELD
            )
    )
    private int aspectalchemy$overrideBakePipGuiScale(WindowRenderState windowRenderState) {
        if (GuideSpreadBakeContext.isActive()) {
            return GuideSpreadBakeContext.getGuiScale();
        }
        return windowRenderState.guiScale;
    }

    @Inject(method = "tryEnableScissor", at = @At("HEAD"), cancellable = true)
    private void aspectalchemy$overrideBakeScissor(
            ScreenRectangle rect,
            RenderPass renderPass,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (!GuideSpreadBakeContext.isActive()) {
            return;
        }
        int scale = GuideSpreadBakeContext.getGuiScale();
        int targetW = Math.round(GuideSpreadBakeContext.getLogicalWidth() * scale);
        int targetH = Math.round(GuideSpreadBakeContext.getLogicalHeight() * scale);
        int left = Math.max(0, rect.left() * scale);
        int top = Math.max(0, rect.top() * scale);
        int right = Math.min(targetW, rect.right() * scale);
        int bottom = Math.min(targetH, rect.bottom() * scale);
        int width = Math.max(0, right - left);
        int height = Math.max(0, bottom - top);
        if (width == 0 || height == 0) {
            cir.setReturnValue(false);
            return;
        }
        renderPass.enableScissor(left, targetH - bottom, width, height);
        cir.setReturnValue(true);
    }
}
