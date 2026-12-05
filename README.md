# We Board: Learn the goddamn alphabet

An Android keyboard for typing characters and phrases by keyword or reading. Type `nan` for 男, `hi` or `nichi` for 日, `munus`, `girl`, or `woman` for 𒊩, or `sar` for 𒊬. Tap a suggestion to insert it. The chevron at the upper right opens the full scrolling grid.

Open **Try it** in We Board to enable and select the keyboard. Space keeps your text as typed by default. Turn on **Space selects exact matches** for conversion with Space. While typing, you can also tap the word at the left of the suggestion strip to keep it as typed. Switch between **Convert** and **ABC** in the toolbar.

We Board defaults to the Slate theme, a dedicated number row, and a 150 ms long-press delay. Hold a letter to type the symbol shown on it, or slide to choose an accent where available. Hold the comma for emoji. Swipe on the spacebar to move the cursor. Tap the globe to return to the previous keyboard, or hold it to open Android’s keyboard picker.

Use the keyboard icon at the top left to open tools. **Theme & layout** changes the keyboard’s appearance, and **Preferences** controls the number row, long-press delay, and typing shortcuts.

## Suggestion languages

In **Settings → Suggestion languages**, use **ASCII to Hanzi** and **ASCII to Kanji** to switch an entire output script on or off. The grid also lets you toggle individual pairs or tap a row or column label to toggle a group. A partially enabled group turns fully on when tapped.

English → Cuneiform and **A Taste of Cun readings** start enabled. Use **Other cuneiform readings** to enable additional romanized shortcuts, including `ren` → 𒈗. Existing suggestion settings are preserved when the app updates.

Proto-Sinaitic has no dedicated Unicode characters. The keyboard previews the early letterforms from *The Alphabet* and inserts the phone dictionary’s Egyptian mnemonic signs as Unicode text. Hold a candidate to see the text it inserts.

## Dictionary file

In **Dictionary**, choose **Export** to save an editable UTF-8 text file. To import, choose the file and use **Merge** to add new pairs or **Replace** to use the file as your dictionary.

```text
# weboard dictionary
water	水
water	𒀀	# Sumerian
horizontal one	𒀸
thanks	Thank you!
```

Use a tab between each keyword and its output. Repeat the keyword for additional candidates. A `#` after whitespace starts a note. Write `\#` for a literal hash and `\\` for a literal backslash. Legacy Glyphboard files also import, with their first space or tab separating a one-word keyword from its output.

The v2 header also supports language pairs. For example, `ren<TAB>人<TAB>#@pinyin>hanzi person` makes the mapping available through Mandarin Pinyin → Hanzi. A comma joins multiple pairs. Files with ordinary `#` notes and no language tags still import.

The bundled dictionary covers the local Heisig tables with Japanese Rōmaji for 3,030 RTK characters and Mandarin Pinyin for 3,035 RTH and 3,018 RSH characters. It also includes readings for Kangxi radicals and encoded teaching components with attested readings. Cuneiform vocabulary includes the 300 signs from *A Taste of Cun*, their book readings, and additional English sign meanings.

Existing installations with an unedited bundled dictionary receive the new vocabulary automatically. For an edited or replaced dictionary, **About → Add built-in words** merges it in. [Bundled dictionary](app/src/main/assets/dictionary.txt)

Dictionary storage and candidate ranking are local. The keyboard bundles fonts for cuneiform, Egyptian, and Paleo-Hebrew suggestions. Each receiving app controls how inserted text renders.

## Source and build

- `app/` contains the Android input method, keyboard views, dictionary editor, and file picker.
- `core/` contains the Java parser and candidate index.
- `words/` contains the curated mappings and cross-script readings. `make dictionary` refreshes the bundled file from these lists, the books, and Unicode radical names.

`scripts/build-heisig-readings.py` refreshes `words/heisig.tsv` from a Unihan archive, the three local character CSVs, and an optional component table. `make dictionary` uses the checked-in readings table.

Set `ANDROID_HOME` to an Android SDK with platform 35 and build tools 35.0.0. Use JDK 17.
On NixOS, the APK build uses `shell.nix` to supply these when `ANDROID_HOME` and
`ANDROID_SDK_ROOT` are unset and there is no `local.properties` file.
Device installs use `adb` from `PATH` by default.

```sh
make apk           # build/weboard-debug.apk
make install       # copy the APK into $PREFIX/share/the-we-board
make develop       # link the APK into the prefix for local builds
make uninstall     # remove the APK from the prefix
make install-latest # build the current checkout and install over ADB
make device-install # alias for the same device install
make core-test     # Java tests without the Android SDK
make test          # core and Android integration tests
make lint
```

The prefix defaults to `~/.global`. The APK builds with the bundled dictionary.
To regenerate that dictionary, use the sibling book checkouts or install
**A Taste of Cun** and **The Alphabet** into the same prefix. Alternatively,
set `CUN_SOURCE` to the directory containing the vocabulary JSON and
`ALPHABET_SOURCE` to the directory containing the alphabet chapters.
