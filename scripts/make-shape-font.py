#!/usr/bin/env python3
"""Make the font shape-rules.ttf of ScriptShaperTest and the texts it is tested with (ADR-0607).

The glyphs are squares. The rules are those real fonts seldom use together: marks on the letters of a ligature that a
lookup skips or not, letters replaced by several glyphs under a mark, sequences whose length changes while they are
applied, letters joined end to start in both directions, values of every kind. HarfBuzz gives the expected glyphs and
places of random texts, the same at each run.

Needs fontTools and uharfbuzz (pip). Usage:
  python3 scripts/make-shape-font.py <font.ttf> <texts.txt> [texts per script, 180 by default]
The texts take the place of the two parts "shape-rules" at the end of shaping.txt.
"""

import random
import sys

from fontTools.feaLib.builder import addOpenTypeFeaturesFromString
from fontTools.fontBuilder import FontBuilder
from fontTools.pens.ttGlyphPen import TTGlyphPen
import uharfbuzz

ARABIC = {"beh": 0x628, "teh": 0x62A, "lam": 0x644, "alef": 0x627, "dal": 0x62F, "reh": 0x631, "waw": 0x648,
          "seen": 0x633, "ain": 0x639, "jeem": 0x62C}
ARABIC_MARKS = {"fatha": 0x64E, "kasra": 0x650, "damma": 0x64F, "shadda": 0x651, "sukun": 0x652, "fathatan": 0x64B}
HINDI = {"ka": 0x915, "kha": 0x916, "ga": 0x917, "ja": 0x91C, "ta": 0x924, "na": 0x928}
HINDI_MARKS = {"anus": 0x902, "candra": 0x901, "udatta": 0x951, "anudatta": 0x952}
CODES = {**ARABIC, **ARABIC_MARKS, **HINDI, **HINDI_MARKS}
LIGATURES = ["lam_alef", "beh3", "ga_ja"]
OTHERS = ["lam_alef", "beh3", "dal_b", "dal_c", "reh_b", "fatha_kasra", "fatha_damma", "shadda_x", "seen_alt", "ain_b",
          "ain_c", "ka_b", "ga_ja", "ta_b"]
NAMES = [".notdef", *ARABIC, *ARABIC_MARKS, *HINDI, *HINDI_MARKS, *OTHERS]
MARKS = [*ARABIC_MARKS, *HINDI_MARKS, "fatha_kasra", "fatha_damma", "shadda_x"]
LOW = ["kasra", "fatha_kasra", "anudatta"]
BASES = [name for name in NAMES[1:] if name not in MARKS and name not in LIGATURES]
# Letters without a place for a mark, and a mark that no mark goes on
NO_MARK = ["waw", "dal_c", "kha", "reh_b"]
NO_MARK_ON_MARK = ["fathatan"]
DATE = 3_880_000_000

ARABIC_PARTS = ["lam alef", "lam fatha alef kasra", "lam fatha alef damma", "lam kasra alef fatha damma",
                "beh beh beh", "beh fatha beh damma beh kasra", "jeem beh teh waw", "reh beh beh waw",
                "seen teh waw alef", "jeem waw waw alef", "dal fatha", "ain kasra", "seen teh seen waw", "teh teh teh",
                "reh teh reh", "alef dal", "alef reh", "shadda damma"]
HINDI_PARTS = ["ga ja anus", "ta na ta", "ta ja ta", "ka candra", "kha ta ja"]

SUBSTITUTIONS = """
lookup one_two { sub dal by dal_b dal_c; sub ain by ain_b fatha ain_c; } one_two;
lookup one_three { sub beh by beh beh teh; } one_three;
lookup one_mark { lookupflag 0; sub shadda by shadda_x sukun; } one_mark;
lookup two_one { sub teh waw by seen_alt; sub seen teh by reh_b; } two_one;
lookup gone { sub waw by NULL; } gone;
feature ccmp {
  lookup one_two; lookup one_mark;
  script deva; lookup split { sub ka by ka ka_b; } split;
  script dev2; lookup split;
} ccmp;
feature rlig { lookupflag IgnoreMarks; sub lam alef by lam_alef; sub beh beh beh by beh3; } rlig;
feature calt {
  lookup around {
    lookupflag IgnoreMarks;
    sub jeem' beh' lookup one_three teh' lookup two_one waw';
    sub reh' beh' lookup one_three beh' waw' lookup gone;
    sub seen' teh' lookup two_one waw' lookup gone alef';
    sub jeem' waw' lookup gone waw' lookup gone alef';
  } around;
  lookup back { rsub [jeem ain_c waw] seen' [alef teh] by seen_alt; } back;
  lookup choice { sub sukun from [fathatan sukun]; } choice;
} calt;
feature liga {
  lookup unseen { lookupflag IgnoreLigatures; sub fatha kasra by fatha_kasra; } unseen;
  lookup seen { lookupflag 0; sub fatha damma by fatha_damma; sub damma fatha by fatha_damma; } seen;
} liga;
feature blws {
  script deva; lookup joined { sub ga ja by ga_ja; } joined;
  script dev2; lookup joined;
} blws;
"""

POSITIONS = """
feature curs {
  lookup right {
    lookupflag RightToLeft IgnoreMarks;
    pos cursive seen <anchor 380 40> <anchor 15 -25>; pos cursive teh <anchor 370 70> <anchor 10 35>;
    pos cursive waw <anchor 360 -20> <anchor NULL>; pos cursive jeem <anchor NULL> <anchor 5 12>;
    pos cursive lam_alef <anchor 350 21> <anchor 9 -14>;
  } right;
  lookup left {
    lookupflag IgnoreMarks;
    pos cursive reh <anchor 390 33> <anchor 12 81>; pos cursive teh <anchor 377 -11> <anchor 21 8>;
    pos cursive dal_c <anchor 300 5> <anchor 7 90>;
  } left;
  script deva;
  lookup hindi_left {
    lookupflag 0;
    pos cursive ta <anchor 11 30> <anchor 405 60>; pos cursive na <anchor 14 -20> <anchor 390 10>;
    pos cursive kha <anchor 9 7> <anchor 377 -40>;
  } hindi_left;
  lookup hindi_right {
    lookupflag RightToLeft;
    pos cursive ta <anchor 21 3> <anchor 400 16>; pos cursive ja <anchor 24 -2> <anchor 380 77>;
  } hindi_right;
  script dev2; lookup hindi_left; lookup hindi_right;
} curs;
feature kern {
  lookup one { pos alef <7 -9 -31 0>; } one;
  lookup kinds { pos reh <3 0 0 0>; pos waw <0 11 0 0>; pos ain_b <0 0 -17 0>; } kinds;
  lookup values { pos jeem <12 5 9 0>; pos dal_b <-4 8 -6 0>; pos seen <1 2 3 0>; } values;
  lookup pairs { pos alef <5 6 -20 0> dal_b <-8 4 13 0>; pos alef <1 0 2 0> reh <4 0 0 0>; } pairs;
  lookup classes { pos [lam alef] [waw seen] -45; } classes;
  script deva; lookup hindi { pos ga <6 -3 -25 0>; } hindi;
  script dev2; lookup hindi;
} kern;
"""

ON_LIGATURES = """
  lookup ligatures {
    pos ligature lam_alef <anchor 300 610> mark @TOP <anchor 310 -44> mark @LOW
      ligComponent <anchor 90 640> mark @TOP <anchor 95 -51> mark @LOW;
    pos ligature beh3 <anchor 400 601> mark @TOP
      ligComponent <anchor 250 602> mark @TOP <anchor 255 -60> mark @LOW ligComponent <anchor NULL>;
    pos ligature ga_ja <anchor 110 620> mark @TOP
      ligComponent <anchor 330 630> mark @TOP <anchor 340 -33> mark @LOW;
  } ligatures;
"""


def rules():
    """Write the rules of the font, in the language of feature files."""
    lines = ["languagesystem DFLT dflt; languagesystem arab dflt; languagesystem deva dflt; languagesystem dev2 dflt;"]
    for i, mark in enumerate(MARKS):
        low = mark in LOW
        lines.append(f"markClass {mark} <anchor {50 + 3 * i} {-30 if low else 600}> @{'LOW' if low else 'TOP'};")
    classes = ",".join(f"[{' '.join(names)}]" for names in (BASES, LIGATURES, MARKS))
    lines.append(f"table GDEF {{ GlyphClassDef {classes},; }} GDEF;")
    lines += [SUBSTITUTIONS, POSITIONS, "feature mark {", "  lookup letters {"]
    for i, name in enumerate(BASES):
        if name not in NO_MARK:
            lines.append(f"    pos base {name} <anchor {200 + 5 * i} {500 + 7 * i}> mark @TOP "
                         f"<anchor {190 + 4 * i} {-10 - 3 * i}> mark @LOW;")
    lines += ["  } letters;", ON_LIGATURES, "} mark;", "feature mkmk {", "  lookup over {"]
    for i, mark in enumerate(MARKS):
        if mark not in LOW and mark not in NO_MARK_ON_MARK:
            lines.append(f"    pos mark {mark} <anchor {55 + i} {800 + i}> mark @TOP;")
    lines += ["  } over;", "  lookup under {"]
    for i, mark in enumerate(MARKS):
        if mark in LOW:
            lines.append(f"    pos mark {mark} <anchor {45 + i} {-150 - i}> mark @LOW;")
    return "\n".join(lines + ["  } under;", "} mkmk;"])


def make_font(path):
    """Write the font."""
    builder = FontBuilder(1000, isTTF=True)
    builder.setupGlyphOrder(NAMES)
    builder.setupCharacterMap({code: name for name, code in CODES.items()})
    glyphs = {}
    metrics = {}
    for i, name in enumerate(NAMES):
        width = 100 if name in MARKS else 400 + 10 * i
        pen = TTGlyphPen(None)
        pen.moveTo((20, 0))
        pen.lineTo((20, width))
        pen.lineTo((width - 20, width))
        pen.lineTo((width - 20, 0))
        pen.closePath()
        glyphs[name] = pen.glyph()
        metrics[name] = (width, 20)
    builder.setupGlyf(glyphs)
    builder.setupHorizontalMetrics(metrics)
    builder.setupHorizontalHeader(ascent=800, descent=-200)
    builder.setupNameTable({"familyName": "Shape Rules", "styleName": "Regular"})
    builder.setupOS2(sTypoAscender=800, sTypoDescender=-200, usWinAscent=800, usWinDescent=200)
    builder.setupPost(keepGlyphNames=False)
    addOpenTypeFeaturesFromString(builder.font, rules())
    builder.font["head"].created = builder.font["head"].modified = DATE
    builder.font.recalcTimestamp = False
    builder.save(path)


def shape(font, codes, script, direction):
    """Return the glyphs of a text and their places by HarfBuzz, as shaping.txt holds them."""
    buffer = uharfbuzz.Buffer()
    buffer.add_codepoints(list(codes))
    buffer.direction = direction
    buffer.script = script
    buffer.language = "en"
    uharfbuzz.shape(font, buffer)
    pen = 0
    glyphs = []
    for info, place in zip(buffer.glyph_infos, buffer.glyph_positions):
        glyphs.append(f"{info.codepoint}@{pen + place.x_offset},{place.y_offset}")
        pen += place.x_advance
    return " ".join([*glyphs, str(pen)])


def make_texts(font, source, count, script, direction, letters, marks, parts):
    """Return the lines of random texts, each of known parts and letters with marks."""
    lines = []
    seen = set()
    while len(seen) < count:
        text = []
        while len(text) < source.randint(3, 8):
            text += source.choice(parts).split() if source.random() < 0.55 else [source.choice(letters)]
            while source.random() < 0.45:
                text.append(source.choice(marks))
        codes = tuple(CODES[name] for name in text)
        if codes not in seen:
            seen.add(codes)
            lines.append(f"T {' '.join(f'{code:04x}' for code in codes)} = {shape(font, codes, script, direction)}")
    return lines


def main():
    count = int(sys.argv[3]) if len(sys.argv) > 3 else 180
    make_font(sys.argv[1])
    font = uharfbuzz.Font(uharfbuzz.Face(uharfbuzz.Blob.from_file_path(sys.argv[1])))
    source = random.Random(20270102)
    lines = ["F shape-rules arab"]
    lines += make_texts(font, source, count, "Arab", "rtl", list(ARABIC), list(ARABIC_MARKS), ARABIC_PARTS)
    lines.append("F shape-rules deva")
    lines += make_texts(font, source, count, "Deva", "ltr", list(HINDI), list(HINDI_MARKS), HINDI_PARTS)
    with open(sys.argv[2], "w", encoding="utf-8") as output:
        output.write("\n".join(lines) + "\n")


if __name__ == "__main__":
    main()
