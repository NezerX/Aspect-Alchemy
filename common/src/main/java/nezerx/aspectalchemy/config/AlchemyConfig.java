package nezerx.aspectalchemy.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.architectury.platform.Platform;
import nezerx.aspectalchemy.AspectAlchemyMod;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

public final class AlchemyConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static AlchemyConfig instance = new AlchemyConfig();

    public int boilTicks = 200;
    public int arrowsPerLevel = 32;
    public int baseEffectDuration = 3600;
    public int shortenedSideEffectDuration = 600;
    public int instantEffectCooldown = 20;
    public float boilDamage = 1.0F;
    public double bathRegularDrainChance = 0.05;
    public double bathInstantDrainChance = 1.0;
    public int maxBathEffectDurationTicks = 3600;
    public int maxRegularAmplifier = 1;
    public int maxRareAmplifier = 2;
    public boolean enableArmorInfusion = true;
    public boolean overrideAmendments = true;
    public String cauldronDyeingMode = "AUTO";
    public boolean renderGuidePagesOnLectern = true;
    public boolean renderGuidePagesInHand = true;
    public boolean hideUndiscoveredInRecipeViewers = true;

    public static AlchemyConfig get() {
        return instance;
    }

    public static boolean isCauldronDyeingEnabled() {
        String mode = instance.cauldronDyeingMode;
        if ("DISABLED".equalsIgnoreCase(mode)) return false;
        if ("ENABLED".equalsIgnoreCase(mode)) return true;
        return instance.overrideAmendments || !Platform.isModLoaded("amendments");
    }

    public static void load() {
        Path configFile = Platform.getConfigFolder().resolve("aspectalchemy.json");
        if (Files.exists(configFile)) {
            try (Reader reader = Files.newBufferedReader(configFile)) {
                AlchemyConfig loaded = GSON.fromJson(reader, AlchemyConfig.class);
                if (loaded != null) {
                    loaded.sanitize();
                    instance = loaded;
                }
            } catch (Exception e) {
                AspectAlchemyMod.LOGGER.error("Failed to load config from {}, using defaults", configFile, e);
                instance = new AlchemyConfig();
            }
        } else {
            instance = new AlchemyConfig();
        }
        save(configFile);
    }

    private static void save(Path configFile) {
        try {
            Files.createDirectories(configFile.getParent());
            try (Writer writer = Files.newBufferedWriter(configFile)) {
                GSON.toJson(instance, writer);
            }
        } catch (IOException e) {
            AspectAlchemyMod.LOGGER.error("Failed to save config to {}", configFile, e);
        }
    }

    private void sanitize() {
        boilTicks = Math.max(1, boilTicks);
        arrowsPerLevel = Math.max(1, arrowsPerLevel);
        baseEffectDuration = Math.max(1, baseEffectDuration);
        shortenedSideEffectDuration = Math.max(1, shortenedSideEffectDuration);
        instantEffectCooldown = Math.max(1, instantEffectCooldown);
        boilDamage = Math.max(0.0F, boilDamage);
        bathRegularDrainChance = Math.max(0.0, Math.min(1.0, bathRegularDrainChance));
        bathInstantDrainChance = Math.max(0.0, Math.min(1.0, bathInstantDrainChance));
        maxBathEffectDurationTicks = Math.max(1, maxBathEffectDurationTicks);
        maxRegularAmplifier = Math.max(0, Math.min(255, maxRegularAmplifier));
        maxRareAmplifier = Math.max(maxRegularAmplifier, Math.min(255, maxRareAmplifier));
        String normalized = cauldronDyeingMode == null ? "AUTO" : cauldronDyeingMode.trim().toUpperCase(Locale.ROOT);
        if (!"AUTO".equals(normalized) && !"ENABLED".equals(normalized) && !"DISABLED".equals(normalized)) {
            normalized = "AUTO";
        }
        cauldronDyeingMode = normalized;
    }
}
