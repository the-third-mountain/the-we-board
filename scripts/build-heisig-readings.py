#!/usr/bin/env python3
"""Build the bundled readings TSV from local character lists and Unicode Unihan."""

import argparse
import csv
from pathlib import Path
import re
import unicodedata
from zipfile import ZipFile

from book_inputs import book_input


DESTINATION = Path(__file__).resolve().parents[1] / "words/heisig.tsv"
TONES = {"\u0304": "1", "\u0301": "2", "\u030c": "3", "\u0300": "4"}
KANA = (
    "あいうえおかきくけこさしすせそたちつてとなにぬねのはひふへほ"
    "まみむめもやゆよらりるれろわゐゑをんがぎぐげござじずぜぞ"
    "だぢづでどばびぶべぼぱぴぷぺぽゔ"
)
SYLLABLES = dict(zip(
    KANA,
    ("a i u e o ka ki ku ke ko sa shi su se so ta chi tsu te to na ni nu ne no "
     "ha hi fu he ho ma mi mu me mo ya yu yo ra ri ru re ro wa wi we wo n "
     "ga gi gu ge go za ji zu ze zo da ji zu de do ba bi bu be bo pa pi pu pe po vu").split(),
    strict=True,
))
SMALL_VOWELS = dict(zip("ぁぃぅぇぉ", "aiueo", strict=True))
SMALL_Y = dict(zip("ゃゅょ", "auo", strict=True))


def is_ideograph(glyph):
    return len(glyph) == 1 and unicodedata.name(glyph, "").startswith(
        ("CJK UNIFIED IDEOGRAPH", "CJK COMPATIBILITY IDEOGRAPH")
    )


def course_glyphs(path):
    with path.open(encoding="utf-8-sig", newline="") as source:
        for number, row in enumerate(csv.reader(source), 1):
            if len(row) < 2 or not is_ideograph(row[1]):
                raise ValueError(f"{path}:{number}: expected an ideograph in the second column")
            yield row[1]


def primitive_glyphs(path, shapes):
    for codepoint in range(0x2F00, 0x2FD6):
        yield unicodedata.normalize("NFKC", chr(codepoint))
    for line in (DESTINATION.parent / "han.tsv").read_text(encoding="utf-8").splitlines():
        if line and not line.startswith("#"):
            fields = line.split("\t")
            if not any(fields[2:]) and is_ideograph(fields[0]):
                yield fields[0]
    if path is not None:
        # The atlas sometimes draws a Radical Supplement symbol for an encoded component.
        aliases = {}
        for line in shapes.read_text(encoding="utf-8").splitlines():
            if line and not line.startswith("#"):
                glyph, shape, *_ = line.split("\t")
                if shape.startswith("=") and is_ideograph(shape[1:]):
                    aliases[glyph] = shape[1:]
        with path.open(encoding="utf-8-sig", newline="") as source:
            for row in csv.DictReader(source, delimiter="\t"):
                for character in row["glyphs"]:
                    glyph = unicodedata.normalize("NFKC", character)
                    glyph = aliases.get(glyph, glyph) if not is_ideograph(glyph) else glyph
                    if is_ideograph(glyph):
                        yield glyph


def unihan_properties(path, glyphs):
    with ZipFile(path) as archive:
        text = archive.read("Unihan_Readings.txt").decode("utf-8")
    version = re.search(r"^# Unicode Version ([\d.]+)$", text, re.M)[1]
    fields = {"kMandarin", "kHanyuPinyin", "kJapanese", "kJapaneseOn", "kJapaneseKun"}
    data = {}
    for line in text.splitlines():
        if not line or line.startswith("#"):
            continue
        scalar, field, value = line.split("\t")
        glyph = chr(int(scalar[2:], 16))
        if field in fields and glyph in glyphs:
            data.setdefault(glyph, {})[field] = value
    return version, data


def numbered_pinyin(reading):
    letters = []
    tone = ""
    for character in unicodedata.normalize("NFD", reading):
        if character in TONES:
            tone = TONES[character]
        elif character == "\u0308" and letters and letters[-1] == "u":
            letters[-1] = "v"
        elif "a" <= character <= "z":
            letters.append(character)
        else:
            return ""
    return "".join(letters) + tone if letters else ""


def pinyin(properties):
    readings = properties.get("kMandarin", "").split()
    if not readings:
        for location in properties.get("kHanyuPinyin", "").split():
            readings.extend(location.partition(":")[2].split(","))
    return tuple(dict.fromkeys(filter(None, map(numbered_pinyin, readings))))


def hiragana(reading):
    return "".join(chr(ord(character) - 0x60) if "ァ" <= character <= "ヶ" else character
                   for character in unicodedata.normalize("NFC", reading))


def romaji(reading):
    kana = hiragana(reading)
    result = []
    geminate = False
    position = 0
    while position < len(kana):
        character = kana[position]
        position += 1
        if character == "っ":
            geminate = True
            continue
        if character == "ー" and result and result[-1][-1] in "aiueo":
            result.append(result[-1][-1])
            continue
        syllable = SYLLABLES.get(character)
        if not syllable:
            return ""
        following = kana[position:position + 1]
        if following in SMALL_Y and syllable.endswith("i"):
            cluster = syllable[:-1]
            glide = "" if cluster in {"sh", "ch", "j"} else "y"
            syllable = cluster + glide + SMALL_Y[following]
            position += 1
        elif following in SMALL_VOWELS:
            syllable = syllable[:-1] + SMALL_VOWELS[following]
            position += 1
        if geminate:
            if syllable[0] not in "aiueon":
                syllable = ("t" if syllable.startswith("ch") else syllable[0]) + syllable
            geminate = False
        result.append(syllable)
    return "" if geminate else "".join(result)


def japanese(properties):
    readings = [
        *(romaji(kana) for kana in properties.get("kJapanese", "").split()),
        *properties.get("kJapaneseOn", "").lower().split(),
        *properties.get("kJapaneseKun", "").lower().split(),
    ]
    return tuple(dict.fromkeys(reading for reading in readings if re.fullmatch("[a-z]+", reading)))


def generate(args):
    rtk = dict.fromkeys(course_glyphs(args.rtk))
    rth = dict.fromkeys(course_glyphs(args.rth))
    rsh = dict.fromkeys(course_glyphs(args.rsh))
    hanzi = rth.keys() | rsh.keys()
    primitives = dict.fromkeys(primitive_glyphs(args.primitives, args.shapes))
    glyphs = rtk | rth | rsh | primitives
    version, properties = unihan_properties(args.unihan, glyphs)
    lines = [
        "# Heisig character readings and encoded study components",
        f"# Derived from Unicode Unihan {version}. See THIRD_PARTY_NOTICES.md.",
        "# Glyph\tPinyin alternatives (tone numbers where specified)\tRōmaji alternatives",
    ]
    coverage = [0, 0, 0]
    unread_primitives = []
    for glyph in glyphs:
        readings = properties.get(glyph, {})
        mandarin = pinyin(readings) if glyph in hanzi or glyph in primitives else ()
        romaji_readings = japanese(readings) if glyph in rtk or glyph in primitives else ()
        coverage[0] += int(glyph in rtk and bool(romaji_readings))
        coverage[1] += int(glyph in rth and bool(mandarin))
        coverage[2] += int(glyph in rsh and bool(mandarin))
        if mandarin or romaji_readings:
            lines.append(f"{glyph}\t{' '.join(mandarin)}\t{' '.join(romaji_readings)}".rstrip("\t"))
        elif glyph in primitives:
            unread_primitives.append(glyph)
    totals = [len(rtk), len(rth), len(rsh)]
    counts = ", ".join(f"{name} {count}/{total}"
                       for name, count, total in zip(("RTK", "RTH", "RSH"), coverage, totals, strict=True))
    if coverage != totals:
        raise ValueError(f"Missing readings from Unihan {version}: {counts}")
    print(f"{counts}; {len(lines) - 3} unique glyphs with readings")
    if unread_primitives:
        print(f"{len(unread_primitives)} standalone components have no attested Unihan reading: "
              f"{''.join(unread_primitives)}")
    return "\n".join(lines) + "\n"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--unihan", type=Path, required=True, help="Unicode Unihan.zip")
    parser.add_argument("--rtk", type=Path, required=True, help="RTK character CSV")
    parser.add_argument("--rth", type=Path, required=True, help="RTH character CSV")
    parser.add_argument("--rsh", type=Path, required=True, help="RSH character CSV")
    parser.add_argument("--primitives", type=Path, help="optional local primitive atlas TSV")
    parser.add_argument("--shapes", type=Path, default=book_input("the-radicals", "assembly/shapes.tsv"),
                        help="The Radicals shape table for aliasing primitive atlas symbols")
    parser.add_argument("--output", type=Path, default=DESTINATION)
    parser.add_argument("--check", action="store_true", help="compare with the generated TSV")
    args = parser.parse_args()
    result = generate(args)
    if args.check:
        if args.output.read_text(encoding="utf-8") != result:
            parser.exit(1, f"{args.output} is out of date.\n")
    else:
        args.output.write_text(result, encoding="utf-8")


if __name__ == "__main__":
    main()
