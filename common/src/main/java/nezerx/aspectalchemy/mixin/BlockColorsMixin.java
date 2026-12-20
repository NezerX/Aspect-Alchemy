package nezerx.aspectalchemy.mixin;

import net.minecraft.client.color.block.BlockColor;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import nezerx.aspectalchemy.client.AspectAlchemyClient;
import nezerx.aspectalchemy.config.AlchemyConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

@Mixin(BlockColors.class)
public abstract class BlockColorsMixin {
    @Unique
    private boolean aspectalchemy$waterCauldronColorRegistered;

    @Inject(method = "createDefault", at = @At("RETURN"))
    private static void aspectalchemy$forceWaterCauldronColorOnCreate(CallbackInfoReturnable<BlockColors> cir) {
        BlockColors blockColors = cir.getReturnValue();
        if (blockColors != null
                && AlchemyConfig.get().overrideAmendments
                && AspectAlchemyClient.WATER_CAULDRON_COLOR != null) {
            blockColors.register(AspectAlchemyClient.WATER_CAULDRON_COLOR, Blocks.WATER_CAULDRON);
        }
    }

    @Inject(method = "register", at = @At("HEAD"), cancellable = true)
    private void aspectalchemy$protectWaterCauldronColor(BlockColor blockColor, Block[] blocks, CallbackInfo ci) {
        if (blockColor == AspectAlchemyClient.WATER_CAULDRON_COLOR) {
            this.aspectalchemy$waterCauldronColorRegistered = true;
            return;
        }
        if (!AlchemyConfig.get().overrideAmendments || !this.aspectalchemy$waterCauldronColorRegistered || blocks == null) {
            return;
        }
        boolean containsWaterCauldron = false;
        for (Block block : blocks) {
            if (block == Blocks.WATER_CAULDRON) {
                containsWaterCauldron = true;
                break;
            }
        }
        if (!containsWaterCauldron) {
            return;
        }
        List<Block> filtered = new ArrayList<>(blocks.length);
        for (Block block : blocks) {
            if (block != Blocks.WATER_CAULDRON) {
                filtered.add(block);
            }
        }
        ci.cancel();
        if (!filtered.isEmpty()) {
            ((BlockColors) (Object) this).register(blockColor, filtered.toArray(Block[]::new));
        }
    }
}
