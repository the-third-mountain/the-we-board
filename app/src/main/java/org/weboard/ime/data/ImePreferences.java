package org.weboard.ime.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;

import org.weboard.core.SuggestionLanguages;

/** One preference contract shared by the keyboard and its settings activity. */
public final class ImePreferences {
    public static final String DISABLED_LANGUAGE_PAIRS = "disabled_language_pairs";
    private final SharedPreferences preferences;

    public ImePreferences(Context context) {
        preferences = context.getApplicationContext().getSharedPreferences("weboard_settings", Context.MODE_PRIVATE);
    }

    public SharedPreferences shared() { return preferences; }
    public boolean bool(String key, boolean fallback) { return preferences.getBoolean(key, fallback); }
    public int integer(String key, int fallback) { return preferences.getInt(key, fallback); }
    public String string(String key, String fallback) { return preferences.getString(key, fallback); }
    public String theme() { return string("theme", "system"); }
    public boolean usesDarkTheme(Configuration configuration) {
        String theme = theme();
        return "dark".equals(theme) || (!"light".equals(theme)
                && (configuration.uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES);
    }
    public boolean keyBorders() { return bool("key_borders", true); }
    public boolean numberRow() { return bool("number_row", false); }
    public boolean sound() { return bool("sound", false); }
    public boolean haptics() { return bool("haptics", true); }
    public int keyHeight() { return integer("key_height", 52); }
    public int candidateSize() { return integer("candidate_size", 24); }
    public int stripCount() { return integer("strip_count", 6); }
    public boolean prefixMatching() { return bool("prefix_matching", true); }
    public boolean caseSensitive() { return bool("case_sensitive", false); }
    public boolean learnUsage() { return bool("learn_usage", true); }
    public boolean spaceSelectsCandidate() { return bool("space_selects_candidate", false); }
    public boolean appendSpace() { return bool("append_space", false); }
    public boolean autoCaps() { return bool("auto_caps", true); }
    public int longPressDelay() { return integer("long_press_delay", 350); }
    public boolean showComments() { return bool("show_comments", true); }
    public boolean incognito() { return bool("incognito", false); }
    public String oneHanded() { return string("one_handed", "off"); }

    public long disabledLanguagePairs() {
        return preferences.getLong(DISABLED_LANGUAGE_PAIRS, SuggestionLanguages.OTHER_CUNEIFORM_READINGS);
    }

    public void toggleLanguagePairs(long group) {
        long disabled = disabledLanguagePairs();
        long updated = (disabled & group) == 0 ? disabled | group : disabled & ~group;
        preferences.edit().putLong(DISABLED_LANGUAGE_PAIRS, updated).apply();
    }
}
