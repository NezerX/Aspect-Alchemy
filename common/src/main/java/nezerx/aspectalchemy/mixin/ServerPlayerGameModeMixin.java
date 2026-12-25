package nezerx.aspectalchemy.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayerGameMode;
import nezerx.aspectalchemy.alchemy.CauldronBreakContext;
import nezerx.aspectalchemy.alchemy.PlacedBottlesBreakContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayerGameMode.class)
public abstract class ServerPlayerGameModeMixin {

    @Inject(method = "destroyBlock", at = @At("RETURN"))
    private void aspectalchemy$clearCreativeBreakContext(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        CauldronBreakContext.clear();
        PlacedBottlesBreakContext.clear();
    }
}
