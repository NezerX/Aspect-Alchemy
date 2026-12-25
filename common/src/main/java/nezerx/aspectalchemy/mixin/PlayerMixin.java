package nezerx.aspectalchemy.mixin;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import nezerx.aspectalchemy.alchemy.BattleOilHelper;
import nezerx.aspectalchemy.alchemy.BattleOilHelper.CoatedOilData;
import nezerx.aspectalchemy.alchemy.BattleOilHelper.OilAttackContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * Handles melee combat hooks on {@link Player#attack(Entity)} without MixinExtras or inner classes:
 * <ul>
 *   <li>Hit-gated melee {@code minecraft:tipped_arrow} pokes (2.0F dmg, fixed 80-tick / 4s duration, 50% plain arrow return).</li>
 *   <li>Hit-gated battle oil weapon coating (direct hit and Sweeping Edge drain).</li>
 * </ul>
 */
@Mixin(Player.class)
public abstract class PlayerMixin {

    @Unique
    private static final ThreadLocal<Deque<OilAttackContext>> ASPECTALCHEMY$OIL_CTX_STACK = new ThreadLocal<>();

    @Inject(method = "attack", at = @At("HEAD"), cancellable = true)
    private void aspectalchemy$beforeAttack(Entity target, CallbackInfo ci) {
        Player player = (Player) (Object) this;
        ItemStack held = player.getMainHandItem();

        // 1. Melee tipped arrow attack (hit-gated)
        if (held.is(Items.TIPPED_ARROW)) {
            if (!(target instanceof LivingEntity livingTarget)
                    || !livingTarget.isAttackable()
                    || livingTarget.skipAttackInteraction(player)) {
                return;
            }
            if (!player.level().isClientSide) {
                boolean hit = livingTarget.hurt(player.damageSources().playerAttack(player), 2.0F);
                if (hit) {
                    if (!livingTarget.isDeadOrDying()) {
                        aspectalchemy$applyTippedArrowEffects(player, livingTarget, PotionUtils.getMobEffects(held));
                    }
                    if (!player.getAbilities().instabuild) {
                        held.shrink(1);
                        if (player.getRandom().nextBoolean()) {
                            aspectalchemy$returnPlainArrow(player);
                        }
                    }
                }
            }
            ci.cancel();
            return;
        }

        // 2. Push battle oil attack context onto stack (null sentinel keeps push/pop strictly balanced)
        OilAttackContext currentCtx = null;
        if (!player.level().isClientSide && target instanceof LivingEntity) {
            CoatedOilData oil = BattleOilHelper.getOil(held);
            if (oil != null) {
                currentCtx = new OilAttackContext(player, held, target, oil);
            }
        }
        Deque<OilAttackContext> stack = ASPECTALCHEMY$OIL_CTX_STACK.get();
        if (stack == null) {
            stack = new ArrayDeque<>();
            ASPECTALCHEMY$OIL_CTX_STACK.set(stack);
        }
        // ArrayDeque forbids null elements; use empty-marker context with null oil when unarmed/uncoated
        if (currentCtx == null) {
            stack.push(new OilAttackContext(player, ItemStack.EMPTY, target, null));
        } else {
            stack.push(currentCtx);
        }
    }

    @Inject(method = "attack", at = @At("RETURN"))
    private void aspectalchemy$afterAttack(Entity target, CallbackInfo ci) {
        Deque<OilAttackContext> stack = ASPECTALCHEMY$OIL_CTX_STACK.get();
        if (stack == null || stack.isEmpty()) {
            return;
        }
        OilAttackContext ctx = stack.pop();
        if (stack.isEmpty()) {
            ASPECTALCHEMY$OIL_CTX_STACK.remove();
        }
        if (ctx.oil == null || !ctx.changed || ctx.weapon.isEmpty() || ctx.weapon != ctx.attacker.getMainHandItem()) {
            return;
        }
        if (ctx.chargesRemaining <= 0) {
            BattleOilHelper.setOil(ctx.weapon, null);
            ctx.attacker.level().playSound(
                    null,
                    ctx.attacker.getX(), ctx.attacker.getY(), ctx.attacker.getZ(),
                    SoundEvents.BRUSH_GENERIC,
                    SoundSource.PLAYERS,
                    0.45F,
                    1.3F
            );
        } else {
            BattleOilHelper.setOil(ctx.weapon, ctx.oil.withCharges(ctx.chargesRemaining));
        }
    }

    @Redirect(
            method = "attack",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"
            )
    )
    private boolean aspectalchemy$onDirectHurt(Entity target, DamageSource source, float amount) {
        boolean hurt = target.hurt(source, amount);
        OilAttackContext ctx = aspectalchemy$peekActiveOil();
        if (hurt && ctx != null && ctx.chargesRemaining > 0 && target instanceof LivingEntity living && target == ctx.directTarget) {
            if (!living.isDeadOrDying()) {
                aspectalchemy$applyOilHit(ctx, living, false);
            }
        }
        return hurt;
    }

    @Redirect(
            method = "attack",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"
            )
    )
    private boolean aspectalchemy$onSweepHurt(LivingEntity sweepTarget, DamageSource source, float amount) {
        boolean hurt = sweepTarget.hurt(source, amount);
        OilAttackContext ctx = aspectalchemy$peekActiveOil();
        if (hurt && ctx != null && ctx.chargesRemaining > 0 && sweepTarget != ctx.directTarget && !sweepTarget.isDeadOrDying()) {
            aspectalchemy$applyOilHit(ctx, sweepTarget, true);
        }
        return hurt;
    }

    @Unique
    private static OilAttackContext aspectalchemy$peekActiveOil() {
        Deque<OilAttackContext> stack = ASPECTALCHEMY$OIL_CTX_STACK.get();
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        OilAttackContext ctx = stack.peek();
        return ctx.oil != null ? ctx : null;
    }

    @Unique
    private static void aspectalchemy$applyOilHit(OilAttackContext ctx, LivingEntity target, boolean sweep) {
        if (ctx.chargesRemaining <= 0) {
            return;
        }
        CoatedOilData oil = ctx.oil;
        if (oil == null) {
            return;
        }
        boolean hasInstant = oil.hasInstantEffect();
        boolean missingNonInstant = false;
        for (MobEffectInstance eff : oil.effects()) {
            if (!eff.getEffect().isInstantenous() && !target.hasEffect(eff.getEffect())) {
                missingNonInstant = true;
                break;
            }
        }

        if (sweep && !hasInstant && !missingNonInstant) {
            return;
        }

        for (MobEffectInstance eff : oil.effects()) {
            if (eff.getEffect().isInstantenous()) {
                eff.getEffect().applyInstantenousEffect(ctx.attacker, ctx.attacker, target, eff.getAmplifier(), 1.0D);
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

        if (target.level() instanceof ServerLevel serverLevel) {
            double r = ((oil.color() >> 16) & 0xFF) / 255.0;
            double g = ((oil.color() >> 8) & 0xFF) / 255.0;
            double b = (oil.color() & 0xFF) / 255.0;
            int count = sweep ? 4 : 7;
            for (int i = 0; i < count; i++) {
                double ox = (serverLevel.random.nextDouble() - 0.5) * 0.5;
                double oy = (serverLevel.random.nextDouble() - 0.5) * 0.5;
                double oz = (serverLevel.random.nextDouble() - 0.5) * 0.5;
                serverLevel.sendParticles(
                        ParticleTypes.ENTITY_EFFECT,
                        target.getX() + ox,
                        target.getY() + target.getBbHeight() * 0.55 + oy,
                        target.getZ() + oz,
                        0, r, g, b, 1.0
                );
            }
        }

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
            Player attacker,
            LivingEntity target,
            List<MobEffectInstance> effects
    ) {
        for (MobEffectInstance eff : effects) {
            if (eff.getEffect().isInstantenous()) {
                eff.getEffect().applyInstantenousEffect(attacker, attacker, target, eff.getAmplifier(), 0.125D);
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

    @Unique
    private static void aspectalchemy$returnPlainArrow(Player player) {
        ItemStack arrow = new ItemStack(Items.ARROW);
        Inventory inv = player.getInventory();

        for (ItemStack slot : inv.items) {
            if (!slot.isEmpty()
                    && ItemStack.isSameItemSameTags(slot, arrow)
                    && slot.getCount() < slot.getMaxStackSize()) {
                slot.grow(1);
                return;
            }
        }
        for (ItemStack slot : inv.offhand) {
            if (!slot.isEmpty()
                    && ItemStack.isSameItemSameTags(slot, arrow)
                    && slot.getCount() < slot.getMaxStackSize()) {
                slot.grow(1);
                return;
            }
        }

        if (!inv.add(arrow)) {
            player.drop(arrow, false);
        }
    }
}
