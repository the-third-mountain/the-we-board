package org.weboard.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Valid rows and every invalid-row diagnostic; importing policy belongs to the UI. */
public final class ParseResult {
    public final List<Entry> entries;
    public final List<Diagnostic> diagnostics;

    public ParseResult(List<Entry> entries, List<Diagnostic> diagnostics) {
        this.entries = Collections.unmodifiableList(new ArrayList<>(entries));
        this.diagnostics = Collections.unmodifiableList(new ArrayList<>(diagnostics));
    }

    public boolean hasErrors() {
        return !diagnostics.isEmpty();
    }
}
