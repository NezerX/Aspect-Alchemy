package nezerx.aspectalchemy.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayerGameMode;
import nezerx.aspectalchemy.alchemy.CauldronBreakContext;
import nezerx.aspectalchemy.alchemy.PlacedBottlesBreakContext;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ServerPlayerGameMode.class)
public abstract class ServerPlayerGameModeMixin {

    @WrapMethod(method = "destroyBlock")
    private boolean aspectalchemy$clearCreativeBreakContext(BlockPos pos, Operation<Boolean> original) {
        try {
            return original.call(pos);
        } finally {
            CauldronBreakContext.clear();
            PlacedBottlesBreakContext.clear();
        }
    }
}
