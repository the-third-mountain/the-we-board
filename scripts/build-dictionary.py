#!/usr/bin/env python3
"""Refresh the bundled dictionary from the curated word lists and local books."""

import argparse
import json
from pathlib import Path
import re
import unicodedata

from book_inputs import book_input


APP = Path(__file__).resolve().parents[1]
DESTINATION = APP / "app/src/main/assets/dictionary.txt"
ROMANIZATION = str.maketrans({"š": "sh", "ŋ": "ng", "ĝ": "ng"})
# The phone's "proto" sequence, in the same teaching order as the family table.
PROTO_MNEMONICS = "𓃾𓉐𓌙𓉿𓀠𓌉𓏭𓉗𓄤𓂝𓂧𓍢𓈖𓆓𓊽𓁹𓂋𓇉𓎗𓁶𓌔𓏴"
FAMILY_ALIASES = (
    "a alef", "b bet", "g", "d dalet", "h heh", "w vav", "z", "hh het chet", "tt tet",
    "y yud", "k kaf", "l", "m", "n", "ss samech", "ayin", "p", "ts tsadi tsade",
    "q qof", "r", "sh", "t tav",
)
EGYPTIAN_ASCII = {
    "ꜣ": "a aleph", "ꜥ": "aa ayin", "j": "j i", "ḥ": "hh", "ḫ": "kh", "ẖ": "xh",
    "š": "sh", "ṯ": "tj", "ḏ": "dj",
}


def word_rows(file, columns):
    for line in (APP / "words" / file).read_text(encoding="utf-8").splitlines():
        if line and not line.startswith("#"):
            fields = line.split("\t")
            if len(fields) > columns:
                raise ValueError(f"Unexpected extra fields in {file}: {line}")
            yield fields + [""] * (columns - len(fields))


def sumerian(cun):
    files = sorted(cun.glob("sumerian-heisig-*.json"))
    if not files:
        raise FileNotFoundError(f"No Sumerian vocabulary in {cun}")
    entries = []
    for path in files:
        entries.extend(json.loads(path.read_text(encoding="utf-8"))["entries"])
    for entry in entries:
        keyword = entry["keyword"].lower()
        glyph = entry["glyph"]
        reading = entry["selected_reading"]
        note = f"Sumerian {entry['order']} · {keyword} · {reading}"
        yield keyword, glyph, note, ("english>cuneiform",)
        if "(" in keyword:
            yield keyword.replace("(", "").replace(")", ""), glyph, note, ("english>cuneiform",)
        readings = re.sub(r"\s*\(also written (.*?)\)", r" / \1", reading)
        for alias in readings.lower().split(" / "):
            romanized = unicodedata.normalize("NFKD", alias.translate(ROMANIZATION))
            romanized = "".join(c for c in romanized if c.isascii()).replace("(", "").replace(")", "")
            plain = re.sub(r"(?<=[a-z])[0-9]+", "", romanized)
            qualified = f"cun {romanized}" if len(romanized) == 1 else ""
            for trigger in dict.fromkeys((alias, romanized, plain, qualified)):
                if trigger:
                    pairs = ("book_sumerian>cuneiform",) if trigger.isascii() else ()
                    yield trigger, glyph, note, pairs


def cuneiform_english():
    for glyph, keywords, context in word_rows("cuneiform-english.tsv", 3):
        for keyword in keywords.split("|"):
            yield keyword, glyph, f"Cuneiform · {context}", ("english>cuneiform",)


def alphabets(alphabet):
    family_table = (alphabet / "13-family-table.tex").read_text(encoding="utf-8")
    families = re.findall(
        r"\\shortstack\[l\]\{([A-Z]+)\\\\\\footnotesize ([A-Z -]+)\}([^\n]+)", family_table
    )
    if not len(families) == len(PROTO_MNEMONICS) == len(FAMILY_ALIASES):
        raise ValueError("The alphabet family table must match the 22 Proto-Sinaitic mnemonics")
    paleo = []
    for (name, picture, row), mnemonic, aliases in zip(families, PROTO_MNEMONICS, FAMILY_ALIASES, strict=True):
        for label, command, input_, output in (
            ("Paleo-Hebrew", "paleo", "paleo_hebrew", "paleo_hebrew"),
            ("Aramaic", "aramaic", "paleo_hebrew", "other"),
            ("Hebrew", "hebrew", "paleo_hebrew", "other"),
        ):
            glyph = re.search(r"\\" + command + r"\{([^}]+)\}", row)[1].strip()
            note = f"{label} · {name.title()} · {picture.lower()}"
            yield name.lower(), glyph, note, (f"{input_}>{output}",)
            yield picture.lower(), glyph, note, (f"english>{output}",)
            if command == "paleo":
                paleo.append(glyph)
                for alias in aliases.split():
                    yield alias, glyph, note, ("paleo_hebrew>paleo_hebrew",)
        note = f"Proto-Sinaitic · {name.title()} · Egyptian mnemonic for {picture.lower()}"
        for alias in (name.lower(), *aliases.split()):
            yield alias, mnemonic, note, ("proto_sinaitic>proto_sinaitic",)
        yield picture.lower(), mnemonic, note, ("english>proto_sinaitic",)
    for trigger in ("proto", "proto alphabet", "proto-sinaitic", "proto sinaitic"):
        yield trigger, PROTO_MNEMONICS, "Proto-Sinaitic · 22 Egyptian mnemonics", ("english>proto_sinaitic",)
    for trigger in ("paleo", "paleo alphabet", "paleo-hebrew", "paleo hebrew"):
        yield trigger, "".join(paleo), "Paleo-Hebrew alphabet", ("english>paleo_hebrew",)

    for chapter, label in (
        ("08-aramaic", "Aramaic"),
        ("09-hebrew", "Hebrew"),
        ("10-greek", "Greek"),
        ("12-cyrillic", "Cyrillic"),
    ):
        source = (alphabet / f"{chapter}.tex").read_text(encoding="utf-8")
        letters = re.findall(r"\\begin\{letter\}\{\d+ · ([^}]+)\}(.*?)\\end\{letter\}", source, re.S)
        if not letters:
            raise ValueError(f"No letter names found in {chapter}")
        for name, block in letters:
            glyphs = re.search(r"\\signtext\{34\}\{(?:\\(?:hebrew|aramaic)\{)?([^}]+)\}", block)[1].split()
            for alias in name.lower().split(" / "):
                # Qualify single Latin letters so typing them still behaves normally.
                trigger = f"{label.lower()} {alias}" if len(alias) == 1 else alias
                for glyph in glyphs:
                    pairs = ("paleo_hebrew>other",) if label in ("Hebrew", "Aramaic") else ("english>other",)
                    yield trigger, glyph, f"{label} · {name}", pairs if trigger.isascii() else ()


def egyptian(alphabet):
    for glyph, description, keywords, readings in word_rows("egyptian.tsv", 4):
        ids = " ".join(gardiner_id(sign).upper() for sign in glyph)
        note = f"Egyptian · {ids} · {description}"
        for keyword in keywords.split("|"):
            yield keyword, glyph, note, ("english>egyptian",)
        for reading in [*readings.split("|"), *(ids.lower().split() if len(glyph) == 1 else ())]:
            if reading:
                yield reading, glyph, note, ("egyptian>egyptian",)

    chapter = (alphabet / "03-modern-world.tex").read_text(encoding="utf-8")
    core = re.findall(r"\\begin\{letter\}\{\d+ · ([^·]+)· ([^}]+)\}.*?\\egypt\{([^}]+)\}",
                      chapter, re.S)
    if len(core) != 24:
        raise ValueError("Expected 24 Egyptian uniliterals in The Alphabet")
    for reading, picture, glyph in core:
        reading = reading.strip()
        note = f"Egyptian · {gardiner_id(glyph).upper()} · {picture.lower()} · {reading}"
        yield picture.lower(), glyph, note, ("english>egyptian",)
        for trigger in EGYPTIAN_ASCII.get(reading, reading).split() + [gardiner_id(glyph)]:
            yield trigger, glyph, note, ("egyptian>egyptian",)


def gardiner_id(glyph):
    code = unicodedata.name(glyph).removeprefix("EGYPTIAN HIEROGLYPH ")
    return re.sub(r"^([A-Z]+)0+", r"\1", code).lower()


def pinyin_spellings(reading):
    yield re.sub(r"[1-5]", "", reading)
    yield reading
    syllables = re.findall(r"[a-z]+[1-5]", reading)
    if len(syllables) > 1:
        yield " ".join(syllable[:-1] for syllable in syllables)
        yield " ".join(syllables)


def han():
    characters = list(word_rows("han.tsv", 4))
    for glyph, keywords, pinyin, romaji in characters:
        destinations = ("hanzi", "kanji")
        if pinyin and not romaji:
            destinations = ("hanzi",)
        if romaji and not pinyin:
            destinations = ("kanji",)
        note = " / ".join(output.title() for output in destinations) + " · " + keywords.split("|")[0]
        for keyword in keywords.split("|"):
            yield keyword, glyph, note, tuple(f"english>{output}" for output in destinations)
        for spelling in pinyin.split():
            for trigger in pinyin_spellings(spelling):
                yield trigger, glyph, f"Pinyin {spelling} · {keywords.split('|')[0]}", ("pinyin>hanzi",)
        for trigger in romaji.split():
            yield trigger, glyph, f"Rōmaji {trigger} · {keywords.split('|')[0]}", ("romaji>kanji",)

    for keyword, chinese, japanese in (
        ("air", "qi qi4", "ki"), ("black", "hei hei1", "kuro"),
        ("dragon", "long long2", "ryuu"), ("picture", "tu tu2", "zu"),
        ("edge", "bian bian1", "hen"), ("read", "du du2", "yomu"),
        ("music", "yue yue4", "gaku"),
    ):
        for glyph, keywords, pinyin, romaji in characters:
            if keyword not in keywords.split("|"):
                continue
            if romaji and not pinyin:
                for trigger in chinese.split():
                    yield trigger, glyph, f"Kanji form · {keyword}", ("pinyin>kanji",)
            if pinyin and not romaji:
                for trigger in japanese.split():
                    yield trigger, glyph, f"Hanzi form · {keyword}", ("romaji>hanzi",)


def han_radicals():
    for number in range(1, 215):
        radical = chr(0x2EFF + number)
        keyword = unicodedata.name(radical).removeprefix("KANGXI RADICAL ").lower()
        yield keyword, unicodedata.normalize("NFKC", radical), f"Han radical {number}", ("english>hanzi", "english>kanji")


def pinyin_completions():
    for reading, glyphs in word_rows("pinyin.tsv", 2):
        for trigger in pinyin_spellings(reading):
            for glyph in glyphs:
                yield trigger, glyph, f"Pinyin {reading}", ("pinyin>hanzi",)


def heisig_readings():
    for glyph, pinyin, romaji in word_rows("heisig.tsv", 3):
        for reading in pinyin.split():
            for trigger in pinyin_spellings(reading):
                yield trigger, glyph, f"Pinyin {reading}", ("pinyin>hanzi",)
        for reading in romaji.split():
            yield reading, glyph, f"Rōmaji {reading}", ("romaji>kanji",)


def build(cun, alphabet):
    entries = {}

    def add(group, keyword, glyph, note, pairs):
        key = keyword, glyph
        if key in entries:
            previous = entries[key]
            if not previous[1]:
                previous[1] = note
            previous[2].update(pairs)
        else:
            entries[key] = [group, note, set(pairs)]

    for keyword, glyph, annotation in word_rows("local.txt", 3):
        tags, note = "", annotation.removeprefix("# ")
        if annotation.startswith("#@"):
            tags, _, note = annotation[2:].partition(" ")
        add("Original and project mappings", keyword, glyph, note, tags.split(",") if tags else ())
    add("Cross-script favorites", "ren", "人", "Pinyin rén · person", ("pinyin>hanzi",))
    add("Cross-script favorites", "ren", "𒈗", "Lugal · Sumerian king · project shortcut", ("pinyin>cuneiform",))

    for title, rows in (
        ("Remembering Sumerian · keywords and readings", sumerian(cun)),
        ("Cuneiform · English sign meanings", cuneiform_english()),
        ("The Alphabet · letter names and family pictures", alphabets(alphabet)),
        ("Egyptian · everyday shortcuts and readings", egyptian(alphabet)),
        ("Hanzi and Kanji · common components and readings", han()),
        ("Kangxi radicals · English keywords", han_radicals()),
        ("Mandarin · everyday syllable completions", pinyin_completions()),
        ("Heisig character inventories · Pinyin and Rōmaji", heisig_readings()),
    ):
        for keyword, glyph, note, pairs in rows:
            add(title, keyword, glyph, note, pairs)

    english = {}
    for (keyword, glyph), (_, note, pairs) in entries.items():
        outputs = [pair.split(">")[1] for pair in sorted(pairs) if pair.startswith("english>")]
        if outputs:
            english.setdefault(keyword, []).append((glyph, note, outputs))
    input_languages = ("pinyin", "romaji", "sumerian", "egyptian", "proto_sinaitic", "paleo_hebrew")
    for keyword, *spellings in word_rows("bridges.tsv", 7):
        for input_, readings in zip(input_languages, spellings, strict=True):
            for trigger in readings.split():
                for glyph, note, outputs in english[keyword]:
                    pairs = tuple(f"{input_}>{output}" for output in outputs
                                  if input_ not in ("pinyin", "romaji") or output not in ("hanzi", "kanji"))
                    if pairs:
                        add("Cross-script readings and letter families", trigger, glyph, note, pairs)

    lines = ["# weboard dictionary v2"]
    last_group = None
    for (keyword, glyph), (group, note, pairs) in entries.items():
        if group != last_group:
            lines.extend(("", "# " + group))
            last_group = group
        if pairs:
            lines.append(f"{keyword}\t{glyph}\t#@{','.join(sorted(pairs))} {note}".rstrip())
        else:
            lines.append(f"{keyword}\t{glyph}" + (f"\t# {note}" if note else ""))
    return "\n".join(lines) + "\n"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true", help="compare with the bundled copy")
    parser.add_argument("--cun-source", type=Path, default=book_input("a-taste-of-cun", "src"),
                        help="directory holding the Sumerian vocabulary JSON files")
    parser.add_argument("--alphabet-source", type=Path, default=book_input("the-alphabet", "chapters"),
                        help="directory holding The Alphabet chapters")
    args = parser.parse_args()
    text = build(args.cun_source, args.alphabet_source)
    if args.check:
        if DESTINATION.read_text(encoding="utf-8") != text:
            parser.exit(1, "The bundled dictionary is out of date. Run make dictionary.\n")
    else:
        DESTINATION.write_text(text, encoding="utf-8")


if __name__ == "__main__":
    main()
