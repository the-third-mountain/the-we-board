package org.weboard.core;

/** Internal rules shared by parser and entry validation. */
final class TextFormat {
    private TextFormat() { }

    static boolean whitespace(char ch) {
        return Character.isWhitespace(ch) || Character.isSpaceChar(ch);
    }

    static String trim(String value) {
        int start = 0;
        int end = value.length();
        while (start < end && whitespace(value.charAt(start))) start++;
        while (end > start && whitespace(value.charAt(end - 1))) end--;
        return value.substring(start, end);
    }

    static void requireValidText(String value, String field) {
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            if (Character.isHighSurrogate(ch)) {
                if (i + 1 >= value.length() || !Character.isLowSurrogate(value.charAt(i + 1))) {
                    throw new IllegalArgumentException("Invalid Unicode in " + field + ".");
                }
                i++;
            } else if (Character.isLowSurrogate(ch)) {
                throw new IllegalArgumentException("Invalid Unicode in " + field + ".");
            } else if ((Character.isISOControl(ch) && ch != '\t')
                    || ch == '\u2028' || ch == '\u2029') {
                throw new IllegalArgumentException("Unsupported control character in " + field + ".");
            }
        }
    }
}
