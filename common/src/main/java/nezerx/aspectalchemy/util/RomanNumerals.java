package nezerx.aspectalchemy.util;

public final class RomanNumerals {
    private RomanNumerals() {}

    public static String format(int n) {
        return switch (n) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            case 5 -> "V";
            default -> String.valueOf(n);
        };
    }
}
