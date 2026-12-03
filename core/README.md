# Dictionary core

This module has no Android or third-party dependencies. The keyboard, import
preview and dictionary editor use the same parser and candidate index.

## Text format

See the [dictionary file format](../README.md#dictionary-file). The parser accepts
an optional BOM and Unix or Windows line endings. It preserves interior
whitespace in an output and trims surrounding whitespace. Identical
keyword/output pairs keep the first annotation and file position. Invalid rows
produce a diagnostic with a line number.

`DictionaryParser.parse(Reader)` propagates `IOException` and leaves reader
ownership with its caller. `parse(String)` has no checked exceptions.

## Matching

`CandidateEngine.lookup(query, prefixMatching, caseSensitive, usage)` returns an
immutable list of all matching candidates, with no three/six-result limit. Exact
readings appear before prefix completions. Within a tier, usage counts sort
descending, then original file order breaks ties. The same output appears only
once in the result, using its best-ranked matching reading and annotation.

Readings are normalized to NFC. Case-insensitive matching also uses
`Locale.ROOT` lowercasing. Candidates retain the original output text.
The engine uses two sorted indexes to find matching readings. A null or empty
usage map retains file order.

`Entry.identity()` and `Candidate.identity()` give the same collision-free stable
key for a reading/output pair. The key has no NUL separator and can be stored in
Android preferences. Comments are not part of the identity.

## Tests

```sh
./scripts/test-core.sh
./gradlew :core:coreTest
```

The standalone script requires Java 17 or newer but no Android SDK, Gradle,
network access or downloaded testing framework. It compiles into a temporary
directory and removes those classes when done.
