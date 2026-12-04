package org.weboard.ime;

import android.content.Context;
import android.os.Vibrator;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.Selection;
import android.view.View;
import android.view.inputmethod.BaseInputConnection;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;

import org.weboard.core.Candidate;
import org.weboard.core.SuggestionLanguages;
import org.weboard.core.SuggestionLanguages.Input;
import org.weboard.core.SuggestionLanguages.Output;
import org.weboard.ime.data.DictionaryRepository;
import org.weboard.ime.data.ImePreferences;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.Shadows;
import org.robolectric.shadows.ShadowVibrator;

import java.lang.reflect.Field;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.*;

/** Runs the actual IME against Android's editable InputConnection implementation. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class CompositionTest {
    public static class TestIme extends WeboardService {
        InputConnection connection;
        EditorInfo info;
        @Override public InputConnection getCurrentInputConnection() { return connection; }
        @Override public EditorInfo getCurrentInputEditorInfo() { return info; }
    }

    private ServiceController<TestIme> controller;
    private TestIme ime;
    private BaseInputConnection connection;
    private ImePreferences preferences;
    private DictionaryRepository repository;
    private int editorAction;

    @Before public void create() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        preferences = new ImePreferences(context);
        preferences.shared().edit().clear().commit();
        Field singleton = DictionaryRepository.class.getDeclaredField("instance");
        singleton.setAccessible(true);
        singleton.set(null, null);
        context.deleteFile("dictionary.txt");
        context.getSharedPreferences("weboard_usage", Context.MODE_PRIVATE).edit().clear().commit();
        repository = DictionaryRepository.get(context);
        controller = Robolectric.buildService(TestIme.class).create();
        ime = controller.get();
        connection = new BaseInputConnection(new View(context), true) {
            @Override public boolean performEditorAction(int action) { editorAction = action; return true; }
        };
        ime.connection = connection;
        ime.info = new EditorInfo();
        ime.info.inputType = InputType.TYPE_CLASS_TEXT;
        ime.info.imeOptions = EditorInfo.IME_ACTION_NONE;
        ime.onStartInput(ime.info, false);
        drain();
    }

    @After public void destroy() {
        if (controller != null) controller.destroy();
    }

    private void drain() throws Exception {
        Field field = WeboardService.class.getDeclaredField("worker");
        field.setAccessible(true);
        ExecutorService executor = (ExecutorService) field.get(ime);
        executor.submit(() -> { }).get(10, TimeUnit.SECONDS);
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        executor.submit(() -> { }).get(10, TimeUnit.SECONDS);
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
    }

    @SuppressWarnings("unchecked") private List<Candidate> candidates() throws Exception {
        drain();
        Field field = WeboardService.class.getDeclaredField("candidates");
        field.setAccessible(true);
        return (List<Candidate>) field.get(ime);
    }

    private String text() { return connection.getEditable().toString(); }
    private void type(String text) { text.codePoints().forEach(cp -> ime.onText(new String(Character.toChars(cp)))); }

    @Test public void hapticIntensityChangesKeyPulsesAndHonorsOffSettings() {
        Settings.System.putInt(ime.getContentResolver(), Settings.System.HAPTIC_FEEDBACK_ENABLED, 1);
        ime.onCreateInputView();
        Vibrator vibrator = ime.getSystemService(Vibrator.class);
        ShadowVibrator motor = Shadows.shadowOf(vibrator);
        motor.setHasVibrator(true);
        motor.setHasAmplitudeControl(false);

        type("a");
        assertTrue(motor.isVibrating());
        long defaultPulse = motor.getMilliseconds();
        preferences.shared().edit().putInt(ImePreferences.HAPTIC_INTENSITY, 100).apply();
        type("b");
        assertTrue(motor.getMilliseconds() > defaultPulse);

        vibrator.cancel();
        preferences.shared().edit().putInt(ImePreferences.HAPTIC_INTENSITY, 0).apply();
        type("c");
        assertFalse(motor.isVibrating());
        preferences.shared().edit().putInt(ImePreferences.HAPTIC_INTENSITY, 100)
                .putBoolean(ImePreferences.HAPTICS, false).apply();
        type("d");
        assertFalse(motor.isVibrating());
        preferences.shared().edit().putBoolean(ImePreferences.HAPTICS, true).apply();
        Settings.System.putInt(ime.getContentResolver(), Settings.System.HAPTIC_FEEDBACK_ENABLED, 0);
        type("e");
        assertFalse(motor.isVibrating());
    }

    @Test public void candidateReplacesReadingAndInsertsWholeSequence() throws Exception {
        type("woman");
        assertEquals("woman", text());
        List<Candidate> found = candidates();
        assertEquals(4, found.size());
        ime.onCandidate(found.get(2));
        assertEquals("𒃲𒊩", text());
        assertEquals(-1, BaseInputConnection.getComposingSpanStart(connection.getEditable()));
        assertEquals(Integer.valueOf(1), repository.usageSnapshot().get(found.get(2).identity()));
    }

    @Test public void aliasesAndSpaceCommitWithoutUnwantedSpace() {
        enableSpaceConversion();
        type("lugal");
        ime.onSpace();
        assertEquals("𒈗", text());
        type("nv");
        ime.onSpace();
        assertEquals("𒈗女", text());
    }

    @Test public void keywordsCanContainSpaces() throws Exception {
        type("ox head");
        assertEquals("ox head", text());
        Candidate paleo = candidates().stream().filter(candidate -> candidate.output.equals("𐤀"))
                .findFirst().orElseThrow();
        ime.onCandidate(paleo);
        assertEquals("𐤀", text());
    }

    @Test public void leavingANonmatchingPhraseStartsANewKeyword() throws Exception {
        type("wild sky");
        assertEquals("wild sky", text());
        ime.onCandidate(candidates().get(0));
        assertEquals("wild 𒀭", text());
    }

    @Test public void spaceKeepsUnfinishedPrefixesLiteral() {
        type("luga");
        ime.onSpace();
        assertEquals("luga ", text());
    }

    @Test public void doubleSpaceAddsSentencePunctuationAndCanBeDisabled() {
        type("unmapped");
        ime.onSpace();
        ime.onSpace();
        assertEquals("unmapped. ", text());

        preferences.shared().edit().putBoolean(ImePreferences.DOUBLE_SPACE_PERIOD, false).apply();
        type("unmapped");
        ime.onSpace();
        ime.onSpace();
        assertEquals("unmapped. unmapped  ", text());
    }

    @Test public void unmappedEnglishAndRawModeRemainLiteral() {
        type("unmapped"); ime.onSpace();
        assertEquals("unmapped ", text());
        ime.onModeToggle();
        type("woman"); ime.onSpace();
        assertEquals("unmapped woman ", text());
    }

    @Test public void spaceKeepsCommonEnglishWordsLiteralByDefault() throws Exception {
        type("king");
        assertEquals("𒈗", candidates().get(0).output);
        ime.onSpace();
        type("woman");
        assertTrue(candidates().stream().anyMatch(candidate -> candidate.output.equals("𓁐")));
        ime.onSpace();
        assertEquals("king woman ", text());
    }

    @Test public void liveLanguageSettingsAffectTapsAndSpaceAcceptance() throws Exception {
        type("ren");
        List<Candidate> found = candidates();
        assertEquals("人", found.get(0).output);
        assertTrue(found.stream().noneMatch(candidate -> candidate.output.equals("𒈗")));
        long cuneiform = SuggestionLanguages.pair(Input.PINYIN, Output.CUNEIFORM);
        preferences.toggleLanguagePairs(cuneiform);
        Candidate king = candidates().stream().filter(candidate -> candidate.output.equals("𒈗"))
                .findFirst().orElseThrow();
        preferences.toggleLanguagePairs(cuneiform);
        ime.onCandidate(king);
        assertEquals("ren", text());
        assertTrue(candidates().stream().noneMatch(candidate -> candidate.output.equals("𒈗")));
        preferences.toggleLanguagePairs(cuneiform);
        preferences.toggleLanguagePairs(SuggestionLanguages.column(Output.HANZI));
        enableSpaceConversion();
        ime.onSpace();
        assertEquals("𒈗", text());
    }

    @Test public void backspaceNeverSplitsCuneiformSurrogatesOrSelection() throws Exception {
        type("lugal");
        ime.onCandidate(candidates().get(0));
        ime.onBackspace();
        assertEquals("", text());
        type("𒈗");
        ime.onBackspace();
        assertEquals("", text());
        connection.commitText("A𒈗B", 1);
        Selection.setSelection(connection.getEditable(), 1, 3);
        ime.onBackspace();
        assertEquals("AB", text());
    }

    @Test public void enterKeepsLiteralAndPerformsEditorActionInOneTap() {
        ime.info.imeOptions = EditorInfo.IME_ACTION_SEARCH;
        type("woman"); ime.onEnter();
        assertEquals("woman", text());
        assertEquals(EditorInfo.IME_ACTION_SEARCH, editorAction);
    }

    @Test public void explicitAppendSpaceSettingWorks() {
        preferences.shared().edit().putBoolean("append_space", true).commit();
        enableSpaceConversion();
        type("sky"); ime.onSpace();
        assertEquals("𒀭 ", text());
    }

    @Test public void passwordsNeverComposeSuggestOrLearn() throws Exception {
        ime.info.inputType = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD;
        ime.onStartInput(ime.info, false);
        type("woman");
        assertTrue(candidates().isEmpty());
        assertEquals(-1, BaseInputConnection.getComposingSpanStart(connection.getEditable()));
        ime.onSpace();
        assertEquals("woman ", text());
        assertTrue(repository.usageSnapshot().isEmpty());
    }

    @Test public void editorNoLearningFlagStillAllowsConversion() throws Exception {
        ime.info.imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING;
        ime.onStartInput(ime.info, false);
        type("woman");
        assertEquals(4, candidates().size());
        enableSpaceConversion();
        ime.onSpace();
        assertEquals("女", text());
        assertTrue(repository.usageSnapshot().isEmpty());
    }

    @Test public void staleCandidateTapCannotCommitAfterQueryChanges() throws Exception {
        type("woman");
        Candidate stale = candidates().get(2);
        ime.onBackspace();
        ime.onCandidate(stale);
        assertEquals("woma", text());
    }

    @Test public void cursorMovementEndsCompositionWithoutLosingText() throws Exception {
        enableSpaceConversion();
        type("woman");
        candidates();
        Selection.setSelection(connection.getEditable(), 0);
        ime.onUpdateSelection(5, 5, 0, 0, 0, 5);
        type("an"); ime.onSpace();
        assertEquals("𒀭woman", text());
    }

    @Test public void restartingInputKeepsPreviouslyTypedLiteral() {
        enableSpaceConversion();
        type("woman");
        ime.onStartInput(ime.info, true);
        type("an"); ime.onSpace();
        assertEquals("woman𒀭", text());
    }

    @Test public void newEditorDoesNotReceiveOldComposition() {
        enableSpaceConversion();
        type("woman");
        ime.onFinishInput();
        connection = new BaseInputConnection(new View(RuntimeEnvironment.getApplication()), true);
        ime.connection = connection;
        ime.onStartInput(ime.info, false);
        type("sky"); ime.onSpace();
        assertEquals("𒀭", text());
    }

    private void enableSpaceConversion() {
        preferences.shared().edit().putBoolean("space_selects_candidate", true).commit();
    }
}
