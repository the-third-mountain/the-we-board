package org.weboard.ime.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;

import org.weboard.core.SuggestionLanguages;

/** One preference contract shared by the keyboard and its settings activity. */
public final class ImePreferences {
    public static final String DISABLED_LANGUAGE_PAIRS = "disabled_language_pairs";
    public static final String HAPTICS = "haptics";
    public static final String HAPTIC_INTENSITY = "haptic_intensity";
    public static final String THEME = "theme";
    public static final String DEFAULT_THEME = "slate";
    public static final String NUMBER_ROW = "number_row";
    public static final String SYMBOL_HINTS = "symbol_hints";
    public static final String KEY_PREVIEW = "key_preview";
    public static final String APOSTROPHE_RETURNS_TO_LETTERS = "apostrophe_returns_to_letters";
    public static final String DOUBLE_SPACE_PERIOD = "double_space_period";
    public static final String KEY_HEIGHT = "key_height";
    public static final String LONG_PRESS_DELAY = "long_press_delay";
    public static final int DEFAULT_HAPTIC_INTENSITY = 35;
    public static final int DEFAULT_KEY_HEIGHT = 49;
    public static final int MIN_LONG_PRESS_DELAY = 150;
    public static final int MAX_LONG_PRESS_DELAY = 700;
    private final SharedPreferences preferences;

    public ImePreferences(Context context) {
        preferences = context.getApplicationContext().getSharedPreferences("weboard_settings", Context.MODE_PRIVATE);
    }

    public SharedPreferences shared() { return preferences; }
    public boolean bool(String key, boolean fallback) { return preferences.getBoolean(key, fallback); }
    public int integer(String key, int fallback) { return preferences.getInt(key, fallback); }
    public String string(String key, String fallback) { return preferences.getString(key, fallback); }
    public String theme() { return string(THEME, DEFAULT_THEME); }
    public boolean usesDarkTheme(Configuration configuration) {
        String theme = theme();
        return DEFAULT_THEME.equals(theme) || "dark".equals(theme) || (!"light".equals(theme)
                && (configuration.uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES);
    }
    public boolean keyBorders() { return bool("key_borders", true); }
    public boolean numberRow() { return bool(NUMBER_ROW, true); }
    public boolean symbolHints() { return bool(SYMBOL_HINTS, true); }
    public boolean keyPreview() { return bool(KEY_PREVIEW, true); }
    public boolean apostropheReturnsToLetters() { return bool(APOSTROPHE_RETURNS_TO_LETTERS, true); }
    public boolean doubleSpacePeriod() { return bool(DOUBLE_SPACE_PERIOD, true); }
    public boolean sound() { return bool("sound", false); }
    public boolean haptics() { return bool(HAPTICS, true); }
    public int hapticIntensity() {
        return Math.max(0, Math.min(100, integer(HAPTIC_INTENSITY, DEFAULT_HAPTIC_INTENSITY)));
    }
    public int keyHeight() { return integer(KEY_HEIGHT, DEFAULT_KEY_HEIGHT); }
    public int candidateSize() { return integer("candidate_size", 24); }
    public int stripCount() { return integer("strip_count", 6); }
    public boolean prefixMatching() { return bool("prefix_matching", true); }
    public boolean caseSensitive() { return bool("case_sensitive", false); }
    public boolean learnUsage() { return bool("learn_usage", true); }
    public boolean spaceSelectsCandidate() { return bool("space_selects_candidate", false); }
    public boolean appendSpace() { return bool("append_space", false); }
    public boolean autoCaps() { return bool("auto_caps", true); }
    public int longPressDelay() {
        return Math.max(MIN_LONG_PRESS_DELAY, Math.min(MAX_LONG_PRESS_DELAY,
                integer(LONG_PRESS_DELAY, MIN_LONG_PRESS_DELAY)));
    }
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
