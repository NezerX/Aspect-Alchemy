package nezerx.aspectalchemy.alchemy;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.init.ModDataComponents;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Shared rules for battle oil coating on {@code #aspectalchemy:coatable_weapons}:
 * safe {@code +1} sip stepping capped at {@code 2} sips, {@code maxDuration / 4s} charges
 * (or {@code 4} charges for instant-only potions), and matching-effect comparison.
 */
public final class BattleOilHelper {
    public static final TagKey<Item> COATABLE_WEAPONS_TAG = TagKey.create(
            Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "coatable_weapons")
    );

    public static final int STRIKE_DURATION_TICKS = 80; // 4 seconds
    public static final int INSTANT_CHARGES_PER_SIP = 4;
    public static final float DIRECT_REFRESH_DRAIN_CHANCE = 0.33F;
    public static final float SWEEP_DRAIN_CHANCE = 0.25F;

    private BattleOilHelper() {}

    public static boolean isCoatable(ItemStack stack) {
        return !stack.isEmpty() && stack.is(COATABLE_WEAPONS_TAG);
    }

    public static @Nullable CoatedOilData getOil(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        CoatedOilData data = stack.get(ModDataComponents.COATED_OIL.get());
        return (data != null && data.charges() > 0 && !data.effects().isEmpty()) ? data : null;
    }

    public static void setOil(ItemStack stack, @Nullable CoatedOilData data) {
        if (data == null || data.charges() <= 0 || data.effects().isEmpty()) {
            stack.remove(ModDataComponents.COATED_OIL.get());
        } else {
            stack.set(ModDataComponents.COATED_OIL.get(), data);
        }
    }

    public static int computeChargesPerSip(List<MobEffectInstance> effects, float elongationMultiplier) {
        int maxNonInstantDuration = 0;
        for (MobEffectInstance eff : effects) {
            if (!eff.getEffect().value().isInstantenous()) {
                maxNonInstantDuration = Math.max(maxNonInstantDuration, eff.getDuration());
            }
        }
        if (maxNonInstantDuration <= 0) {
            return INSTANT_CHARGES_PER_SIP;
        }
        float scaled = maxNonInstantDuration * Math.max(1.0F, elongationMultiplier);
        return Math.max(1, Math.round(scaled / STRIKE_DURATION_TICKS));
    }

    public static boolean effectsMatch(List<MobEffectInstance> a, List<MobEffectInstance> b) {
        if (a.isEmpty() || a.size() != b.size()) {
            return false;
        }
        for (MobEffectInstance ea : a) {
            boolean found = false;
            for (MobEffectInstance eb : b) {
                if (ea.getEffect() == eb.getEffect() && ea.getAmplifier() == eb.getAmplifier()) {
                    found = true;
                    break;
                }
            }
            if (!found) {
                return false;
            }
        }
        return true;
    }

    /**
     * Returns {@code true} if applying one sip of {@code newEffects} to {@code weapon} is permitted:
     * allowed when uncoated, holding a different oil, or holding matching oil at or below 1 sip's charges.
     */
    public static boolean canApplyOil(ItemStack weapon, List<MobEffectInstance> newEffects) {
        if (!isCoatable(weapon) || newEffects.isEmpty()) {
            return false;
        }
        CoatedOilData current = getOil(weapon);
        if (current == null) {
            return true;
        }
        if (!effectsMatch(current.effects(), newEffects)) {
            return true;
        }
        return current.charges() <= current.chargesPerSip();
    }

    /**
     * Applies one sip of oil to {@code weapon}, mutating its {@link ModDataComponents#COATED_OIL} component.
     * Matching oil steps up safely capped at 2 sips using {@code max(current.chargesPerSip, newChargesPerSip)}
     * so applying an Elongated bottle never loses existing charges.
     */
    public static boolean applyOilSip(
            ItemStack weapon,
            List<MobEffectInstance> newEffects,
            int color,
            float elongationMultiplier
    ) {
        if (!canApplyOil(weapon, newEffects)) {
            return false;
        }
        int newChargesPerSip = computeChargesPerSip(newEffects, elongationMultiplier);
        CoatedOilData current = getOil(weapon);

        if (current != null && effectsMatch(current.effects(), newEffects)) {
            int activePerSip = Math.max(current.chargesPerSip(), newChargesPerSip);
            int nextCharges = Math.min(current.charges() + newChargesPerSip, activePerSip * 2);
            int nextMax = nextCharges > activePerSip ? activePerSip * 2 : activePerSip;
            setOil(weapon, new CoatedOilData(newEffects, nextCharges, nextMax, activePerSip, color));
        } else {
            setOil(weapon, new CoatedOilData(newEffects, newChargesPerSip, newChargesPerSip, newChargesPerSip, color));
        }
        return true;
    }
}
