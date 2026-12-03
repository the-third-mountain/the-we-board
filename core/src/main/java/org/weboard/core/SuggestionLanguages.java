package org.weboard.core;

import java.util.Locale;
import java.util.StringJoiner;

/** Language pairs carried by dictionary entries and controlled by the settings grid. */
public final class SuggestionLanguages {
    public enum Input {
        ENGLISH, PINYIN, ROMAJI, SUMERIAN, EGYPTIAN, PROTO_SINAITIC, PALEO_HEBREW, BOOK_SUMERIAN
    }

    public enum Output {
        CUNEIFORM, EGYPTIAN, PROTO_SINAITIC, PALEO_HEBREW, HANZI, KANJI, OTHER
    }

    private static final Input[] INPUTS = Input.values();
    private static final Output[] OUTPUTS = Output.values();
    private static final long ALL_PAIRS = supportedPairs();
    public static final long OTHER_CUNEIFORM_READINGS = column(Output.CUNEIFORM)
            & ~pair(Input.ENGLISH, Output.CUNEIFORM)
            & ~pair(Input.BOOK_SUMERIAN, Output.CUNEIFORM);

    private SuggestionLanguages() { }

    public static long pair(Input input, Output output) {
        return 1L << (input.ordinal() * OUTPUTS.length + output.ordinal());
    }

    public static long row(Input input) {
        if (input == Input.BOOK_SUMERIAN) return pair(input, Output.CUNEIFORM);
        return ((1L << OUTPUTS.length) - 1) << (input.ordinal() * OUTPUTS.length);
    }

    public static long column(Output output) {
        long column = 0;
        for (Input input : INPUTS) column |= row(input) & pair(input, output);
        return column;
    }

    private static long supportedPairs() {
        long pairs = 0;
        for (Input input : INPUTS) pairs |= row(input);
        return pairs;
    }

    static boolean offers(long pairs, long disabled) {
        return pairs == 0 || (pairs & ~disabled) != 0;
    }

    static long infer(String trigger, String output) {
        for (int i = 0; i < trigger.length(); i++) {
            if (trigger.charAt(i) > 0x7f) return 0;
        }
        boolean nonAscii = false;
        boolean han = false;
        for (int i = 0; i < output.length();) {
            int cp = output.codePointAt(i);
            nonAscii |= cp > 0x7f;
            if ((cp >= 0x12000 && cp <= 0x1254f) || (cp >= 0x10380 && cp <= 0x1039f)) {
                return pair(Input.ENGLISH, Output.CUNEIFORM);
            }
            if (cp >= 0x13000 && cp <= 0x143ff) return pair(Input.ENGLISH, Output.EGYPTIAN);
            if (cp >= 0x10900 && cp <= 0x1091f) return pair(Input.ENGLISH, Output.PALEO_HEBREW);
            switch (Character.UnicodeScript.of(cp)) {
                case HAN:
                    han = true;
                    break;
                case HIRAGANA:
                case KATAKANA:
                    return pair(Input.ENGLISH, Output.KANJI);
                default:
                    break;
            }
            i += Character.charCount(cp);
        }
        if (han) return pair(Input.ENGLISH, Output.HANZI) | pair(Input.ENGLISH, Output.KANJI);
        return nonAscii ? pair(Input.ENGLISH, Output.OTHER) : 0;
    }

    static void validate(long pairs, long inferred) {
        if ((pairs & ~ALL_PAIRS) != 0) {
            throw new IllegalArgumentException("Unsupported input and output language pair.");
        }
        if (inferred == 0) {
            throw new IllegalArgumentException("Language pairs require an ASCII trigger and non-ASCII output.");
        }
    }

    static String format(long pairs) {
        StringJoiner result = new StringJoiner(",");
        for (Input input : INPUTS) {
            for (Output output : OUTPUTS) {
                if ((pairs & pair(input, output)) != 0) {
                    result.add(input.name().toLowerCase(Locale.ROOT) + ">" + output.name().toLowerCase(Locale.ROOT));
                }
            }
        }
        return result.toString();
    }

    static long parse(String text) {
        long pairs = 0;
        for (String value : text.toUpperCase(Locale.ROOT).split(",", -1)) {
            String[] parts = value.split(">", -1);
            try {
                if (parts.length == 2) {
                    pairs |= pair(Input.valueOf(parts[0]), Output.valueOf(parts[1]));
                    continue;
                }
            } catch (IllegalArgumentException ignored) { }
            throw new IllegalArgumentException("Unknown suggestion language pair: " + value);
        }
        return pairs;
    }
}
