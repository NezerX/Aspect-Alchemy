package nezerx.aspectalchemy.alchemy;

import net.minecraft.world.item.DyeColor;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class DyeMixer {
    private DyeMixer() {}

    private static final Map<DyeColor, Integer> TEXTURE_DIFFUSE_COLORS = new EnumMap<>(DyeColor.class);
    private static final Map<DyeColor, Integer> FIREWORK_COLORS = new EnumMap<>(DyeColor.class);

    static {
        TEXTURE_DIFFUSE_COLORS.put(DyeColor.WHITE, 0xF9FFFE);
        TEXTURE_DIFFUSE_COLORS.put(DyeColor.ORANGE, 0xF9801D);
        TEXTURE_DIFFUSE_COLORS.put(DyeColor.MAGENTA, 0xC74EBD);
        TEXTURE_DIFFUSE_COLORS.put(DyeColor.LIGHT_BLUE, 0x3AB3DA);
        TEXTURE_DIFFUSE_COLORS.put(DyeColor.YELLOW, 0xFED83D);
        TEXTURE_DIFFUSE_COLORS.put(DyeColor.LIME, 0x80C71F);
        TEXTURE_DIFFUSE_COLORS.put(DyeColor.PINK, 0xF38BAA);
        TEXTURE_DIFFUSE_COLORS.put(DyeColor.GRAY, 0x474F52);
        TEXTURE_DIFFUSE_COLORS.put(DyeColor.LIGHT_GRAY, 0x9D9D97);
        TEXTURE_DIFFUSE_COLORS.put(DyeColor.CYAN, 0x169C9C);
        TEXTURE_DIFFUSE_COLORS.put(DyeColor.PURPLE, 0x8932B8);
        TEXTURE_DIFFUSE_COLORS.put(DyeColor.BLUE, 0x3C44AA);
        TEXTURE_DIFFUSE_COLORS.put(DyeColor.BROWN, 0x835432);
        TEXTURE_DIFFUSE_COLORS.put(DyeColor.GREEN, 0x5E7C16);
        TEXTURE_DIFFUSE_COLORS.put(DyeColor.RED, 0xB02E26);
        TEXTURE_DIFFUSE_COLORS.put(DyeColor.BLACK, 0x1D1D21);

        FIREWORK_COLORS.put(DyeColor.WHITE, 0xF0F0F0);
        FIREWORK_COLORS.put(DyeColor.ORANGE, 0xEB8844);
        FIREWORK_COLORS.put(DyeColor.MAGENTA, 0xC354CD);
        FIREWORK_COLORS.put(DyeColor.LIGHT_BLUE, 0x6689D3);
        FIREWORK_COLORS.put(DyeColor.YELLOW, 0xDECF2A);
        FIREWORK_COLORS.put(DyeColor.LIME, 0x41CD34);
        FIREWORK_COLORS.put(DyeColor.PINK, 0xD88198);
        FIREWORK_COLORS.put(DyeColor.GRAY, 0x434343);
        FIREWORK_COLORS.put(DyeColor.LIGHT_GRAY, 0xABABAB);
        FIREWORK_COLORS.put(DyeColor.CYAN, 0x287697);
        FIREWORK_COLORS.put(DyeColor.PURPLE, 0x7B2FBE);
        FIREWORK_COLORS.put(DyeColor.BLUE, 0x253192);
        FIREWORK_COLORS.put(DyeColor.BROWN, 0x51301A);
        FIREWORK_COLORS.put(DyeColor.GREEN, 0x3B511A);
        FIREWORK_COLORS.put(DyeColor.RED, 0xB3312C);
        FIREWORK_COLORS.put(DyeColor.BLACK, 0x1E1B1B);
    }

    private record OkLabColor(DyeColor dye, double l, double a, double b) {}

    private static final List<OkLabColor> DYE_OKLAB_PALETTE = buildDyeOkLabPalette();

    private static List<OkLabColor> buildDyeOkLabPalette() {
        DyeColor[] values = DyeColor.values();
        List<OkLabColor> palette = new ArrayList<>(values.length);
        for (DyeColor color : values) {
            double[] lab = rgbToOkLab(TEXTURE_DIFFUSE_COLORS.getOrDefault(color, 0xFFFFFF));
            palette.add(new OkLabColor(color, lab[0], lab[1], lab[2]));
        }
        return palette;
    }

    public static int blendColors(List<DyeColor> dyes) {
        if (dyes.isEmpty()) {
            return AlchemyConstants.DEFAULT_WATER_COLOR;
        }
        if (dyes.size() == 1) {
            return FIREWORK_COLORS.getOrDefault(dyes.get(0), AlchemyConstants.DEFAULT_WATER_COLOR);
        }
        int totalR = 0;
        int totalG = 0;
        int totalB = 0;
        int totalMax = 0;
        int count = dyes.size();
        for (DyeColor dyeColor : dyes) {
            int rgb = FIREWORK_COLORS.getOrDefault(dyeColor, 0xFFFFFF);
            int r = (rgb >> 16) & 0xFF;
            int g = (rgb >> 8) & 0xFF;
            int b = rgb & 0xFF;
            totalMax += Math.max(r, Math.max(g, b));
            totalR += r;
            totalG += g;
            totalB += b;
        }
        int avgR = totalR / count;
        int avgG = totalG / count;
        int avgB = totalB / count;
        float avgMax = (float) totalMax / count;
        float maxOfAvg = Math.max(avgR, Math.max(avgG, avgB));
        if (maxOfAvg > 0) {
            avgR = (int) (avgR * avgMax / maxOfAvg);
            avgG = (int) (avgG * avgMax / maxOfAvg);
            avgB = (int) (avgB * avgMax / maxOfAvg);
        }
        return (Math.min(255, avgR) << 16) | (Math.min(255, avgG) << 8) | Math.min(255, avgB);
    }

    public static DyeColor findNearestDyeColor(int targetRgb) {
        double[] targetLab = rgbToOkLab(targetRgb);
        DyeColor best = DyeColor.WHITE;
        double bestDist = Double.MAX_VALUE;
        for (OkLabColor candidate : DYE_OKLAB_PALETTE) {
            double dl = targetLab[0] - candidate.l();
            double da = targetLab[1] - candidate.a();
            double db = targetLab[2] - candidate.b();
            double dist = dl * dl + da * da + db * db;
            if (dist < bestDist) {
                bestDist = dist;
                best = candidate.dye();
            }
        }
        return best;
    }

    private static double[] rgbToOkLab(int rgb) {
        double r = srgbToLinear(((rgb >> 16) & 0xFF) / 255.0);
        double g = srgbToLinear(((rgb >> 8) & 0xFF) / 255.0);
        double b = srgbToLinear((rgb & 0xFF) / 255.0);

        double l = Math.cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b);
        double m = Math.cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b);
        double s = Math.cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b);

        return new double[]{
                0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s,
                1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s,
                0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s
        };
    }

    private static double srgbToLinear(double c) {
        return c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }
}
