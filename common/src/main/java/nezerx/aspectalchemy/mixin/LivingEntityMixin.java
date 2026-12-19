package nezerx.aspectalchemy.mixin;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.config.AlchemyConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {

    @Inject(method = "tick", at = @At("TAIL"))
    private void aspectalchemy$tickInfusedHorseArmor(CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (self.level().isClientSide || self instanceof Player || !(self instanceof AbstractHorse horse)) {
            return;
        }
        if (!AlchemyConfig.get().enableArmorInfusion || self.tickCount % 40 != 0) {
            return;
        }
        if (!horse.isWearingArmor()) {
            return;
        }
        ItemStack armor = horse.getItemBySlot(EquipmentSlot.CHEST);
        AspectAlchemyMod.applyInfusedArmorEffects(horse, armor);
    }
}
