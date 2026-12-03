package org.weboard.core;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.ToIntFunction;

/**
 * Immutable prefix index. Lookup costs O(log(readings) + matching rows), followed
 * by ranking. There is no three/six-candidate limit and no silent result cap.
 */
public final class CandidateEngine {
    private static final long PROTO_SINAITIC = SuggestionLanguages.column(SuggestionLanguages.Output.PROTO_SINAITIC);
    private final NavigableMap<String, List<IndexedEntry>> sensitive = new TreeMap<>();
    private final NavigableMap<String, List<IndexedEntry>> insensitive = new TreeMap<>();

    public CandidateEngine(List<Entry> entries) {
        Objects.requireNonNull(entries, "entries");
        int order = 0;
        for (Entry entry : entries) {
            IndexedEntry indexed = new IndexedEntry(Objects.requireNonNull(entry), order++);
            add(sensitive, normalize(entry.trigger, true), indexed);
            add(insensitive, normalize(entry.trigger, false), indexed);
        }
    }

    public boolean hasPrefix(String query, boolean caseSensitive) {
        return hasPrefix(query, caseSensitive, 0);
    }

    public boolean hasPrefix(String query, boolean caseSensitive, long disabledPairs) {
        String needle = normalize(query, caseSensitive);
        NavigableMap<String, List<IndexedEntry>> index = caseSensitive ? sensitive : insensitive;
        if (disabledPairs == 0) {
            String first = index.ceilingKey(needle);
            return first != null && first.startsWith(needle);
        }
        for (var group : index.tailMap(needle, true).entrySet()) {
            if (!group.getKey().startsWith(needle)) break;
            for (IndexedEntry entry : group.getValue()) {
                if (SuggestionLanguages.offers(entry.entry.languagePairs, disabledPairs)) return true;
            }
        }
        return false;
    }

    /** Returns the first exact match in lookup order, or null if there is none. */
    public Candidate bestExact(String query, boolean caseSensitive, ToIntFunction<String> usage) {
        return bestExact(query, caseSensitive, usage, 0);
    }

    public Candidate bestExact(String query, boolean caseSensitive, ToIntFunction<String> usage, long disabledPairs) {
        if (query == null || query.isEmpty()) return null;
        NavigableMap<String, List<IndexedEntry>> index = caseSensitive ? sensitive : insensitive;
        List<IndexedEntry> matches = index.get(normalize(query, caseSensitive));
        if (matches == null) return null;
        IndexedEntry best = null;
        int bestCount = -1;
        for (IndexedEntry match : matches) {
            if (!SuggestionLanguages.offers(match.entry.languagePairs, disabledPairs)) continue;
            int count = usage == null ? 0 : Math.max(0, usage.applyAsInt(match.identity));
            if (count > bestCount) {
                best = match;
                bestCount = count;
            }
            if (usage == null) break;
        }
        return best == null ? null : candidate(best.entry, true, disabledPairs);
    }

    /**
     * Exact readings precede completions. Within each tier, learned counts rank
     * candidates; ties retain original file order. The same output appears once,
     * with its highest-ranked reading and annotation. Caller inputs are untouched.
     */
    public List<Candidate> lookup(String query, boolean prefixMatching,
                                  boolean caseSensitive, Map<String, Integer> usage) {
        return lookup(query, prefixMatching, caseSensitive, usage, 0);
    }

    public List<Candidate> lookup(String query, boolean prefixMatching,
                                  boolean caseSensitive, Map<String, Integer> usage, long disabledPairs) {
        if (query == null || query.isEmpty()) return Collections.emptyList();
        String needle = normalize(query, caseSensitive);
        NavigableMap<String, List<IndexedEntry>> index = caseSensitive ? sensitive : insensitive;
        List<RankedEntry> matches = new ArrayList<>();
        if (prefixMatching) {
            for (Map.Entry<String, List<IndexedEntry>> group : index.tailMap(needle, true).entrySet()) {
                if (!group.getKey().startsWith(needle)) break;
                append(matches, group.getValue(), group.getKey().equals(needle), usage, disabledPairs);
            }
        } else {
            List<IndexedEntry> exact = index.get(needle);
            if (exact != null) append(matches, exact, true, usage, disabledPairs);
        }
        matches.sort(Comparator.comparing((RankedEntry entry) -> !entry.exact)
                .thenComparing(Comparator.comparingInt((RankedEntry entry) -> entry.count).reversed())
                .thenComparingInt(entry -> entry.indexed.order));
        Map<String, Candidate> uniqueOutputs = new LinkedHashMap<>();
        for (RankedEntry ranked : matches) {
            Entry entry = ranked.indexed.entry;
            if (!uniqueOutputs.containsKey(entry.output)) {
                uniqueOutputs.put(entry.output, candidate(entry, ranked.exact, disabledPairs));
            }
        }
        return Collections.unmodifiableList(new ArrayList<>(uniqueOutputs.values()));
    }

    private static Candidate candidate(Entry entry, boolean exact, long disabledPairs) {
        boolean protoSinaitic = (entry.languagePairs & ~disabledPairs & PROTO_SINAITIC) != 0;
        return new Candidate(entry.trigger, entry.output, entry.comment, exact, protoSinaitic);
    }

    private static void add(NavigableMap<String, List<IndexedEntry>> index, String key, IndexedEntry entry) {
        List<IndexedEntry> group = index.get(key);
        if (group == null) {
            group = new ArrayList<>();
            index.put(key, group);
        }
        group.add(entry);
    }

    private static String normalize(String value, boolean caseSensitive) {
        String normalized = Normalizer.normalize(value, Normalizer.Form.NFC);
        return caseSensitive ? normalized
                : Normalizer.normalize(normalized.toLowerCase(Locale.ROOT), Normalizer.Form.NFC);
    }

    private static void append(List<RankedEntry> target, List<IndexedEntry> source,
                               boolean exact, Map<String, Integer> usage, long disabledPairs) {
        for (IndexedEntry entry : source) {
            if (!SuggestionLanguages.offers(entry.entry.languagePairs, disabledPairs)) continue;
            Integer count = usage == null ? null : usage.get(entry.identity);
            target.add(new RankedEntry(entry, exact, count == null ? 0 : Math.max(0, count)));
        }
    }

    private static final class IndexedEntry {
        final Entry entry;
        final int order;
        final String identity;

        IndexedEntry(Entry entry, int order) {
            this.entry = entry;
            this.order = order;
            identity = entry.identity();
        }
    }

    private static final class RankedEntry {
        final IndexedEntry indexed;
        final boolean exact;
        final int count;
        RankedEntry(IndexedEntry indexed, boolean exact, int count) {
            this.indexed = indexed; this.exact = exact; this.count = count;
        }
    }
}
