package org.weboard.core;

/** A bad dictionary row; line numbers start at one. */
public final class Diagnostic {
    public final int lineNumber;
    public final String message;

    public Diagnostic(int lineNumber, String message) {
        this.lineNumber = lineNumber;
        this.message = message;
    }

    @Override public String toString() {
        return "Line " + lineNumber + ": " + message;
    }
}
