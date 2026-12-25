package nezerx.aspectalchemy.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.LecternRenderer;
import net.minecraft.client.resources.model.Material;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import com.mojang.blaze3d.vertex.VertexConsumer;
import nezerx.aspectalchemy.client.render.BookHandRenderer;
import nezerx.aspectalchemy.client.render.GuideSpreadRenderer;
import nezerx.aspectalchemy.init.ModItems;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Function;

@Mixin(LecternRenderer.class)
public abstract class LecternRendererMixin {

    @Unique
    private boolean aspectalchemy$isGuideBook = false;

    @Inject(
            method = "render(Lnet/minecraft/world/level/block/entity/LecternBlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V",
            at = @At("HEAD")
    )
    private void aspectalchemy$detectGuideBook(
            LecternBlockEntity blockEntity,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            int packedOverlay,
            CallbackInfo ci
    ) {
        this.aspectalchemy$isGuideBook = blockEntity.getBook().is(ModItems.ALCHEMISTS_GUIDE.get());
    }

    @Redirect(
            method = "render(Lnet/minecraft/world/level/block/entity/LecternBlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/resources/model/Material;buffer(Lnet/minecraft/client/renderer/MultiBufferSource;Ljava/util/function/Function;)Lcom/mojang/blaze3d/vertex/VertexConsumer;"
            )
    )
    private VertexConsumer aspectalchemy$useGuideTexture(
            Material material,
            MultiBufferSource bufferSource,
            Function<ResourceLocation, RenderType> renderTypeGetter
    ) {
        if (this.aspectalchemy$isGuideBook) {
            return bufferSource.getBuffer(RenderType.entitySolid(BookHandRenderer.BOOK_TEXTURE));
        }
        return material.buffer(bufferSource, renderTypeGetter);
    }

    @Inject(
            method = "render(Lnet/minecraft/world/level/block/entity/LecternBlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V",
            at = @At("RETURN")
    )
    private void aspectalchemy$renderGuideSpread(
            LecternBlockEntity blockEntity,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            int packedOverlay,
            CallbackInfo ci
    ) {
        if (this.aspectalchemy$isGuideBook) {
            GuideSpreadRenderer.renderOnLectern(blockEntity, poseStack, bufferSource, packedLight, packedOverlay);
        }
        this.aspectalchemy$isGuideBook = false;
    }
}
