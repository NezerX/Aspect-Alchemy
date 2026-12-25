package nezerx.aspectalchemy.compat.modonomicon.mixin;

import com.klikli_dev.modonomicon.api.multiblock.Multiblock;
import com.klikli_dev.modonomicon.client.render.pip.GuiMultiblockRenderer;
import com.klikli_dev.modonomicon.client.render.state.pip.GuiMultiblockRenderState;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.BlockAndLightGetter;
import net.minecraft.world.level.block.state.BlockState;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.compat.modonomicon.FullbrightMultiblockVertexConsumer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Ensures {@code aspectalchemy:*} multiblock previews (notably {@code boiling_cauldron}'s campfire
 * and cauldron) render without double-shading and with fullbright flames in both the 2D
 * {@code Biblos Alchemeia} screen and baked 3D spreads.
 */
@Mixin(value = GuiMultiblockRenderer.class, remap = false)
public abstract class GuiMultiblockRendererMixin {

    @Unique
    private boolean aspectalchemy$fullbrightActive = false;

    @WrapMethod(
            method = "renderToTexture(Lcom/klikli_dev/modonomicon/client/render/state/pip/GuiMultiblockRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;)V"
    )
    private void aspectalchemy$lightAspectAlchemyMultiblock(
            GuiMultiblockRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            Operation<Void> original
    ) {
        Multiblock multiblock = state != null ? state.multiblock() : null;
        Identifier id = multiblock != null ? multiblock.getId() : null;
        if (id == null || !AspectAlchemyMod.MOD_ID.equals(id.getNamespace())) {
            original.call(state, poseStack, collector);
            return;
        }
        boolean prevActive = this.aspectalchemy$fullbrightActive;
        this.aspectalchemy$fullbrightActive = true;
        try {
            original.call(state, poseStack, collector);
        } finally {
            this.aspectalchemy$fullbrightActive = prevActive;
        }
    }

    @Redirect(
            method = "renderBlock",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitCustomGeometry(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/rendertype/RenderType;Lnet/minecraft/client/renderer/SubmitNodeCollector$CustomGeometryRenderer;)V"
            )
    )
    private void aspectalchemy$wrapCustomGeometry(
            SubmitNodeCollector collector,
            PoseStack poseStack,
            RenderType renderType,
            SubmitNodeCollector.CustomGeometryRenderer renderer
    ) {
        if (this.aspectalchemy$fullbrightActive) {
            collector.submitCustomGeometry(
                    poseStack,
                    renderType,
                    (pose, consumer) -> renderer.render(pose, new FullbrightMultiblockVertexConsumer(consumer))
            );
            return;
        }
        collector.submitCustomGeometry(poseStack, renderType, renderer);
    }

    @Redirect(
            method = "renderBlock",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/util/LightCoordsUtil;getLightCoords(Lnet/minecraft/util/LightCoordsUtil$BrightnessGetter;Lnet/minecraft/world/level/BlockAndLightGetter;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;)I"
            )
    )
    private int aspectalchemy$fullbrightBlockLight(
            LightCoordsUtil.BrightnessGetter getter,
            BlockAndLightGetter level,
            BlockState state,
            BlockPos pos
    ) {
        if (this.aspectalchemy$fullbrightActive) {
            return LightCoordsUtil.FULL_BRIGHT;
        }
        return LightCoordsUtil.getLightCoords(getter, level, state, pos);
    }

    @Redirect(
            method = "renderToTexture(Lcom/klikli_dev/modonomicon/client/render/state/pip/GuiMultiblockRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/util/LightCoordsUtil;getLightCoords(Lnet/minecraft/world/level/BlockAndLightGetter;Lnet/minecraft/core/BlockPos;)I"
            )
    )
    private int aspectalchemy$fullbrightBlockEntityLight(BlockAndLightGetter level, BlockPos pos) {
        if (this.aspectalchemy$fullbrightActive) {
            return LightCoordsUtil.FULL_BRIGHT;
        }
        return LightCoordsUtil.getLightCoords(level, pos);
    }
}
