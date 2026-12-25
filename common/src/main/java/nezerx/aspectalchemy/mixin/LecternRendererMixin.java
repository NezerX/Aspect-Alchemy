package nezerx.aspectalchemy.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.LecternRenderer;
import net.minecraft.client.renderer.blockentity.state.LecternRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.phys.Vec3;
import nezerx.aspectalchemy.client.render.BookHandRenderer;
import nezerx.aspectalchemy.client.render.GuideSpreadRenderer;
import nezerx.aspectalchemy.client.render.LecternRenderStateAccess;
import nezerx.aspectalchemy.init.ModDataComponents;
import nezerx.aspectalchemy.init.ModItems;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LecternRenderer.class)
public abstract class LecternRendererMixin {
    @Unique
    private @Nullable LecternRenderState aspectalchemy$currentState = null;

    @Inject(method = "extractRenderState(Lnet/minecraft/world/level/block/entity/LecternBlockEntity;Lnet/minecraft/client/renderer/blockentity/state/LecternRenderState;FLnet/minecraft/world/phys/Vec3;Lnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V", at = @At("TAIL"))
    private void aspectalchemy$extractGuideBook(
            LecternBlockEntity blockEntity,
            LecternRenderState state,
            float partialTick,
            Vec3 cameraPos,
            @Nullable ModelFeatureRenderer.CrumblingOverlay breakProgress,
            CallbackInfo ci
    ) {
        if (state instanceof LecternRenderStateAccess access) {
            boolean isGuide = blockEntity.getBook().is(ModItems.ALCHEMISTS_GUIDE.get());
            access.aspectalchemy$setGuideBook(isGuide);
            access.aspectalchemy$setBookmark(isGuide ? blockEntity.getBook().get(ModDataComponents.GUIDE_BOOKMARK.get()) : null);
        }
    }

    @Inject(method = "submit(Lnet/minecraft/client/renderer/blockentity/state/LecternRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V", at = @At("HEAD"))
    private void aspectalchemy$captureRenderState(
            LecternRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState cameraRenderState,
            CallbackInfo ci
    ) {
        this.aspectalchemy$currentState = state;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    @Redirect(
            method = "submit(Lnet/minecraft/client/renderer/blockentity/state/LecternRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;IIILnet/minecraft/client/resources/model/sprite/SpriteId;Lnet/minecraft/client/resources/model/sprite/SpriteGetter;I)V"
            )
    )
    private void aspectalchemy$useGuideTexture(
            SubmitNodeCollector collector,
            Model model,
            Object modelState,
            PoseStack poseStack,
            int lightCoords,
            int overlayCoords,
            int tintColor,
            SpriteId spriteId,
            SpriteGetter sprites,
            int outlineColor
    ) {
        if (this.aspectalchemy$currentState instanceof LecternRenderStateAccess access && access.aspectalchemy$isGuideBook()) {
            collector.submitModel(
                    model,
                    modelState,
                    poseStack,
                    RenderTypes.entitySolid(BookHandRenderer.BOOK_TEXTURE),
                    lightCoords,
                    overlayCoords,
                    tintColor,
                    null,
                    outlineColor
            );
            return;
        }
        collector.submitModel(model, modelState, poseStack, lightCoords, overlayCoords, tintColor, spriteId, sprites, outlineColor);
    }

    @Inject(method = "submit(Lnet/minecraft/client/renderer/blockentity/state/LecternRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V", at = @At("RETURN"))
    private void aspectalchemy$submitGuideSpreadAndClear(
            LecternRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState cameraRenderState,
            CallbackInfo ci
    ) {
        if (state instanceof LecternRenderStateAccess access && access.aspectalchemy$isGuideBook()) {
            GuideSpreadRenderer.submitOnLectern(state, access.aspectalchemy$getBookmark(), poseStack, collector);
        }
        this.aspectalchemy$currentState = null;
    }
}
