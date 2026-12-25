package nezerx.aspectalchemy.alchemy;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Per-attack server context for battle oil hits (lives outside {@code nezerx.aspectalchemy.mixin}
 * to satisfy SpongePowered Mixin classloading rules).
 */
public final class OilAttackContext {
    public final Player attacker;
    public final ItemStack weapon;
    public final Entity directTarget;
    public final CoatedOilData oil;
    public int chargesRemaining;
    public boolean changed;

    public OilAttackContext(Player attacker, ItemStack weapon, Entity directTarget, CoatedOilData oil) {
        this.attacker = attacker;
        this.weapon = weapon;
        this.directTarget = directTarget;
        this.oil = oil;
        this.chargesRemaining = oil.charges();
    }
}
