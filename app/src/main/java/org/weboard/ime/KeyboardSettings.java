package org.weboard.ime;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import org.weboard.ime.data.ImePreferences;

import java.util.function.Consumer;

/** Controls for typing, appearance, key feedback, and learning. */
final class KeyboardSettings {
    enum Section {
        LANGUAGES("Suggestion languages", "Choose input languages and output scripts", "文"),
        PREFERENCES("Preferences", "Number row, capitalization, and key press", "⌨︎"),
        THEME("Theme & layout", "Colors, key borders, and keyboard size", "◐"),
        TYPING("Typing & candidates", "Prefix suggestions, Space, and candidate notes", "↳"),
        PERSONALIZATION("Personalization", "Candidate ranking and incognito", "◉");

        final String title;
        final String description;
        final String symbol;

        Section(String title, String description, String symbol) {
            this.title = title;
            this.description = description;
            this.symbol = symbol;
        }
    }

    private final Activity activity;
    private final SettingsViews views;
    private final ImePreferences preferences;
    private final Runnable refresh;
    private final Runnable clearUsage;

    KeyboardSettings(Activity activity, SettingsViews views, ImePreferences preferences,
                     Runnable refresh, Runnable clearUsage) {
        this.activity = activity;
        this.views = views;
        this.preferences = preferences;
        this.refresh = refresh;
        this.clearUsage = clearUsage;
    }

    void showIndex(LinearLayout content, Consumer<Section> open) {
        LinearLayout list = views.column();
        list.setBackground(views.shape(views.surface, 20));
        list.setClipToOutline(true);
        Section[] sections = Section.values();
        for (int i = 0; i < sections.length; i++) {
            Section section = sections[i];
            if (i > 0) views.divider(list, 64);
            list.addView(views.preferenceRow(section.title, section.description, section.symbol,
                    () -> open.accept(section)));
        }
        content.addView(list, views.cardParams());
    }

    void populate(LinearLayout content, Section section) {
        switch (section) {
            case LANGUAGES -> new SuggestionSettings(activity, views, preferences).populate(content);
            case PREFERENCES -> showPreferences(content);
            case THEME -> showTheme(content);
            case TYPING -> showTyping(content);
            case PERSONALIZATION -> showPersonalization(content);
        }
    }

    private void showTyping(LinearLayout content) {
        LinearLayout typing = views.card();
        toggle(typing, "Prefix suggestions", "Show matching completions while you type a trigger.", "prefix_matching", true);
        toggle(typing, "Case-sensitive triggers", "Treat gal and Gal as different triggers.", "case_sensitive", false);
        toggle(typing, "Space selects exact matches", "Use Space to accept the first exact match.", "space_selects_candidate", false);
        toggle(typing, "Space after a candidate", "Add a space after tapping or accepting a candidate.", "append_space", false);
        toggle(typing, "Candidate notes", "Show # comments in the expanded candidate panel.", "show_comments", true);
        choice(typing, "Candidates in the strip", "strip_count", new String[]{"3", "4", "5", "6"}, new String[]{"3", "4", "5", "6"}, "6", true);
        content.addView(typing, views.cardParams());
    }

    private void showTheme(LinearLayout content) {
        LinearLayout appearance = views.card();
        choice(appearance, "Theme", ImePreferences.THEME,
                new String[]{"Slate", "Follow system", "Light gray", "Dark gray"},
                new String[]{ImePreferences.DEFAULT_THEME, "system", "light", "dark"}, ImePreferences.DEFAULT_THEME, false);
        toggle(appearance, "Key borders", "Use separate rounded keys.", "key_borders", true);
        choice(appearance, "One-handed layout", "one_handed", new String[]{"Off", "Left", "Right"}, new String[]{"off", "left", "right"}, "off", false);
        slider(appearance, "Key height", ImePreferences.KEY_HEIGHT, 40, 68, ImePreferences.DEFAULT_KEY_HEIGHT, " dp");
        slider(appearance, "Candidate text size", "candidate_size", 18, 36, 24, " sp");
        content.addView(appearance, views.cardParams());
    }

    private void showPreferences(LinearLayout content) {
        LinearLayout typing = views.card();
        toggle(typing, "Number row", "Keep digits above the letter keys.", ImePreferences.NUMBER_ROW, true);
        toggle(typing, "Auto-capitalization", "Capitalize at the start of sentences.", "auto_caps", true);
        content.addView(typing, views.cardParams());

        views.section(content, "Shortcuts");
        LinearLayout shortcuts = views.card();
        toggle(shortcuts, "Double-space period", "Tap Space twice to type a period followed by a space.",
                ImePreferences.DOUBLE_SPACE_PERIOD, true);
        toggle(shortcuts, "Return to letters after an apostrophe", "Switch back after typing an apostrophe on the symbols page.",
                ImePreferences.APOSTROPHE_RETURNS_TO_LETTERS, true);
        toggle(shortcuts, "Touch and hold for symbols", "Show a shortcut in the corner of each letter key.",
                ImePreferences.SYMBOL_HINTS, true);
        content.addView(shortcuts, views.cardParams());

        views.section(content, "Key press");
        LinearLayout feedback = views.card();
        toggle(feedback, "Haptic feedback", "Vibrate on key presses when the device permits it.", ImePreferences.HAPTICS, true);
        slider(feedback, "Haptic intensity", ImePreferences.HAPTIC_INTENSITY, 0, 100,
                ImePreferences.DEFAULT_HAPTIC_INTENSITY, "%");
        toggle(feedback, "Sound", "Play a soft key-click sound.", "sound", false);
        toggle(feedback, "Key pop-up", "Preview the character under your finger.", ImePreferences.KEY_PREVIEW, true);
        slider(feedback, "Long-press delay", ImePreferences.LONG_PRESS_DELAY,
                ImePreferences.MIN_LONG_PRESS_DELAY, ImePreferences.MAX_LONG_PRESS_DELAY,
                ImePreferences.MIN_LONG_PRESS_DELAY, " ms");
        content.addView(feedback, views.cardParams());
    }

    private void showPersonalization(LinearLayout content) {
        LinearLayout privacy = views.card();
        toggle(privacy, "Learn candidate choices", "Move your frequently chosen mappings toward the front. Counts stay on this device.", "learn_usage", true);
        toggle(privacy, "Incognito", "Ignore and stop updating candidate-choice history.", "incognito", false);
        privacy.addView(views.button("Clear learned ranking", () -> new AlertDialog.Builder(activity)
                .setTitle("Reset candidate ranking?").setMessage("Candidate ordering returns to file order.")
                .setNegativeButton("Cancel", null).setPositiveButton("Reset", (dialog, which) -> {
                    clearUsage.run();
                }).show()));
        content.addView(privacy, views.cardParams());
        TextView note = views.text("Your text and dictionary are processed on this device.", 13, views.muted);
        note.setPadding(views.dp(4), views.dp(8), views.dp(4), views.dp(20));
        content.addView(note);
    }

    private void toggle(LinearLayout container, String title, String description, String key, boolean fallback) {
        LinearLayout line = views.row();
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setMinimumHeight(views.dp(56));
        line.setPadding(0, views.dp(8), 0, views.dp(8));
        LinearLayout words = views.column();
        words.addView(views.text(title, 15, views.ink));
        TextView note = views.text(description, 12, views.muted);
        note.setPadding(0, views.dp(3), views.dp(10), 0);
        words.addView(note);
        line.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        Switch control = new Switch(activity);
        control.setContentDescription(title);
        control.setChecked(preferences.bool(key, fallback));
        control.setThumbTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{views.accent, views.muted}));
        control.setOnCheckedChangeListener((button, checked) -> preferences.shared().edit().putBoolean(key, checked).apply());
        line.addView(control);
        line.setOnClickListener(view -> control.setChecked(!control.isChecked()));
        container.addView(line);
    }

    private void choice(LinearLayout container, String title, String key, String[] labels, String[] values, String fallback, boolean integer) {
        String selected = integer ? Integer.toString(preferences.integer(key, Integer.parseInt(fallback))) : preferences.string(key, fallback);
        int chosen = 0;
        for (int i = 0; i < values.length; i++) if (values[i].equals(selected)) chosen = i;
        final int current = chosen;
        container.addView(views.preferenceRow(title, labels[current], null, () -> new AlertDialog.Builder(activity)
                .setTitle(title).setSingleChoiceItems(labels, current, (dialog, which) -> {
            if (integer) preferences.shared().edit().putInt(key, Integer.parseInt(values[which])).apply();
            else preferences.shared().edit().putString(key, values[which]).apply();
            dialog.dismiss();
            if (ImePreferences.THEME.equals(key)) activity.recreate(); else refresh.run();
        }).setNegativeButton("Cancel", null).show()));
    }

    private void slider(LinearLayout container, String title, String key, int minimum, int maximum, int fallback, String unit) {
        int initialValue = Math.max(minimum, Math.min(maximum, preferences.integer(key, fallback)));
        TextView label = views.text(activity.getString(R.string.settings_slider_value, title,
                initialValue, unit), 15, views.ink);
        label.setPadding(0, views.dp(12), 0, views.dp(4));
        container.addView(label);
        SeekBar slider = new SeekBar(activity);
        slider.setMax(maximum - minimum);
        slider.setProgress(initialValue - minimum);
        slider.setProgressTintList(android.content.res.ColorStateList.valueOf(views.accent));
        slider.setThumbTintList(android.content.res.ColorStateList.valueOf(views.accent));
        slider.setContentDescription(title);
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int value, boolean fromUser) {
                label.setText(activity.getString(R.string.settings_slider_value, title, value + minimum, unit));
                if (fromUser) preferences.shared().edit().putInt(key, value + minimum).apply();
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { }
            @Override public void onStopTrackingTouch(SeekBar bar) {
                preferences.shared().edit().putInt(key, bar.getProgress() + minimum).apply();
            }
        });
        container.addView(slider, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, views.dp(44)));
    }

}
