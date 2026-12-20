package nezerx.aspectalchemy.mixin;

import dev.architectury.platform.Platform;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import nezerx.aspectalchemy.config.AlchemyConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemBlockRenderTypes.class)
public abstract class ItemBlockRenderTypesMixin {

    @Inject(method = "getChunkRenderType", at = @At("HEAD"), cancellable = true)
    private static void aspectalchemy$forceWaterCauldronTranslucent(
            BlockState state,
            CallbackInfoReturnable<RenderType> cir
    ) {
        if (state.is(Blocks.WATER_CAULDRON)
                && (Platform.isFabric() || !Platform.isModLoaded("amendments"))
                && (AlchemyConfig.get().overrideAmendments || !Platform.isModLoaded("amendments"))) {
            cir.setReturnValue(RenderType.translucent());
        }
    }
}
