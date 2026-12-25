package nezerx.aspectalchemy.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import nezerx.aspectalchemy.init.ModItems;
import nezerx.aspectalchemy.item.GuideBookmark;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LecternBlockEntity.class)
public abstract class LecternBlockEntityMixin extends BlockEntity {
    @Shadow
    ItemStack book;

    protected LecternBlockEntityMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Inject(method = "hasBook", at = @At("HEAD"), cancellable = true)
    private void aspectalchemy$recognizeGuideBook(CallbackInfoReturnable<Boolean> cir) {
        if (this.book.is(ModItems.ALCHEMISTS_GUIDE.get())) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "getRedstoneSignal", at = @At("HEAD"), cancellable = true)
    private void aspectalchemy$guideRedstoneSignal(CallbackInfoReturnable<Integer> cir) {
        if (this.book.is(ModItems.ALCHEMISTS_GUIDE.get())) {
            GuideBookmark bm = GuideBookmark.get(this.book);
            int signal = bm != null ? Math.max(1, Math.min(15, 1 + bm.pageIndex())) : 1;
            cir.setReturnValue(signal);
        }
    }

    @Inject(method = "setBook(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/player/Player;)V", at = @At("TAIL"))
    private void aspectalchemy$syncGuideBookOnSet(ItemStack stack, @Nullable Player player, CallbackInfo ci) {
        if (this.level != null && !this.level.isClientSide) {
            BlockState state = this.getBlockState();
            this.level.sendBlockUpdated(this.worldPosition, state, state, Block.UPDATE_ALL);
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        if (this.book.is(ModItems.ALCHEMISTS_GUIDE.get())) {
            return saveWithoutMetadata();
        }
        return super.getUpdateTag();
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        if (this.book.is(ModItems.ALCHEMISTS_GUIDE.get())) {
            return ClientboundBlockEntityDataPacket.create(this);
        }
        return super.getUpdatePacket();
    }
}
