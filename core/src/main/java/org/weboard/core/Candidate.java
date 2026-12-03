package org.weboard.core;

/** Text offered for insertion. Comments are displayed but never inserted. */
public final class Candidate {
    public final String trigger;
    public final String output;
    public final String comment;
    public final boolean exact;
    public final boolean protoSinaitic;

    public Candidate(String trigger, String output, String comment, boolean exact) {
        this(trigger, output, comment, exact, false);
    }

    Candidate(String trigger, String output, String comment, boolean exact, boolean protoSinaitic) {
        this.trigger = trigger;
        this.output = output;
        this.comment = comment;
        this.exact = exact;
        this.protoSinaitic = protoSinaitic;
    }

    public String identity() {
        return Entry.identity(trigger, output);
    }

    @Override public String toString() {
        return trigger + " → " + output;
    }
}
