package nezerx.aspectalchemy.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import nezerx.aspectalchemy.alchemy.AlchemyEngine;
import nezerx.aspectalchemy.alchemy.BottleEnchantmentHelper;
import nezerx.aspectalchemy.item.MultiUsePotionItem;
import nezerx.aspectalchemy.item.PotionStackAdapter;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

@Mixin(BrewingStandBlockEntity.class)
public abstract class BrewingStandBlockEntityMixin {

    @Shadow
    private NonNullList<ItemStack> items;

    @Shadow
    private int brewTime;

    @Unique
    private static final int ASPECTALCHEMY$SLOT_RECIPIENT = 0;
    @Unique
    private static final int ASPECTALCHEMY$SLOT_UNUSED_CENTER = 1;
    @Unique
    private static final int ASPECTALCHEMY$SLOT_NEUTRALIZER = 2;
    @Unique
    private static final int ASPECTALCHEMY$SLOT_UNUSED_INGREDIENT = 3;
    @Unique
    private static final int ASPECTALCHEMY$SLOT_FUEL = 4;

    @Unique
    private static final int[] ASPECTALCHEMY$SLOTS_FOR_UP = new int[]{ASPECTALCHEMY$SLOT_RECIPIENT};
    @Unique
    private static final int[] ASPECTALCHEMY$SLOTS_FOR_DOWN = new int[]{ASPECTALCHEMY$SLOT_RECIPIENT, ASPECTALCHEMY$SLOT_NEUTRALIZER};
    @Unique
    private static final int[] ASPECTALCHEMY$SLOTS_FOR_SIDES = new int[]{ASPECTALCHEMY$SLOT_NEUTRALIZER, ASPECTALCHEMY$SLOT_FUEL};

    // Decrement brewTime by an extra 1 tick before vanilla's decrement (2 ticks/tick total)
    // so neutralization completes in 200 ticks (10s) while keeping the progress bar scaling against 400.0F.
    @Inject(method = "serverTick", at = @At("HEAD"))
    private static void aspectalchemy$doubleNeutralizationSpeed(
            ServerLevel level,
            BlockPos pos,
            BlockState state,
            BrewingStandBlockEntity blockEntity,
            CallbackInfo ci
    ) {
        BrewingStandBlockEntityMixin mixin = (BrewingStandBlockEntityMixin) (Object) blockEntity;
        if (mixin.brewTime > 1) {
            mixin.brewTime--;
        }
    }

    @Inject(method = "isBrewable", at = @At("HEAD"), cancellable = true)
    private static void aspectalchemy$isBrewable(
            ServerLevel level,
            BrewingStandBlockEntity blockEntity,
            CallbackInfoReturnable<Boolean> cir
    ) {
        BrewingStandBlockEntityMixin mixin = (BrewingStandBlockEntityMixin) (Object) blockEntity;
        cir.setReturnValue(aspectalchemy$canNeutralize(mixin.items));
    }

    @Inject(method = "doBrew", at = @At("HEAD"), cancellable = true)
    private static void aspectalchemy$doBrew(
            ServerLevel level,
            BlockPos pos,
            BrewingStandBlockEntity blockEntity,
            CallbackInfo ci
    ) {
        ci.cancel();

        BrewingStandBlockEntityMixin mixin = (BrewingStandBlockEntityMixin) (Object) blockEntity;
        NonNullList<ItemStack> items = mixin.items;
        ItemStack recipient = items.get(ASPECTALCHEMY$SLOT_RECIPIENT);
        ItemStack neutralizer = items.get(ASPECTALCHEMY$SLOT_NEUTRALIZER);
        if (!PotionStackAdapter.isFilledNeutralizationPotion(recipient)
                || !PotionStackAdapter.isFilledNeutralizationPotion(neutralizer)) {
            return;
        }

        List<MobEffectInstance> recipientEffects = aspectalchemy$collectEffects(recipient);
        List<MobEffectInstance> neutralizerEffects = aspectalchemy$collectEffects(neutralizer);
        AlchemyEngine.NeutralizeResult result = AlchemyEngine.neutralizeEffects(
                recipientEffects,
                neutralizerEffects,
                level.getRandom()
        );
        if (!result.changed()) {
            return;
        }

        ItemStack updatedRecipient = recipient.copy();
        PotionStackAdapter.applyNeutralizationResult(updatedRecipient, result.remainingEffects());

        items.set(ASPECTALCHEMY$SLOT_RECIPIENT, updatedRecipient);
        items.set(ASPECTALCHEMY$SLOT_NEUTRALIZER, aspectalchemy$consumeOneNeutralizerSip(neutralizer));

        if (result.unstable()) {
            level.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.9f, 0.85f);
            level.playSound(null, pos, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.7f, 0.8f);
            level.sendParticles(
                    ParticleTypes.SMOKE,
                    pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5,
                    14, 0.25, 0.15, 0.25, 0.04
            );
            level.sendParticles(
                    ParticleTypes.WITCH,
                    pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5,
                    10, 0.22, 0.15, 0.22, 0.02
            );
        } else {
            level.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.8f, 1.0f);
            level.playSound(null, pos, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.4f, 1.4f);
        }
    }

    @Inject(method = "canPlaceItem", at = @At("HEAD"), cancellable = true)
    private void aspectalchemy$allowMultiUsePotions(int slot, ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (slot == ASPECTALCHEMY$SLOT_UNUSED_CENTER || slot == ASPECTALCHEMY$SLOT_UNUSED_INGREDIENT) {
            cir.setReturnValue(false);
            return;
        }
        if ((slot == ASPECTALCHEMY$SLOT_RECIPIENT || slot == ASPECTALCHEMY$SLOT_NEUTRALIZER)
                && PotionStackAdapter.isBrewingStandPotionItem(stack)) {
            BrewingStandBlockEntity self = (BrewingStandBlockEntity) (Object) this;
            cir.setReturnValue(self.getItem(slot).isEmpty());
        }
    }

    @Inject(method = "getSlotsForFace", at = @At("HEAD"), cancellable = true)
    private void aspectalchemy$getSlotsForFace(Direction side, CallbackInfoReturnable<int[]> cir) {
        if (side == Direction.UP) {
            cir.setReturnValue(ASPECTALCHEMY$SLOTS_FOR_UP);
        } else if (side == Direction.DOWN) {
            cir.setReturnValue(ASPECTALCHEMY$SLOTS_FOR_DOWN);
        } else {
            cir.setReturnValue(ASPECTALCHEMY$SLOTS_FOR_SIDES);
        }
    }

    @Inject(method = "canPlaceItemThroughFace", at = @At("HEAD"), cancellable = true)
    private void aspectalchemy$canPlaceItemThroughFace(
            int index,
            ItemStack stack,
            @Nullable Direction direction,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (index == ASPECTALCHEMY$SLOT_UNUSED_CENTER || index == ASPECTALCHEMY$SLOT_UNUSED_INGREDIENT) {
            cir.setReturnValue(false);
            return;
        }
        if (index == ASPECTALCHEMY$SLOT_RECIPIENT) {
            boolean validFace = direction == Direction.UP || direction == null;
            cir.setReturnValue(validFace
                    && PotionStackAdapter.isBrewingStandPotionItem(stack)
                    && this.items.get(ASPECTALCHEMY$SLOT_RECIPIENT).isEmpty());
            return;
        }
        if (index == ASPECTALCHEMY$SLOT_NEUTRALIZER) {
            boolean validFace = direction != null && direction.getAxis().isHorizontal();
            cir.setReturnValue(validFace
                    && PotionStackAdapter.isBrewingStandPotionItem(stack)
                    && this.items.get(ASPECTALCHEMY$SLOT_NEUTRALIZER).isEmpty());
            return;
        }
        if (index == ASPECTALCHEMY$SLOT_FUEL) {
            boolean validFace = direction != null && direction.getAxis().isHorizontal();
            cir.setReturnValue(validFace && stack.is(Items.BLAZE_POWDER));
            return;
        }
        cir.setReturnValue(false);
    }

    @Inject(method = "canTakeItemThroughFace", at = @At("HEAD"), cancellable = true)
    private void aspectalchemy$canTakeItemThroughFace(
            int index,
            ItemStack stack,
            Direction direction,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (direction != Direction.DOWN) {
            cir.setReturnValue(false);
            return;
        }
        if (index == ASPECTALCHEMY$SLOT_NEUTRALIZER) {
            cir.setReturnValue(stack.is(Items.GLASS_BOTTLE) || PotionStackAdapter.isEmptyMultiUseBottle(stack));
            return;
        }
        if (index == ASPECTALCHEMY$SLOT_RECIPIENT) {
            cir.setReturnValue(this.brewTime == 0 && !aspectalchemy$canNeutralize(this.items));
            return;
        }
        if (index == ASPECTALCHEMY$SLOT_UNUSED_CENTER || index == ASPECTALCHEMY$SLOT_UNUSED_INGREDIENT) {
            cir.setReturnValue(!stack.isEmpty());
            return;
        }
        cir.setReturnValue(false);
    }

    @Unique
    private static boolean aspectalchemy$canNeutralize(NonNullList<ItemStack> items) {
        ItemStack recipient = items.get(ASPECTALCHEMY$SLOT_RECIPIENT);
        ItemStack neutralizer = items.get(ASPECTALCHEMY$SLOT_NEUTRALIZER);
        if (!PotionStackAdapter.isFilledNeutralizationPotion(recipient)
                || !PotionStackAdapter.isFilledNeutralizationPotion(neutralizer)) {
            return false;
        }
        List<MobEffectInstance> recipientEffects = aspectalchemy$collectEffects(recipient);
        if (recipientEffects.isEmpty()) {
            return false;
        }
        List<MobEffectInstance> neutralizerEffects = aspectalchemy$collectEffects(neutralizer);
        if (neutralizerEffects.isEmpty()) {
            return false;
        }
        return AlchemyEngine.neutralizeEffects(recipientEffects, neutralizerEffects).changed();
    }

    @Unique
    private static List<MobEffectInstance> aspectalchemy$collectEffects(ItemStack stack) {
        List<MobEffectInstance> effects = new ArrayList<>();
        for (MobEffectInstance eff : PotionStackAdapter.getAllEffects(stack)) {
            effects.add(eff);
        }
        return effects;
    }

    @Unique
    private static ItemStack aspectalchemy$consumeOneNeutralizerSip(ItemStack stack) {
        if (stack.getItem() instanceof MultiUsePotionItem multiUse) {
            int remainingSips = multiUse.getSipsLeft(stack) - 1;
            if (remainingSips > 0) {
                ItemStack updated = stack.copy();
                multiUse.setSipsLeft(updated, remainingSips);
                return updated;
            }
            return BottleEnchantmentHelper.copyPreservedComponents(stack, new ItemStack(multiUse.getEmptyBottle()));
        }
        return new ItemStack(Items.GLASS_BOTTLE);
    }
}
