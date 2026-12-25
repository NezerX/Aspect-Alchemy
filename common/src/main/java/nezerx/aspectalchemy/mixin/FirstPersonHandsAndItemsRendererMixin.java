package nezerx.aspectalchemy.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import nezerx.aspectalchemy.client.render.BookHandRenderer;
import nezerx.aspectalchemy.init.ModItems;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class FirstPersonHandsAndItemsRendererMixin {

    @Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
    private void aspectalchemy$renderGuideBookInFirstPerson(
            PlayerRenderState playerState,
            FirstPersonHandsAndItemsRenderState handState,
            float partialTick,
            float xRot,
            InteractionHand hand,
            float swingProgress,
            ItemStack itemStack,
            float equipProgress,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            int packedLight,
            CallbackInfo ci
    ) {
        if (!itemStack.is(ModItems.ALCHEMISTS_GUIDE.get())) {
            return;
        }
        if (handState.isScoping || playerState.avatarRenderState == null) {
            return;
        }
        boolean isMainHand = hand == InteractionHand.MAIN_HAND;
        HumanoidArm arm = isMainHand
                ? playerState.avatarRenderState.mainArm
                : playerState.avatarRenderState.mainArm.getOpposite();
        BookHandRenderer.submitFirstPerson(
                arm == HumanoidArm.LEFT,
                equipProgress,
                swingProgress,
                poseStack,
                collector,
                packedLight
        );
        ci.cancel();
    }
}
