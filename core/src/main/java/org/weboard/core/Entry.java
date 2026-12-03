package org.weboard.core;

import java.util.Objects;

/** A single reading-to-text mapping. Order in the dictionary is significant. */
public final class Entry {
    public final String trigger;
    public final String output;
    public final String comment;
    public final long languagePairs;

    public Entry(String trigger, String output, String comment) {
        this(trigger, output, comment, 0);
    }

    public Entry(String trigger, String output, String comment, long languagePairs) {
        this.trigger = Objects.requireNonNull(trigger, "trigger");
        this.output = Objects.requireNonNull(output, "output");
        this.comment = comment == null ? "" : comment;
        if (trigger.isEmpty() || output.isEmpty()) {
            throw new IllegalArgumentException("Reading and output must both contain text.");
        }
        if (!trigger.equals(TextFormat.trim(trigger))) {
            throw new IllegalArgumentException("Remove spaces around the keyword.");
        }
        for (int i = 0; i < trigger.length(); i++) {
            char ch = trigger.charAt(i);
            if (ch != ' ' && TextFormat.whitespace(ch)) {
                throw new IllegalArgumentException("Use ordinary spaces between words in a keyword.");
            }
        }
        TextFormat.requireValidText(trigger, "reading");
        TextFormat.requireValidText(output, "output");
        TextFormat.requireValidText(this.comment, "comment");
        long inferred = SuggestionLanguages.infer(trigger, output);
        if (languagePairs != 0) SuggestionLanguages.validate(languagePairs, inferred);
        this.languagePairs = languagePairs == 0 ? inferred : languagePairs;
    }

    /** Collision-free, stable key; contains no NUL, so it is safe in preferences. */
    public String identity() {
        return identity(trigger, output);
    }

    public Entry withLanguagePairsFrom(Entry other) {
        long combined = languagePairs | other.languagePairs;
        return combined == languagePairs ? this : new Entry(trigger, output, comment, combined);
    }

    static String identity(String trigger, String output) {
        return trigger.length() + ":" + trigger + output;
    }

    @Override public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof Entry)) return false;
        Entry entry = (Entry) other;
        return trigger.equals(entry.trigger) && output.equals(entry.output)
                && comment.equals(entry.comment) && languagePairs == entry.languagePairs;
    }

    @Override public int hashCode() {
        return Objects.hash(trigger, output, comment, languagePairs);
    }

    @Override public String toString() {
        return trigger + " → " + output;
    }
}
