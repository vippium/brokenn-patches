package app.brokenn.extension.jiohotstar.settings;

import android.content.Context;
import android.content.SharedPreferences;

// Runtime settings in SharedPreferences "brokenn_prefs"; every reader fails open.
public final class BrokennPrefs {
    private BrokennPrefs() {}

    private static SharedPreferences prefs() {
        try {
            Context ctx = (Context) Class.forName("android.app.ActivityThread")
                    .getMethod("currentApplication")
                    .invoke(null);
            if (ctx == null) return null;
            return ctx.getSharedPreferences("brokenn_prefs", Context.MODE_PRIVATE);
        } catch (Throwable t) {
            return null;
        }
    }

    private static final java.util.Set<String> REPORTED_TITLES = new java.util.HashSet<>();
    private static final java.util.Set<String> REPORTED_TABS = new java.util.HashSet<>();

    /** Titles are server-sent BFF strings, so compare them stripped of case, spacing and punctuation. */
    private static String norm(String title) {
        if (title == null) return "";
        String lower = title.toLowerCase(java.util.Locale.ROOT).trim();
        StringBuilder out = new StringBuilder(lower.length());
        for (int i = 0; i < lower.length(); i++) {
            char c = lower.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')) {
                out.append(c);
            } else if (Character.isWhitespace(c) || c == '-' || c == '_' || c == '/' || c == '&') {
                out.append(' ');
            }
        }
        return out.toString().trim().replaceAll(" +", " ");
    }

    /** Tab title -> preference key, or null when the tab is not a known one. */
    private static String tabKey(String normTitle) {
        switch (normTitle) {
            case "for you":     return "hide_tab_for_you";
            case "jeeto":       return "hide_tab_jeeto";
            case "memes":       return "hide_tab_memes";
            case "live chat":   return "hide_tab_live_chat";
            case "scorecard":
            case "score card":
            case "score":       return "hide_tab_scorecard";
            case "commentary":  return "hide_tab_commentary";
            case "stats":
            case "statistics":  return "hide_tab_stats";
            case "players":
            case "player":
            case "playing xi":
            case "squad":
            case "squads":
            case "teams":       return "hide_tab_players";
            case "key moments":
            case "key moment":
            case "keymoments":
            case "keymoment":   return "hide_tab_key_moments";
            case "cams":
            case "cam":
            case "cameras":
            case "multi cams":
            case "multicams":   return "hide_tab_cams";
            default:            return null;
        }
    }

    /** Player menu button title -> preference key, or null when the button is not a known one. */
    private static String playerKey(String normTitle) {
        switch (normTitle) {
            case "watch next":
            case "watch more":   return "hide_player_watch_next";
            case "episodes":
            case "episode":      return "hide_player_episodes";
            case "shop":
            case "order food":   return "hide_player_shop";
            case "speed":
            case "playback speed": return "hide_player_speed";
            case "rate":
            case "rate this":    return "hide_player_rate";
            case "next episode": return "hide_player_next_episode";
            case "key moments":
            case "key moment":
            case "keymoments":
            case "keymoment":    return "hide_player_key_moments";
            case "cams":
            case "cam":
            case "cameras":
            case "multi cams":
            case "multicams":
            case "multi camera": return "hide_player_cams";
            case "score":
            case "scorecard":
            case "score card":
            case "scores":       return "hide_player_score";
            case "360":
            case "360 view":
            case "360 mode":
            case "360 video":    return "hide_player_360";
            default:             return null;
        }
    }

    public static boolean isTabHidden(String title) {
        String key = tabKey(norm(title));
        if (key == null) {
            if (title != null && title.length() > 0 && REPORTED_TABS.add(title)) {
                android.util.Log.i("Brokenn", "tab title not mapped: " + title);
            }
            return false;
        }
        return isSet(key);
    }

    /** Live streams title the same slot "Watch more", so compare without case. */
    public static boolean isPlayerButtonHidden(String title) {
        String normalised = norm(title);
        String key = playerKey(normalised);
        if (key == null) {
            String shown = (title == null || title.length() == 0) ? "(empty)" : title;
            if (REPORTED_TITLES.add(shown)) {
                android.util.Log.i("Brokenn", "player button title not mapped: " + shown);
            }
            return false;
        }
        return isSet(key);
    }

    private static final java.util.Set<String> REPORTED_TOP = new java.util.HashSet<>();

    public static void addTopBarItem(Object listObj, Object item) {
        if (item == null) return;
        String label = String.valueOf(item);
        String key = topBarKey(label);
        if (isSet(key)) {
            if (REPORTED_TOP.add("h:" + label)) {
                android.util.Log.i("Brokenn", "top bar hidden: " + label + " -> " + key);
            }
            return;
        }
        if (key == null && REPORTED_TOP.add("u:" + label)) {
            android.util.Log.i("Brokenn", "top bar not mapped: " + label);
        }
        try {
            ((java.util.List) listObj).add(item);
        } catch (Throwable t) {
            android.util.Log.i("Brokenn", "top bar add failed: " + t);
        }
    }

    // Top bar elements arrive as data-class toString() labels from the sealed hierarchy bt.1/a.
    private static String topBarKey(String label) {
        if (label.startsWith("Setting(")) return "hide_player_top_settings";
        if (label.equals("Lock")) return "hide_player_top_lock";
        if (label.equals("Landscape")) return "hide_player_top_fullscreen";
        if (label.equals("Portrait")) return "hide_player_top_fullscreen";
        if (label.startsWith("Vr360(")) return "hide_player_360";
        if (label.startsWith("Cast(data=")) return "hide_player_top_cast";
        return null;
    }

    public static boolean isPlayerBackHidden() {
        return isSet("hide_player_top_back");
    }

    private static boolean isSet(String key) {
        if (key == null) return false;
        SharedPreferences p = prefs();
        return p != null && p.getBoolean(key, false);
    }
    // Drops trays whose header title is in the hidden list; same list when nothing matches.
    // [Implementation] BffTabbedFeedWidget.d -> header title field b, stable in the pinned dexes.
    public static java.util.List filterShelfList(java.util.List listObj) {

        java.util.List<?> list = (java.util.List<?>) listObj;
        SharedPreferences p = prefs();
        String raw = p == null ? null : p.getString("hidden_shelves", "");
        if (raw == null || raw.length() == 0) return list;

        java.util.ArrayList<String> needles = new java.util.ArrayList<String>();
        for (String part : raw.split("[,\\n]")) {
            String needle = normalizeTitle(part);
            if (needle.length() > 0) needles.add(needle);
        }
        if (needles.isEmpty()) return list;

        java.util.ArrayList<Object> keep = new java.util.ArrayList<Object>();
        int dropped = 0;
        for (Object item : list) {
            if (item != null && isHiddenWidget(item, needles)) {
                dropped++;
                android.util.Log.i("Brokenn", "feed filter: dropped tray "
                    + item.getClass().getSimpleName());
                continue;
            }
            keep.add(item);
        }
        if (dropped > 0) {
            android.util.Log.i("Brokenn", "feed filter: " + dropped + " tray(s) dropped");
        }
        return keep;
    }

    // True when any plausible title in the widget model tree matches the hidden list.
    private static boolean isHiddenWidget(Object widget, java.util.List<String> needles) {
        java.util.ArrayList<String> found = new java.util.ArrayList<String>();
        collectStrings(widget, found, 0);
        for (String s : found) {
            if (isHiddenTitle(s, needles)) return true;
        }
        return false;
    }

    // Candidate titles: non-empty String fields that are not URLs or UUIDs, nested to depth 3.
    private static void collectStrings(Object obj, java.util.List<String> out, int depth) {
        if (obj == null || depth > 3 || out.size() > 24) return;
        Class<?> c = obj.getClass();
        String cname = c.getName();
        if (cname.startsWith("java.") || cname.startsWith("kotlin.")) return;
        for (java.lang.reflect.Field f : c.getDeclaredFields()) {
            try {
                if (java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
                f.setAccessible(true);
                Object v = f.get(obj);
                if (v instanceof String) {
                    String s = (String) v;
                    if (s.length() > 1 && !s.startsWith("/") && !s.contains("://")
                        && !(s.length() == 36 && s.charAt(8) == '-')) {
                        out.add(s);
                    }
                } else if (v != null && !(v instanceof Number) && !(v instanceof Boolean)
                    && !(v instanceof java.util.List)) {
                    collectStrings(v, out, depth + 1);
                }
            } catch (Throwable t) {
            }
        }
    }

    private static boolean isHiddenTitle(String title, java.util.List<String> needles) {
        String lower = normalizeTitle(title);
        for (String needle : needles) {
            if (lower.equals(needle)) return true;
        }
        return false;
    }

    private static String normalizeTitle(String title) {
        if (title == null) return "";
        return title.replace('\u2019', '\'').replace('\u00A0', ' ')
            .trim().toLowerCase(java.util.Locale.ROOT).replaceAll(" +", " ");
    }

    /** True when sponsored brand tabs (Shop, Order Food, ...) should be dropped. */
    public static boolean hideBrandTabs() {
        return flag("hide_brand_tabs");
    }

    /** True when floating sponsored pills should be dropped. */
    public static boolean hideSponsoredPills() {
        return flag("hide_sponsored_pills");
    }

    /**
     * Tab decision for the watch page: sponsored brand tabs first, then the user's hidden titles.
     * Keeping the string checks here means the hook only has to pass title and space URL.
     */
    public static boolean shouldSkipTab(String title, String spaceUrl) {
        if (spaceUrl != null && hideBrandTabs() && spaceUrl.contains("BrandTab")) return true;
        return isTabHidden(title);
    }

    /** True when a pill's lottie name marks it as a sponsored placement. */
    public static boolean isSponsoredPill(String lottieName) {
        if (lottieName == null || !hideSponsoredPills()) return false;
        String name = lottieName.toLowerCase(java.util.Locale.ROOT);
        return name.contains("swiggy") || name.contains("instamart");
    }

    /** True when a pill segment belongs to the voice assistant orb. */
    public static boolean isAskPill(String lottieName) {
        return lottieName != null && lottieName.contains("cvd_ask");
    }

    private static boolean flag(String key) {
        SharedPreferences p = prefs();
        return p != null && p.getBoolean(key, false);
    }

    // ------------------------------------------------------------------ speeds

    private static final String SPEED_KEY = "custom_speeds";
    private static final String SPEED_DEFAULTS_KEY = "custom_speeds_defaults";
    private static final String SPEED_OPTION_CLASS =
        "com.hotstar.bff.models.widget.BffPlayerSettingsPlaybackSpeedOption";
    private static final float SPEED_MIN = 0.25f;
    private static final float SPEED_MAX = 10.0f;

    /** Parses a comma or newline separated list into ascending, de-duplicated speeds. */
    public static java.util.ArrayList<Float> parseSpeeds(String raw) {
        java.util.ArrayList<Float> values = new java.util.ArrayList<Float>();
        if (raw == null) return values;
        for (String part : raw.split("[,\\n\\r]")) {
            try {
                float value = Float.parseFloat(part.trim().replace("x", "").replace("X", ""));
                if (value >= SPEED_MIN && value <= SPEED_MAX && !values.contains(value)) {
                    values.add(value);
                }
            } catch (Throwable ignored) {
            }
        }
        java.util.Collections.sort(values);
        return values;
    }

    /** Editor input: strictly one speed per line, so stray commas are not treated as separators. */
    public static java.util.ArrayList<Float> parseSpeedLines(String raw) {
        java.util.ArrayList<Float> values = new java.util.ArrayList<Float>();
        if (raw == null) return values;
        for (String line : raw.split("\n")) {
            String text = line.trim().replace("x", "").replace("X", "").trim();
            if (text.length() == 0) continue;
            try {
                float value = Float.parseFloat(text);
                if (value >= SPEED_MIN && value <= SPEED_MAX && !values.contains(value)) {
                    values.add(value);
                }
            } catch (Throwable ignored) {
            }
        }
        java.util.Collections.sort(values);
        return values;
    }

    /** Configured speeds, ascending. Empty means the stock JioHotstar list is used. */
    public static java.util.ArrayList<Float> customSpeeds() {
        return parseSpeeds(prefString(SPEED_KEY, ""));
    }

    public static String customSpeedsRaw() {
        return prefString(SPEED_KEY, "");
    }

    /** The stock list as last seen from the player, so reset can restore it. */
    public static String stockSpeedsRaw() {
        return prefString(SPEED_DEFAULTS_KEY, "");
    }

    public static void setCustomSpeeds(java.util.List<Float> speeds) {
        StringBuilder csv = new StringBuilder();
        for (Float speed : speeds) {
            if (csv.length() > 0) csv.append(',');
            csv.append(number(speed));
        }
        SharedPreferences p = prefs();
        if (p != null) p.edit().putString(SPEED_KEY, csv.toString()).apply();
    }

    /**
     * Replaces the stock speed menu with the configured one. Returns the stock list untouched
     * unless custom speeds are set, so nothing changes for users who never open the editor.
     */
    public static java.util.ArrayList<Object> applySpeedList(java.util.ArrayList<Object> stock) {
        if (stock == null) return null;
        rememberStockSpeeds(stock);

        java.util.ArrayList<Float> wanted = customSpeeds();
        if (wanted.isEmpty()) return stock;

        try {
            Class<?> type = Class.forName(SPEED_OPTION_CLASS);
            java.lang.reflect.Constructor<?> ctor =
                type.getConstructor(String.class, String.class, boolean.class, float.class);
            java.lang.reflect.Field title = type.getField("b");
            java.lang.reflect.Field isSelected = type.getField("d");
            java.lang.reflect.Field speed = type.getField("e");

            // Borrow JioHotstar's own suffix ("1.5x" vs "1.5x") and its current selection.
            String suffix = "x";
            float current = 1f;
            boolean hasCurrent = false;
            for (Object option : stock) {
                if (option == null || !type.isInstance(option)) continue;
                if (!hasCurrent && isSelected.getBoolean(option)) {
                    current = speed.getFloat(option);
                    hasCurrent = true;
                }
                Object label = title.get(option);
                if (label instanceof String) {
                    String tail = ((String) label).replaceAll("[0-9.\\s]", "");
                    if (tail.length() > 0) suffix = tail;
                }
            }

            java.util.ArrayList<Object> rebuilt = new java.util.ArrayList<Object>(wanted.size());
            for (Float value : wanted) {
                boolean selected = hasCurrent && Math.abs(value - current) < 0.001f;
                rebuilt.add(ctor.newInstance(number(value) + suffix, "", selected, value));
            }
            return rebuilt;
        } catch (Throwable t) {
            android.util.Log.i("Brokenn", "speed menu rebuild failed: " + t);
            return stock;
        }
    }

    private static void rememberStockSpeeds(java.util.ArrayList<Object> stock) {
        try {
            Class<?> type = Class.forName(SPEED_OPTION_CLASS);
            java.lang.reflect.Field speed = type.getField("e");
            java.util.ArrayList<Float> values = new java.util.ArrayList<Float>();
            for (Object option : stock) {
                if (option != null && type.isInstance(option)) values.add(speed.getFloat(option));
            }
            if (values.isEmpty()) return;
            java.util.Collections.sort(values);
            StringBuilder csv = new StringBuilder();
            for (Float value : values) {
                if (csv.length() > 0) csv.append(',');
                csv.append(number(value));
            }
            SharedPreferences p = prefs();
            if (p != null && !csv.toString().equals(p.getString(SPEED_DEFAULTS_KEY, ""))) {
                p.edit().putString(SPEED_DEFAULTS_KEY, csv.toString()).apply();
            }
        } catch (Throwable ignored) {
        }
    }

    // ------------------------------------------------------------ double tap skip

    private static final String SKIP_INITIAL_KEY = "skip_initial";
    private static final String SKIP_INCREMENT_KEY = "skip_increment";
    private static final int SKIP_MIN = 1;
    private static final int SKIP_MAX = 60;

    public static int skipInitial() {
        return prefInt(SKIP_INITIAL_KEY, 10);
    }

    public static int skipIncrement() {
        return prefInt(SKIP_INCREMENT_KEY, 10);
    }

    public static void setSkipInitial(int seconds) {
        SharedPreferences p = prefs();
        if (p != null) p.edit().putInt(SKIP_INITIAL_KEY, clampSkip(seconds)).apply();
    }

    public static void setSkipIncrement(int seconds) {
        SharedPreferences p = prefs();
        if (p != null) p.edit().putInt(SKIP_INCREMENT_KEY, clampSkip(seconds)).apply();
    }

    public static String skipSummary() {
        return skipInitial() + "s, then +" + skipIncrement() + "s per tap";
    }

    /** Seconds to skip for a double tap count, honouring the initial value and the increment. */
    public static int skipSeconds(int taps) {
        int count = taps < 1 ? 1 : taps;
        return skipInitial() + (count - 1) * skipIncrement();
    }

    private static int clampSkip(int seconds) {
        return seconds < SKIP_MIN ? SKIP_MIN : (seconds > SKIP_MAX ? SKIP_MAX : seconds);
    }

    private static int prefInt(String key, int fallback) {
        SharedPreferences p = prefs();
        return p == null ? fallback : p.getInt(key, fallback);
    }

    /** 1.0 -> "1", 0.5 -> "0.5", 1.125 -> "1.125" */
    public static String number(float value) {
        String text = String.format(java.util.Locale.US, "%.3f", value);
        while (text.endsWith("0")) text = text.substring(0, text.length() - 1);
        if (text.endsWith(".")) text = text.substring(0, text.length() - 1);
        return text;
    }

    private static String prefString(String key, String fallback) {
        SharedPreferences p = prefs();
        String value = p == null ? null : p.getString(key, fallback);
        return value == null ? fallback : value;
    }
}
