package nezerx.aspectalchemy.mixin;

import dev.architectury.platform.Platform;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import nezerx.aspectalchemy.init.ModDataComponents;
import nezerx.aspectalchemy.init.ModItems;
import nezerx.aspectalchemy.item.GuideBookmark;
import nezerx.aspectalchemy.network.AspectAlchemyNetworking;
import nezerx.aspectalchemy.network.OpenLecternGuidePayload;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

@Mixin(LecternBlock.class)
public abstract class LecternBlockMixin {

    @Inject(method = "useWithoutItem", at = @At("HEAD"), cancellable = true)
    private void aspectalchemy$handleGuideLecternUse(
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            BlockHitResult hitResult,
            CallbackInfoReturnable<InteractionResult> cir
    ) {
        if (!state.getValue(LecternBlock.HAS_BOOK)) {
            return;
        }
        if (!(level.getBlockEntity(pos) instanceof LecternBlockEntity lectern)
                || !lectern.getBook().is(ModItems.ALCHEMISTS_GUIDE.get())) {
            return;
        }

        // Empty-hand Shift + RMB retrieves Biblos Alchemeia with its GUIDE_BOOKMARK intact
        if (player.isShiftKeyDown() && player.getMainHandItem().isEmpty()) {
            if (!level.isClientSide()) {
                if (level instanceof ServerLevel serverLevel && !player.mayInteract(serverLevel, pos)) {
                    cir.setReturnValue(InteractionResult.FAIL);
                    return;
                }
                ItemStack taken = lectern.getBook().copy();
                lectern.setBook(ItemStack.EMPTY);
                LecternBlock.resetBookState(player, level, pos, state, false);
                if (player.getMainHandItem().isEmpty()) {
                    player.setItemInHand(InteractionHand.MAIN_HAND, taken);
                } else {
                    player.getInventory().placeItemBackInInventory(taken, Prediction.SERVER_ONLY);
                }
                level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.4F, 1.1F);
            }
            cir.setReturnValue(level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER);
            return;
        }

        // Plain RMB opens Biblos Alchemeia directly to the lectern's shared bookmark
        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
            if (Platform.isModLoaded("modonomicon")) {
                GuideBookmark bm = lectern.getBook().get(ModDataComponents.GUIDE_BOOKMARK.get());
                AspectAlchemyNetworking.sendOpenLecternGuide(
                        serverPlayer,
                        new OpenLecternGuidePayload(pos, Optional.ofNullable(bm))
                );
            } else {
                serverPlayer.sendOverlayMessage(Component.translatable("message.aspectalchemy.modonomicon_missing"));
            }
        }
        cir.setReturnValue(level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER);
    }
}
