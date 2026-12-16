package nezerx.aspectalchemy.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import nezerx.aspectalchemy.compat.create.CreatePotionHelper;
import nezerx.aspectalchemy.compat.supplementaries.SupplementariesCompat;
import nezerx.aspectalchemy.data.CauldronWorldSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net.mehvahdjukaar.supplementaries.common.block.faucet.WaterCauldronInteraction", remap = false)
public abstract class WaterCauldronInteractionMixin {

    @Inject(method = "getProvidedFluid", at = @At("HEAD"), cancellable = true, require = 0)
    private void aspectalchemy$getProvidedFluid(
            Level level,
            BlockPos pos,
            Direction dir,
            BlockState source,
            CallbackInfoReturnable<Object> cir
    ) {
        if (!SupplementariesCompat.isLoaded()
                || !source.is(Blocks.WATER_CAULDRON)
                || !(level instanceof ServerLevel serverLevel)) {
            return;
        }

        CreatePotionHelper.CauldronSnapshot snap = CreatePotionHelper.inspectCauldron(serverLevel, pos);
        if (snap.kind() == CreatePotionHelper.CauldronFluidKind.BLOCKED) {
            cir.setReturnValue(null);
            return;
        }
        if (snap.kind() == CreatePotionHelper.CauldronFluidKind.POTION && snap.potionContents() != null) {
            Object offer = SupplementariesCompat.createPotionFluidOffer(
                    serverLevel,
                    snap.level(),
                    snap.potionContents(),
                    snap.displayName()
            );
            cir.setReturnValue(offer);
        }
    }

    @Inject(method = "drain", at = @At("HEAD"), cancellable = true, require = 0)
    private void aspectalchemy$drainCauldron(
            Level level,
            BlockPos pos,
            Direction dir,
            BlockState source,
            int amount,
            CallbackInfo ci
    ) {
        if (!SupplementariesCompat.isLoaded()
                || !source.is(Blocks.WATER_CAULDRON)
                || !(level instanceof ServerLevel serverLevel)) {
            return;
        }

        CreatePotionHelper.CauldronSnapshot snap = CreatePotionHelper.inspectCauldron(serverLevel, pos);
        if (snap.kind() == CreatePotionHelper.CauldronFluidKind.BLOCKED) {
            ci.cancel();
            return;
        }
        if (snap.kind() == CreatePotionHelper.CauldronFluidKind.POTION
                || CauldronWorldSavedData.get(serverLevel).get(pos) != null) {
            CreatePotionHelper.drainCauldronLevels(serverLevel, pos, amount);
            ci.cancel();
        }
    }

    @Inject(method = "fill", at = @At("HEAD"), cancellable = true, require = 0)
    private void aspectalchemy$fillCauldron(
            Level level,
            BlockPos pos,
            BlockState state,
            @Coerce Object offer,
            CallbackInfoReturnable<Integer> cir
    ) {
        if (!SupplementariesCompat.isLoaded()
                || !(level instanceof ServerLevel serverLevel)
                || (!state.is(Blocks.CAULDRON) && !state.is(Blocks.WATER_CAULDRON))) {
            return;
        }

        Integer result = SupplementariesCompat.tryFillCauldronFromOffer(serverLevel, pos, state, offer);
        if (result != null) {
            cir.setReturnValue(result);
        }
    }
}
