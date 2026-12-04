package org.weboard.ime;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.TextView;

import org.weboard.core.SuggestionLanguages;
import org.weboard.core.SuggestionLanguages.Input;
import org.weboard.core.SuggestionLanguages.Output;
import org.weboard.ime.data.ImePreferences;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;

/** Native Android View previews, not claims of physical-device verification. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "w412dp-h915dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SettingsRenderingTest {
    @Test public void dictionaryPageLoadsAndRendersTheSeedEntries() throws Exception {
        try (ActivityController<SettingsActivity> controller = start("light")) {
            SettingsActivity activity = controller.get();
            settle(activity);
            View root = content(activity);
            measure(root);
            assertNotNull(findText(root, "We Board: Learn the goddamn alphabet"));
            assertNotNull(findText(root, "Import"));
            assertNotNull(findText(root, "Export"));
            assertNotNull(findText(root, "person"));
            render(root, "weboard-dictionary.png");
        }
    }

    @Test public void settingsPageExposesWorkingControlsAndRenders() throws Exception {
        try (ActivityController<SettingsActivity> controller = start("dark")) {
            SettingsActivity activity = controller.get();
            settle(activity);
            View root = content(activity);
            View tab = findText(root, "Settings");
            assertNotNull(tab);
            assertTrue(tab.performClick());
            settle(activity);
            measure(root);
            assertNotNull(findText(root, "Suggestion languages"));
            assertNotNull(findText(root, "Theme & layout"));
            render(root, "weboard-settings.png");

            openSection(root, "Preferences");
            assertNotNull(findText(root, "Long-press delay · 150 ms"));
            assertNotNull(findText(root, "Touch and hold for symbols"));
            activity.onBackPressed();
            openSection(root, "Typing & candidates");
            assertNotNull(findText(root, "Prefix suggestions"));
            assertNotNull(findText(root, "Space selects exact matches"));
            activity.onBackPressed();
            openSection(root, "Theme & layout");
            assertNotNull(findText(root, "Dark gray"));
            assertNotNull(findText(root, "Key borders"));
            measure(root);
            render(root, "weboard-theme.png");
        }
    }

    @Test public void languageGridUpdatesCellsAndBothGroupToggles() throws Exception {
        try (ActivityController<SettingsActivity> controller = start("light")) {
            SettingsActivity activity = controller.get();
            settle(activity);
            View root = content(activity);
            assertTrue(findText(root, "Settings").performClick());
            openSection(root, "Suggestion languages");
            measure(root);
            CheckBox cell = findToggle(root, "Mandarin Pinyin to Cuneiform");
            CheckBox row = findToggle(root, "All suggestions from Mandarin Pinyin");
            CheckBox column = findToggle(root, "All suggestions in Cuneiform");
            assertNotNull(cell);
            assertNotNull(row);
            assertNotNull(column);
            ImePreferences prefs = new ImePreferences(activity);
            assertEquals(SuggestionLanguages.OTHER_CUNEIFORM_READINGS, prefs.disabledLanguagePairs());
            assertTrue(findToggle(root, "Other cuneiform readings").performClick());
            assertEquals(0L, prefs.disabledLanguagePairs());
            assertTrue(cell.isChecked() && row.isChecked() && column.isChecked());
            assertTrue(cell.performClick());
            assertFalse(cell.isChecked());
            assertEquals("Partly enabled", row.getStateDescription());
            assertEquals("Partly enabled", column.getStateDescription());
            assertEquals(SuggestionLanguages.pair(Input.PINYIN, Output.CUNEIFORM), prefs.disabledLanguagePairs());
            assertTrue(row.performClick());
            assertTrue(row.isChecked());
            assertTrue(row.performClick());
            assertEquals(SuggestionLanguages.row(Input.PINYIN), prefs.disabledLanguagePairs());
            assertTrue(column.performClick());
            assertTrue(cell.isChecked());
            assertTrue(column.performClick());
            long expected = SuggestionLanguages.row(Input.PINYIN) | SuggestionLanguages.column(Output.CUNEIFORM);
            assertEquals(expected, new ImePreferences(activity).disabledLanguagePairs());
        }
    }

    @Test public void scriptShortcutsAndBookReadingsToggleIndependently() throws Exception {
        try (ActivityController<SettingsActivity> controller = start("light")) {
            SettingsActivity activity = controller.get();
            settle(activity);
            View root = content(activity);
            assertTrue(findText(root, "Settings").performClick());
            openSection(root, "Suggestion languages");
            CheckBox hanzi = findToggle(root, "ASCII to Hanzi");
            CheckBox kanji = findToggle(root, "ASCII to Kanji");
            CheckBox book = findToggle(root, "A Taste of Cun readings");
            CheckBox other = findToggle(root, "Other cuneiform readings");
            assertTrue(hanzi.isChecked() && kanji.isChecked() && book.isChecked());
            assertFalse(other.isChecked());
            assertTrue(hanzi.performClick());
            assertFalse(hanzi.isChecked());
            assertTrue(kanji.isChecked());
            assertTrue(book.isChecked());
            assertFalse(findToggle(root, "Mandarin Pinyin to Hanzi").isChecked());
            assertTrue(book.performClick());
            assertFalse(book.isChecked());
            assertTrue(findToggle(root, "English to Cuneiform").isChecked());
            long disabled = SuggestionLanguages.column(Output.HANZI)
                    | SuggestionLanguages.row(Input.BOOK_SUMERIAN)
                    | SuggestionLanguages.OTHER_CUNEIFORM_READINGS;
            ImePreferences prefs = new ImePreferences(activity);
            assertEquals(disabled, prefs.disabledLanguagePairs());
            prefs.shared().edit().putLong(ImePreferences.DISABLED_LANGUAGE_PAIRS, 0).commit();
            assertEquals(0L, new ImePreferences(activity).disabledLanguagePairs());
        }
    }

    private void openSection(View root, String title) {
        View label = findText(root, title);
        assertNotNull(label);
        while (!label.isClickable() && label.getParent() instanceof View parent) label = parent;
        assertTrue(label.performClick());
    }

    private static CheckBox findToggle(View view, String description) {
        if (view instanceof CheckBox box && description.equals(box.getContentDescription())) return box;
        if (view instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) {
                CheckBox found = findToggle(group.getChildAt(i), description);
                if (found != null) return found;
            }
        }
        return null;
    }

    private ActivityController<SettingsActivity> start(String theme) {
        new ImePreferences(RuntimeEnvironment.getApplication()).shared().edit().clear()
                .putString("theme", theme).commit();
        return Robolectric.buildActivity(SettingsActivity.class).setup();
    }

    private void settle(SettingsActivity activity) throws Exception {
        Field field = SettingsActivity.class.getDeclaredField("worker");
        field.setAccessible(true);
        ExecutorService executor = (ExecutorService) field.get(activity);
        // Loading posts the page; constructing that page then queues its list filter.
        for (int pass = 0; pass < 3; pass++) {
            executor.submit(() -> { }).get(10, TimeUnit.SECONDS);
            Shadows.shadowOf(Looper.getMainLooper()).idle();
        }
    }

    private View content(SettingsActivity activity) {
        return ((ViewGroup) activity.findViewById(android.R.id.content)).getChildAt(0);
    }

    private void measure(View root) {
        int width = root.getResources().getDisplayMetrics().widthPixels;
        int height = root.getResources().getDisplayMetrics().heightPixels;
        root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, width, height);
    }

    private void render(View root, String filename) throws Exception {
        Bitmap bitmap = Bitmap.createBitmap(root.getMeasuredWidth(), root.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bitmap));
        Set<Integer> colors = new HashSet<>();
        for (int y = 0; y < bitmap.getHeight(); y += 17) {
            for (int x = 0; x < bitmap.getWidth(); x += 17) colors.add(bitmap.getPixel(x, y));
        }
        assertTrue("The settings page must draw actual UI", colors.size() > 24);
        File directory = new File("build/previews");
        assertTrue(directory.isDirectory() || directory.mkdirs());
        File file = new File(directory, filename);
        try (FileOutputStream stream = new FileOutputStream(file)) {
            assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream));
        }
        bitmap.recycle();
        assertTrue(file.isFile() && file.length() > 10_000);
    }

    private View findText(View view, String value) {
        if (view instanceof TextView && value.contentEquals(((TextView) view).getText())) return view;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int index = 0; index < group.getChildCount(); index++) {
                View found = findText(group.getChildAt(index), value);
                if (found != null) return found;
            }
        }
        return null;
    }
}
