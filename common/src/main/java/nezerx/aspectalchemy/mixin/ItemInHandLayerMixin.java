package nezerx.aspectalchemy.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import nezerx.aspectalchemy.client.render.BookHandRenderer;
import nezerx.aspectalchemy.init.ModItems;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandLayer.class)
public abstract class ItemInHandLayerMixin {
    @Unique
    private boolean aspectalchemy$isGuideBook = false;
    @Unique
    private boolean aspectalchemy$leftHand = false;

    @Inject(method = "submitArmWithItem", at = @At("HEAD"))
    private void aspectalchemy$captureGuideBook(
            ArmedEntityRenderState state,
            ItemStackRenderState itemRenderState,
            ItemStack itemStack,
            HumanoidArm arm,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            int packedLight,
            CallbackInfo ci
    ) {
        this.aspectalchemy$isGuideBook = itemStack.is(ModItems.ALCHEMISTS_GUIDE.get());
        this.aspectalchemy$leftHand = arm == HumanoidArm.LEFT;
    }

    @Redirect(
            method = "submitArmWithItem",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"
            )
    )
    private void aspectalchemy$swapGuideBookModel(
            ItemStackRenderState itemRenderState,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            int packedLight,
            int overlayCoords,
            int outlineColor
    ) {
        if (this.aspectalchemy$isGuideBook) {
            BookHandRenderer.submitThirdPerson(this.aspectalchemy$leftHand, poseStack, collector, packedLight);
            return;
        }
        itemRenderState.submit(poseStack, collector, packedLight, overlayCoords, outlineColor);
    }

    @Inject(method = "submitArmWithItem", at = @At("RETURN"))
    private void aspectalchemy$clearGuideBook(
            ArmedEntityRenderState state,
            ItemStackRenderState itemRenderState,
            ItemStack itemStack,
            HumanoidArm arm,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            int packedLight,
            CallbackInfo ci
    ) {
        this.aspectalchemy$isGuideBook = false;
        this.aspectalchemy$leftHand = false;
    }
}
