package nezerx.aspectalchemy.alchemy;

import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import nezerx.aspectalchemy.AspectAlchemyMod;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Shared rules and 1.20.1 NBT storage for battle oil coating on {@code #aspectalchemy:coatable_weapons}.
 * Stored under {@code "AspectCoatedOil"} with {@code Effects}, {@code Charges}, {@code MaxCharges},
 * {@code ChargesPerSip}, and {@code Color}.
 */
public final class BattleOilHelper {
    public static final String TAG_COATED_OIL = "AspectCoatedOil";
    private static final String TAG_EFFECTS = "Effects";
    private static final String TAG_CHARGES = "Charges";
    private static final String TAG_MAX_CHARGES = "MaxCharges";
    private static final String TAG_CHARGES_PER_SIP = "ChargesPerSip";
    private static final String TAG_COLOR = "Color";

    public static final TagKey<Item> COATABLE_WEAPONS_TAG = TagKey.create(
            Registries.ITEM,
            new ResourceLocation(AspectAlchemyMod.MOD_ID, "coatable_weapons")
    );

    public static final int STRIKE_DURATION_TICKS = 80; // 4 seconds
    public static final int INSTANT_CHARGES_PER_SIP = 4;
    public static final float DIRECT_REFRESH_DRAIN_CHANCE = 0.33F;
    public static final float SWEEP_DRAIN_CHANCE = 0.25F;

    public record CoatedOilData(
            List<MobEffectInstance> effects,
            int charges,
            int maxCharges,
            int chargesPerSip,
            int color
    ) {
        public boolean hasInstantEffect() {
            for (MobEffectInstance eff : this.effects) {
                if (eff.getEffect().isInstantenous()) {
                    return true;
                }
            }
            return false;
        }

        public CoatedOilData withCharges(int nextCharges) {
            return new CoatedOilData(this.effects, nextCharges, this.maxCharges, this.chargesPerSip, this.color & 0x00FFFFFF);
        }
    }

    public static final class OilAttackContext {
        public final Player attacker;
        public final ItemStack weapon;
        public final Entity directTarget;
        public final @Nullable CoatedOilData oil;
        public int chargesRemaining;
        public boolean changed;

        public OilAttackContext(Player attacker, ItemStack weapon, Entity directTarget, @Nullable CoatedOilData oil) {
            this.attacker = attacker;
            this.weapon = weapon;
            this.directTarget = directTarget;
            this.oil = oil;
            this.chargesRemaining = oil != null ? oil.charges() : 0;
            this.changed = false;
        }
    }

    private BattleOilHelper() {}

    public static boolean isCoatable(ItemStack stack) {
        return !stack.isEmpty() && stack.is(COATABLE_WEAPONS_TAG);
    }

    public static @Nullable CoatedOilData getOil(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        CompoundTag root = stack.getTag();
        if (root == null || !root.contains(TAG_COATED_OIL, Tag.TAG_COMPOUND)) {
            return null;
        }
        CompoundTag tag = root.getCompound(TAG_COATED_OIL);
        int charges = tag.getInt(TAG_CHARGES);
        if (charges <= 0 || !tag.contains(TAG_EFFECTS, Tag.TAG_LIST)) {
            return null;
        }
        ListTag list = tag.getList(TAG_EFFECTS, Tag.TAG_COMPOUND);
        List<MobEffectInstance> effects = new ArrayList<>(list.size());
        for (int i = 0; i < list.size(); i++) {
            MobEffectInstance eff = MobEffectInstance.load(list.getCompound(i));
            if (eff != null) {
                effects.add(eff);
            }
        }
        if (effects.isEmpty()) {
            return null;
        }
        int chargesPerSip = Math.max(1, tag.getInt(TAG_CHARGES_PER_SIP));
        int maxCharges = Math.max(charges, Math.max(chargesPerSip, tag.getInt(TAG_MAX_CHARGES)));
        int color = tag.getInt(TAG_COLOR) & 0x00FFFFFF;
        return new CoatedOilData(List.copyOf(effects), charges, maxCharges, chargesPerSip, color);
    }

    public static void setOil(ItemStack stack, @Nullable CoatedOilData data) {
        if (stack.isEmpty()) {
            return;
        }
        if (data == null || data.charges() <= 0 || data.effects().isEmpty()) {
            CompoundTag root = stack.getTag();
            if (root != null) {
                root.remove(TAG_COATED_OIL);
            }
            return;
        }
        CompoundTag tag = new CompoundTag();
        ListTag list = new ListTag();
        for (MobEffectInstance eff : data.effects()) {
            list.add(eff.save(new CompoundTag()));
        }
        tag.put(TAG_EFFECTS, list);
        tag.putInt(TAG_CHARGES, data.charges());
        tag.putInt(TAG_MAX_CHARGES, data.maxCharges());
        tag.putInt(TAG_CHARGES_PER_SIP, data.chargesPerSip());
        tag.putInt(TAG_COLOR, data.color() & 0x00FFFFFF);
        stack.getOrCreateTag().put(TAG_COATED_OIL, tag);
    }

    public static int computeChargesPerSip(List<MobEffectInstance> effects, float elongationMultiplier) {
        int maxNonInstantDuration = 0;
        for (MobEffectInstance eff : effects) {
            if (!eff.getEffect().isInstantenous()) {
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
            setOil(weapon, new CoatedOilData(copyEffects(newEffects), nextCharges, nextMax, activePerSip, color & 0x00FFFFFF));
        } else {
            setOil(weapon, new CoatedOilData(copyEffects(newEffects), newChargesPerSip, newChargesPerSip, newChargesPerSip, color & 0x00FFFFFF));
        }
        return true;
    }

    private static List<MobEffectInstance> copyEffects(List<MobEffectInstance> effects) {
        List<MobEffectInstance> copy = new ArrayList<>(effects.size());
        for (MobEffectInstance eff : effects) {
            copy.add(new MobEffectInstance(eff));
        }
        return List.copyOf(copy);
    }
}
