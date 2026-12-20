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
        String key = playerKey(norm(title));
        if (key == null) {
            if (title != null && title.length() > 0 && REPORTED_TITLES.add(title)) {
                android.util.Log.i("Brokenn", "player button title not mapped: " + title);
            }
            return false;
        }
        return isSet(key);
    }

    public static void addTopBarItem(Object listObj, Object item) {
        if (item != null && isSet(topBarKey(String.valueOf(item)))) return;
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

    private static boolean flag(String key) {
        SharedPreferences p = prefs();
        return p != null && p.getBoolean(key, false);
    }
}
