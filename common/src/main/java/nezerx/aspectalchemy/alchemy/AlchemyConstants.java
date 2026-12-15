package nezerx.aspectalchemy.alchemy;

import nezerx.aspectalchemy.config.AlchemyConfig;

public final class AlchemyConstants {
    private AlchemyConstants() {}

    public static final int HEAT_CHECK_INTERVAL = 10;
    public static final int MAX_INGREDIENTS = 3;
    public static final int MIN_EFFECT_POWER = 2;
    public static final int DEFAULT_WATER_COLOR = 0x3F76E4;

    public static int boilTicks() { return AlchemyConfig.get().boilTicks; }
    public static int arrowsPerLevel() { return AlchemyConfig.get().arrowsPerLevel; }
    public static int baseEffectDuration() { return AlchemyConfig.get().baseEffectDuration; }
    public static int shortenedSideEffectDuration() { return AlchemyConfig.get().shortenedSideEffectDuration; }
    public static int bathEffectDuration() { return AlchemyConfig.get().bathEffectDuration; }
    public static int instantEffectCooldown() { return AlchemyConfig.get().instantEffectCooldown; }
    public static float boilDamage() { return AlchemyConfig.get().boilDamage; }
}
