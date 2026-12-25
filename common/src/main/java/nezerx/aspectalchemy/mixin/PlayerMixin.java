package nezerx.aspectalchemy.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import nezerx.aspectalchemy.alchemy.BattleOilHelper;
import nezerx.aspectalchemy.alchemy.CoatedOilData;
import nezerx.aspectalchemy.alchemy.OilAttackContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Handles melee combat hooks on {@link Player#attack(Entity)}:
 * <ul>
 *   <li>Melee {@code minecraft:tipped_arrow} pokes (2.0F dmg, 80 ticks, 0.125D instant, 50% plain arrow return).</li>
 *   <li>Battle oil weapon coating (direct hit &amp; Sweeping Edge drain).</li>
 * </ul>
 */
@Mixin(Player.class)
public abstract class PlayerMixin {

    @Unique
    private static final ThreadLocal<OilAttackContext> ASPECTALCHEMY$OIL_CTX = new ThreadLocal<>();

    @WrapMethod(method = "attack")
    private void aspectalchemy$wrapAttack(Entity target, Operation<Void> original) {
        Player player = (Player) (Object) this;
        ItemStack held = player.getMainHandItem();

        // Melee tipped arrow attack
        if (held.is(Items.TIPPED_ARROW)) {
            if (!(target instanceof LivingEntity livingTarget)
                    || !livingTarget.isAttackable()
                    || livingTarget.skipAttackInteraction(player)) {
                original.call(target);
                return;
            }
            if (player.level() instanceof ServerLevel serverLevel) {
                boolean hurt = livingTarget.hurtServer(serverLevel, player.damageSources().playerAttack(player), 2.0F);
                if (hurt) {
                    if (!livingTarget.isDeadOrDying()) {
                        PotionContents contents = held.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
                        aspectalchemy$applyTippedArrowEffects(serverLevel, player, livingTarget, contents);
                    }
                    if (!player.getAbilities().instabuild) {
                        held.shrink(1);
                        if (player.getRandom().nextBoolean()) {
                            aspectalchemy$returnPlainArrow(player);
                        }
                    }
                }
            }
            return;
        }

        // Capture battle oil attack context on server with exception-safe & re-entrancy-safe cleanup
        OilAttackContext prevCtx = ASPECTALCHEMY$OIL_CTX.get();
        OilAttackContext currentCtx = null;
        if (!player.level().isClientSide() && target instanceof LivingEntity) {
            CoatedOilData oil = BattleOilHelper.getOil(held);
            if (oil != null) {
                currentCtx = new OilAttackContext(player, held, target, oil);
                ASPECTALCHEMY$OIL_CTX.set(currentCtx);
            } else {
                ASPECTALCHEMY$OIL_CTX.remove();
            }
        } else {
            ASPECTALCHEMY$OIL_CTX.remove();
        }

        try {
            original.call(target);
        } finally {
            if (prevCtx != null) {
                ASPECTALCHEMY$OIL_CTX.set(prevCtx);
            } else {
                ASPECTALCHEMY$OIL_CTX.remove();
            }
            if (currentCtx != null && currentCtx.changed
                    && !currentCtx.weapon.isEmpty()
                    && currentCtx.weapon == player.getMainHandItem()) {
                if (currentCtx.chargesRemaining <= 0) {
                    BattleOilHelper.setOil(currentCtx.weapon, null);
                    currentCtx.attacker.level().playSound(
                            null,
                            currentCtx.attacker.getX(), currentCtx.attacker.getY(), currentCtx.attacker.getZ(),
                            SoundEvents.BRUSH_GENERIC,
                            SoundSource.PLAYERS,
                            0.45F,
                            1.3F
                    );
                } else {
                    BattleOilHelper.setOil(currentCtx.weapon, currentCtx.oil.withCharges(currentCtx.chargesRemaining));
                }
            }
        }
    }

    @Redirect(
            method = "attack",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/Entity;hurtOrSimulate(Lnet/minecraft/world/damagesource/DamageSource;F)Z"
            )
    )
    private boolean aspectalchemy$onDirectHurt(Entity target, DamageSource source, float amount) {
        boolean hurt = target.hurtOrSimulate(source, amount);
        OilAttackContext ctx = ASPECTALCHEMY$OIL_CTX.get();
        if (hurt && ctx != null && ctx.chargesRemaining > 0 && target instanceof LivingEntity living && target == ctx.directTarget) {
            if (!living.isDeadOrDying()) {
                aspectalchemy$applyOilHit(ctx, living, false);
            }
        }
        return hurt;
    }

    @Redirect(
            method = {
                    "doSweepAttack(Lnet/minecraft/world/entity/Entity;FLnet/minecraft/world/damagesource/DamageSource;F)V",
                    "doSweepAttack(Lnet/minecraft/world/entity/Entity;FLnet/minecraft/world/damagesource/DamageSource;FLnet/minecraft/world/phys/AABB;)V"
            },
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/LivingEntity;hurtServer(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;F)Z"
            ),
            require = 1
    )
    private boolean aspectalchemy$onSweepHurt(LivingEntity sweepTarget, ServerLevel serverLevel, DamageSource source, float amount) {
        boolean hurt = sweepTarget.hurtServer(serverLevel, source, amount);
        OilAttackContext ctx = ASPECTALCHEMY$OIL_CTX.get();
        if (hurt && ctx != null && ctx.chargesRemaining > 0 && sweepTarget != ctx.directTarget && !sweepTarget.isDeadOrDying()) {
            aspectalchemy$applyOilHit(ctx, sweepTarget, true);
        }
        return hurt;
    }

    @Unique
    private static void aspectalchemy$applyOilHit(OilAttackContext ctx, LivingEntity target, boolean sweep) {
        if (ctx.chargesRemaining <= 0 || !(target.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        CoatedOilData oil = ctx.oil;
        boolean hasInstant = oil.hasInstantEffect();
        boolean missingNonInstant = false;
        for (MobEffectInstance eff : oil.effects()) {
            if (!eff.getEffect().value().isInstantaneous() && !target.hasEffect(eff.getEffect())) {
                missingNonInstant = true;
                break;
            }
        }

        // Sweep only affects targets lacking a non-instant oil effect (or when oil has instant effects)
        if (sweep && !hasInstant && !missingNonInstant) {
            return;
        }

        for (MobEffectInstance eff : oil.effects()) {
            if (eff.getEffect().value().isInstantaneous()) {
                eff.getEffect().value().applyInstantaneousEffect(serverLevel, ctx.attacker, ctx.attacker, target, eff.getAmplifier(), 1.0D);
            } else {
                target.addEffect(new MobEffectInstance(
                        eff.getEffect(),
                        BattleOilHelper.STRIKE_DURATION_TICKS,
                        eff.getAmplifier(),
                        eff.isAmbient(),
                        eff.isVisible(),
                        eff.showIcon()
                ), ctx.attacker);
            }
        }

        ColorParticleOption particle = ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, 0xFF000000 | oil.color());
        serverLevel.sendParticles(
                particle,
                target.getX(), target.getY() + target.getBbHeight() * 0.55, target.getZ(),
                sweep ? 4 : 7,
                0.25, 0.25, 0.25, 0.02
        );

        boolean shouldDrain;
        if (sweep) {
            shouldDrain = ctx.attacker.getRandom().nextFloat() < BattleOilHelper.SWEEP_DRAIN_CHANCE;
        } else if (hasInstant || missingNonInstant) {
            shouldDrain = true;
        } else {
            shouldDrain = ctx.attacker.getRandom().nextFloat() < BattleOilHelper.DIRECT_REFRESH_DRAIN_CHANCE;
        }

        if (shouldDrain) {
            ctx.chargesRemaining = Math.max(0, ctx.chargesRemaining - 1);
            ctx.changed = true;
        }
    }

    @Unique
    private static void aspectalchemy$applyTippedArrowEffects(
            ServerLevel serverLevel,
            Player attacker,
            LivingEntity target,
            PotionContents contents
    ) {
        if (contents.potion().isPresent()) {
            for (MobEffectInstance eff : contents.potion().get().value().getEffects()) {
                if (eff.getEffect().value().isInstantaneous()) {
                    eff.getEffect().value().applyInstantaneousEffect(serverLevel, attacker, attacker, target, eff.getAmplifier(), 0.125D);
                } else {
                    target.addEffect(new MobEffectInstance(
                            eff.getEffect(),
                            BattleOilHelper.STRIKE_DURATION_TICKS,
                            eff.getAmplifier(),
                            eff.isAmbient(),
                            eff.isVisible(),
                            eff.showIcon()
                    ), attacker);
                }
            }
        }
        for (MobEffectInstance eff : contents.customEffects()) {
            if (eff.getEffect().value().isInstantaneous()) {
                eff.getEffect().value().applyInstantaneousEffect(serverLevel, attacker, attacker, target, eff.getAmplifier(), 0.125D);
            } else {
                // Melee tipped-arrow pokes apply a uniform 4s (80 tick) duration matching Battle Oil;
                // bow shots keep PotionStackAdapter's 1/8 pre-scaling untouched.
                target.addEffect(new MobEffectInstance(
                        eff.getEffect(),
                        BattleOilHelper.STRIKE_DURATION_TICKS,
                        eff.getAmplifier(),
                        eff.isAmbient(),
                        eff.isVisible(),
                        eff.showIcon()
                ), attacker);
            }
        }
    }

    @Unique
    private static void aspectalchemy$returnPlainArrow(Player player) {
        ItemStack arrow = new ItemStack(Items.ARROW);
        Inventory inv = player.getInventory();

        for (ItemStack slot : inv.getNonEquipmentItems()) {
            if (!slot.isEmpty()
                    && ItemStack.isSameItemSameComponents(slot, arrow)
                    && slot.getCount() < slot.getMaxStackSize()) {
                slot.grow(1);
                return;
            }
        }
        ItemStack offhand = player.getOffhandItem();
        if (!offhand.isEmpty()
                && ItemStack.isSameItemSameComponents(offhand, arrow)
                && offhand.getCount() < offhand.getMaxStackSize()) {
            offhand.grow(1);
            return;
        }

        if (!inv.add(arrow)) {
            player.drop(arrow, false, Prediction.SERVER_ONLY);
        }
    }
}
