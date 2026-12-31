package app.brokenn.extension.jiohotstar.settings;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Locale;

/**
 * Pure helpers for the Brokenn overrides: no Android types, no preferences, no allocations that
 * outlive the call. BrokennPrefs reads the state and delegates here so the behaviour can be tested
 * without a device (AGENTS.md rules 1 and 5).
 */
public final class BrokennLogic {
    private BrokennLogic() {}

    public static final float SPEED_MIN = 0.25f;
    public static final float SPEED_MAX = 10f;
    public static final int SKIP_MIN = 1;
    public static final int SKIP_MAX = 60;

    /** Parses a comma or newline separated speed list into ascending, de-duplicated speeds. */
    public static ArrayList<Float> parseSpeeds(String raw) {
        return parse(raw, "[,\n\r]");
    }

    /** Editor input: strictly one speed per line, so a stray comma invalidates the line. */
    public static ArrayList<Float> parseSpeedLines(String raw) {
        return parse(raw, "\n");
    }

    private static ArrayList<Float> parse(String raw, String separator) {
        ArrayList<Float> values = new ArrayList<Float>();
        if (raw == null) return values;
        for (String part : raw.split(separator)) {
            String text = part.trim().replace("x", "").replace("X", "").trim();
            if (text.length() == 0) continue;
            try {
                float parsed = Float.parseFloat(text);
                if (Float.isNaN(parsed) || Float.isInfinite(parsed)) continue;
                // Out-of-range input is clamped to the nearest bound rather than dropped.
                float value = Math.min(SPEED_MAX, Math.max(SPEED_MIN, parsed));
                if (!values.contains(value)) values.add(value);
            } catch (Throwable ignored) {
                // A line that is not a number is simply skipped.
            }
        }
        Collections.sort(values);
        return values;
    }

    /** One speed per line, used to seed the editor. */
    public static String speedLines(ArrayList<Float> speeds) {
        StringBuilder text = new StringBuilder();
        for (Float speed : speeds) {
            if (text.length() > 0) text.append('\n');
            text.append(number(speed));
        }
        return text.toString();
    }

    /**
     * Round-trip safe form for storage: Float.toString keeps 1.0004 and 1.00049 distinct, which
     * the rounded display form below would collapse into the same value.
     */
    public static String serialize(float value) {
        return Float.toString(value);
    }

    /** 1.0 -> "1", 0.5 -> "0.5", 1.125 -> "1.125" */
    public static String number(float value) {
        String text = String.format(Locale.US, "%.3f", value);
        while (text.endsWith("0")) text = text.substring(0, text.length() - 1);
        if (text.endsWith(".")) text = text.substring(0, text.length() - 1);
        return text;
    }

    /** Seconds to skip for a double tap count, honouring the initial value and the increment. */
    public static int skipSeconds(int taps, int initial, int increment) {
        int count = taps < 1 ? 1 : taps;
        return initial + (count - 1) * increment;
    }

    public static int clampSkip(int seconds) {
        if (seconds < SKIP_MIN) return SKIP_MIN;
        return seconds > SKIP_MAX ? SKIP_MAX : seconds;
    }

    /** True when a pill's lottie name marks it as a sponsored placement. */
    public static boolean isSponsoredPill(String lottieName, boolean enabled) {
        if (lottieName == null || !enabled) return false;
        String name = lottieName.toLowerCase(Locale.ROOT);
        return name.contains("swiggy") || name.contains("instamart");
    }

    /** True when a pill segment belongs to the voice assistant orb. */
    public static boolean isAskPill(String lottieName) {
        return lottieName != null && lottieName.contains("cvd_ask");
    }

    /** Sponsored brand tabs win over the user's hidden titles, mirroring the original order. */
    public static boolean shouldSkipTab(boolean hideBrandTabs, String spaceUrl, boolean titleHidden) {
        if (spaceUrl != null && hideBrandTabs && spaceUrl.contains("BrandTab")) return true;
        return titleHidden;
    }
}
