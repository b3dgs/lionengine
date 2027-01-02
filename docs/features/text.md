# Proportional text

Fonts whose glyphs have their own widths, read from TrueType files or from BMFont text files; Arabic, Hebrew and Hindi; pictures inside a text; and text laid out in a box: wrapped at the spaces, aligned both ways, paged when it is longer than the box.

- State: Available
- Modules: `graphics`, `core` (the order of a text)
- Requirements: `REQ-TEXT-001` to `REQ-TEXT-009`, `REQ-SPRITE-011`
- Decision records (the reasons, opened by number): ADR-0111, ADR-0195, ADR-0204, ADR-0461, ADR-0606, ADR-0607, ADR-0608, ADR-0621

## What it does

- Draws one line of text with a font, monospaced (cells of a sheet) or proportional (a `.fnt` file of BMFont, Hiero or Littera), with kerning.
- Reads a TrueType file (`.ttf`) while the game runs, at any size, for the characters the game asks for.
- Draws Arabic, Hebrew and Hindi, alone or mixed with another language: the letters joined, the marks on their letter, the line in the order it is read.
- Draws pictures of the game inside a text: emoji, icons of the buttons.
- Lays a text out in a box: line breaks, alignment, spacing, scale, and the index where the next page starts.
- Gives the same positions and the same line breaks on every platform.

## Rules

Units: pixels of the logical frame, Y down, whole numbers at scale `1`; a scale is a whole factor. Every offset is computed in `int` before it is added to the origin the caller gives.

### The font

- A glyph has a source rectangle in the image of the font, an offset from the pen (`xoffset`, `yoffset`, which may be negative) and an advance (zero or more). The font has a line height and a kerning amount for some pairs of characters, `0` for the others.
- `new BitmapFont(sheet, characters, advance)` builds a monospaced font: the character `i` has the cell `i` of a grid sheet, no offset, the given advance; the line height is the cell height; no kerning. Refused: a sheet of frames that is no grid, no character, more characters than cells, a character listed twice, an advance below `1`.
- A character is a `char`. The glyph drawn is its own, else the one of its upper-case form, else the one of `?`, else none. `getGlyph(char)` gives its index, `BitmapFont.NO_GLYPH` (`-1`) for none and for a space.
- A space is never drawn. It advances by its own glyph in a file font, by the given advance in a grid font; a character without glyph advances as the space.
- A supplementary character (two surrogates) without a picture counts as one missing character; a lone surrogate is a missing character.
- Kerning applies between two consecutive characters of a line, on the glyphs drawn after the fallbacks, the space of a file font included; never across a line break nor beside a character without glyph.
- `getWidth(text, scale)` is the sum of the advances and of the kerning amounts, times the scale, the trailing spaces included.
- `draw(commands, text, x, y, style)` draws one line. The left edge is `x`, `x - floorDiv(width, 2)` or `x - width` for `LEFT`, `CENTER`, `RIGHT`. A glyph at the pen position `pen` is drawn at `(left + (pen + xoffset) * scale, y + yoffset * scale)`; one without width or height adds no command. A `\n` is a character like any other here.
- The `TextStyle` belongs to the drawer: alignment `LEFT`, direction `AUTO`, scale `1`, no tint, layer `0` by default. A font never changes (ADR-0461).

### The font of a TrueType file

`new TrueTypeLoader(resources).load(group, id, file, settings)` draws the characters of the settings into one image, added to the group as a sheet of one cell under `id`, and returns a `BitmapFont` that everything above and below takes as any other.

- `TrueTypeSettings(size, characters, smooth)`: the size in pixels per em, `1` to `512`; the characters; smooth edges (the default of the short form) or hard edges, where a pixel is drawn when at least half of it is covered. A character listed twice counts once, a control character is skipped, so a game may give all its texts one after the other; a surrogate is refused. The space is always added. `ASCII` and `LATIN` are ready sets, `range(first, last)` makes one.
- One id per file and size. Two groups that load the same id with the same file and settings share the image.
- A character the font does not have is left out: `BitmapFont.has(char)` tells, and the fallbacks of the bitmap fonts apply.
- The glyphs are white, their alpha the part of the pixel covered: the tint of the style is the color of the text.
- The measures are rounded to the nearest whole pixel: the advance of a glyph, the kerning of a pair (the feature `kern` of the table `GPOS`, of every script in its default language; without it, the table `kern`). The height over the base line and the depth are rounded up; the line height is their sum with the gap of the font. They come from `hhea`, or from `OS/2` when the font asks for it.
- The hints of the font are not run, so the thin strokes of a small text are gray rather than one sharp pixel. A font drawn for pixels is sharp at the size it was made for.
- A text enlarged by the scale of its style shows larger pixels: load the font at the size drawn.
- The characters are drawn during the call: load a font with its scene. The glyphs fit in an image of 2048 by 2048 pixels, about 7,000 characters at 22 pixels.
- Where two contours of a glyph cross, which fonts made from a variable font keep, a few pixels of the crossing may be darker than they should.

### Right to left, and joined letters

A text that has a letter read from right to left, a letter of a script the font shapes, a picture or a character never drawn is laid out by a `GlyphLine`; any other text is drawn by the rules above, at the same cost.

- The order is the one of the Unicode Bidirectional Algorithm (UAX 9, characters of Unicode 15): the words of each direction in their order, numbers from left to right, brackets mirrored. `TextDirection.AUTO` takes the direction of the first letter, `LEFT_TO_RIGHT` and `RIGHT_TO_LEFT` impose one, on a `TextStyle` or a `TextBox`. Set it for a text that starts with a name in another language.
- The direction does not change the alignment: a text in Arabic is aligned to the right by the game (`TextAlign.RIGHT`), or by the mirror of its menu ([`ui-widgets.md`](ui-widgets.md), "Mirror").
- A TrueType font shapes the Arabic, Hebrew and Devanagari (Hindi, Marathi, Nepali) letters among its characters with its own rules (tables `GSUB`, `GPOS` and `GDEF`): letters joined by their place in the word, ligatures, marks and vowel signs over, under or before their letter. Give `TrueTypeSettings` the texts or the letters of the language: the joined forms follow by themselves. The advance of a shaped letter is rounded to a whole pixel, and its picture drawn at that width, so that the letters touch.
- One font file is read per font: a file without Latin letters does not draw the ones of a mixed text. Choose a file that has both, or draw the texts apart.
- A font of an image (a `.fnt` file, a grid) is ordered but not shaped: enough for Hebrew without points, not for Arabic nor Hindi.
- Never drawn and without width: U+061C, U+200B to U+200F, U+202A to U+202E, U+2060 to U+2069, U+FE0E, U+FE0F and U+FEFF.
- `GlyphLine` is public for what a game draws itself: `layout(font, text, direction)`, `getWidth()`, `getCaretX(index)`, `getIndexAt(x)`, `select(from, to)` with `getLeft(part)` and `getRight(part)`, and `draw`, whole or between two positions. A caret stops at the letters, never between a letter and its marks; in a ligature, its place is a share of the width. A caret stands at the side its character starts from: the right one in Arabic.
- A `BitmapFont` keeps the last 16 lines laid out this way, a `TextBox` its last text.

### Pictures in a text

`font.withPictures(new TextPictures(sheet, characters))` gives a font that draws the cell `i` of the sheet for the characters `i` of the list, beside its letters.

- The characters of a picture: an emoji (`U+2764`), several of them (a face and its skin tone, a flag, a family joined by U+200D), or a character the game chooses in the private use area (U+E000 to U+F8FF) for an icon of its own, such as a button. The longest list that matches is taken. A picture starts with a character from U+00A0.
- U+FE0F is ignored on both sides. A skin tone without a picture of its own is left out after a picture.
- A picture is as wide as its cell and centered in the height of the line, at the scale of the text. It keeps its colors: of a tint, only the opacity applies.
- A picture is one character for the line breaks, the caret and the selection.
- Refused: no list, more lists than cells, twice the same characters, a list without character or starting below U+00A0.
- The engine has no picture of its own, and does not read the color glyphs of an emoji font.

### A font built in code

`new BitmapFontBuilder(lineHeight)`, `glyph(character, new FontGlyph(x, y, width, height, offsetX, offsetY, advance))` for each character, the space included, `kerning(first, second, amount)`, then `build(sheet)`. `addGlyph(glyph)` adds a glyph without character and returns its number, for the `TextShaper` given to `shaper(shaper)`, which chooses and places the glyphs of the characters it takes (`isShaped`) in a `GlyphRun`. The sheet is any sheet; `SheetGroup.add(id, discriminator, pixels, grid)` makes one from pixels the game drew.

### The text box

- `new TextBox(font, width, height, lineCapacity)`, each size at least `1`. Defaults: `TextAlign.LEFT`, `TextDirection.AUTO`, `VerticalAlign.TOP`, spacing `0`, scale `1`, no tint, layer `0`. The spacing is the extra pixels between two lines at scale `1`, zero or more.
- `measure(text, start)` lays the text out from the index `start`; `draw(commands, text, start, x, y)` does the same and draws, `(x, y)` being the top-left corner of the box. The text is read at each call, not kept. `getLineCount()`, `getTextWidth()` (the widest line), `getTextHeight()` and `getEnd()` describe the last layout; a setting changed applies from the next call.
- Line breaks: a `\n`, with a `\r` right before it, ends a line and is neither drawn nor measured. Inside a line, the only place to break is after a space; a no-break space is a character like any other. A lone `\r` is a missing character.
- A line takes words while its width, times the scale, is at most the width of the box. When the next word does not fit, the line ends before the spaces that precede it, those spaces are skipped, and the word starts the next line.
- A word wider than the box is broken after its last character that fits. A line holds at least one character, so a glyph wider than the box is alone on its line and overflows. The spaces kept at the start of a line count as characters: an indentation wider than the box ends its line, of width `0`, before the word.
- A paragraph (from a `\n` to the next) has one direction, told by its first letter in `AUTO`. A line is broken in the order of the text, then put in the order it is read.
- The width of a line never counts its trailing spaces. Spaces at the start of the text or after a `\n` are kept and measured. Spaces at the end of the text are consumed; a text of spaces only makes one line of width `0`.
- A `\n` at the end of the text adds no empty line; two in a row make an empty line, which counts.
- The pitch is `(lineHeight + spacing) * scale`. The lines laid out are at most the capacity and `floor((height + spacing * scale) / pitch)`, but at least one when text remains, so that paging always advances.
- `getEnd()` is where the next page starts: after the `\n` or the spaces skipped at the last line, the length of the text when all is laid out. With `start` at the length: no line, sizes `0`, end at the length.
- The height of `n` lines is `n * lineHeight * scale + (n - 1) * spacing * scale`, `0` for none.
- Each line is placed at `x`, `x + floorDiv(width - lineWidth, 2)` or `x + width - lineWidth`; the lines together at `y`, `y + floorDiv(height - textHeight, 2)` or `y + height - textHeight` for `TOP`, `MIDDLE`, `BOTTOM`. Nothing is clipped at the edges of the box.

### Refusals

An invalid argument is an `IllegalArgumentException`: a `null`, a size, capacity or scale below `1`, a negative spacing, a `start` outside `0` to the length, a position that is not finite. A font whose image is released is an `IllegalStateException` when drawn. A refused call of a box adds nothing and keeps the last layout.

## API

Module `graphics`; signatures: [`lionengine-graphics.txt`](../agent-pack/api/lionengine-graphics.txt).

| Type | Role | Example |
|---|---|---|
| `BitmapFont`, `TextStyle`, `TextAlign` | font, one line of text | `BitmapFontExample` |
| `FontLoader` | font read from a file | `ProportionalFontExample` |
| `TrueTypeLoader`, `TrueTypeSettings` | font read from a TrueType file | `TrueTypeFontExample` |
| `BitmapFontBuilder`, `FontGlyph`, `TextShaper`, `GlyphRun` | font built in code | |
| `TextPictures` | pictures inside a text | `ScriptTextExample` |
| `GlyphLine`, `TextDirection` | one line laid out, with its carets; the direction of a text | `ScriptTextExample` |
| `BidiLevels`, `TextClusters` (`core`) | the order of a text; the edges of its characters with their marks | |
| `TextBox`, `VerticalAlign` | text in a box | `TextBoxExample` |

The large messages of the showcase game Grim Hollow are written in a TrueType font, its other texts in its bitmap font. Star Moth draws its Arabic, Hebrew and Hindi texts in a TrueType font cut to their characters.

## Files and formats

`new FontLoader(resources).load(group, key)` reads the text form of BMFont, in UTF-8, at most 1 MiB.

- A line is a tag followed by `key=value` pairs separated by spaces or tabs, ended by `\n` or `\r\n`; blank lines are ignored. A value is a run without blanks, or a text in double quotes without escape. A number is an optional `-` and digits that fit an `int`.
- The first line that is not blank has the tag `info`; the others come in any order. Read: `common`, `page`, `char` and `kerning`. The fields of `info`, any other tag and any other field are ignored.
- `common`, once: `lineHeight`, `scaleW`, `scaleH` (at least `1`), `pages` (`1`).
- `page`, once: `id` (`0`), `file`, the image, beside the font file.
- `char`, at least one: `id`, `x`, `y`, `width`, `height`, `xadvance` (zero or more), `xoffset`, `yoffset`, all required, the rectangle inside `scaleW` by `scaleH`; `page` is optional and `0`. An `id` outside `0` to `65535` is skipped once its line is checked. The space (`id=32`) is required.
- `kerning`: `first`, `second` and `amount`, required. A pair with a character the file does not list is skipped.
- The image joins the group as a sheet of one cell under the key of the font file; it may be larger than the page, not smaller. A failed load adds nothing to the group.

A refusal is a `DefinitionException` with the file, the line, the column and the path `<tag>.<key>`, for example `Value below 0 (fonts/text.fnt:12:28, char.xadvance)`. The place is the faulty value, or the tag for a missing key; a missing line or a missing space is told at the tag `info`.

| Refusal | Message |
|---|---|
| another form (XML, binary, a byte order mark at the start) | `Not a BMFont text file (the XML and binary forms are not read)` |
| size | `File larger than 1048576 bytes` |
| line | `Missing line: <tag>`, `Line given twice: <tag>` |
| pair | `Not a key=value pair: <token>`, `Key given twice`, `Unterminated quote`, `Missing key` |
| value | `Not a whole number: <value>`, `Value below 0`, `Value below 1` |
| page | `Several pages: <n>; one page is read`, `Page other than 0: <n>`, `Empty page file`, or the message of `ResourceKey` |
| glyph | `Glyph outside the page of <W> by <H> pixels`, `Character listed twice: <id>`, `No space character (id=32)` |
| kerning | `Kerning pair listed twice: <first> <second>` |
| image, told at `scaleW` or `scaleH` | `Page image smaller than <W> by <H> pixels: <w> by <h>` |

A missing or unreadable file is the `ResourceException` of the resources, an image that is not decoded an `ImageDecodingException`, a key already in the group an `IllegalStateException`.

### TrueType files

A file of one font with TrueType outlines, at most 32 MiB. Read: `head`, `hhea`, `hmtx`, `maxp`, `cmap` (a Unicode map of form 4 or 12), `loca` and `glyf`, required; `OS/2`, `GPOS`, `GSUB`, `GDEF` and `kern`, optional. A variable font is read in its default form.

A refusal is a `DefinitionException` with the file and, as path, the table; nothing is added to the group:

| Refusal | Message |
|---|---|
| another kind of file | `Not a TrueType font`, `Font of PostScript outlines (.otf): only TrueType outlines (.ttf) are read`, `Collection of fonts (.ttc): only a file of one font (.ttf) is read` |
| size | `File larger than 33554432 bytes` |
| damaged file | `Font data cut or invalid: ...`, `Missing table: <tag>`, `Contours out of order`, `Glyph missing or too complex: <glyph>` |
| what is not read | `No map of Unicode characters`, `Part of a glyph placed by points, which is not read` |
| space | `No space character` |
| image | `<n> characters of <size> pixels do not fit in an image of 2048 pixels a side` |

### The font of the examples

`fonts/proportional.fnt` and its image are written by `lionengine-examples/src/assets/generate-font-assets.py`: the 95 printable ASCII characters, then the 26 accented capitals and inverted marks of the six languages of the showcase, no accented small letter; line height 10, glyphs 7 pixels high, an accented capital 9 pixels high from one pixel above the line. The showcase games, the inventory demonstrator and the platformer tutorial carry copies.

`fonts/free-sans.ttf`, for `TrueTypeFontExample`, is FreeSans of GNU FreeFont (GPL), cut to the characters of `LATIN`.

`fonts/noto-sans-arabic.ttf`, `fonts/noto-sans-hebrew.ttf` and `fonts/noto-sans-devanagari.ttf`, for `ScriptTextExample`, are Noto Sans (OFL-1.1), cut to the letters of its texts, the Hebrew one to the alphabet and the digits for `MirroredMenuExample` too; `fonts/icons.png` is written by `lionengine-examples/src/assets/generate-text-icons.py`.

## Lifecycle and threads

- A font holds no resource: its sheet belongs to the sheet group ([`sprite-sheet.md`](sprite-sheet.md)) and is released with it. A loader keeps no state between two loads. A text box has nothing to close.
- The arrays of a font and of a box are allocated when it is created; `getWidth`, `draw`, `measure` and the queries allocate nothing; the lines of a shaped or right-to-left text grow with the longest text, then allocate nothing.
- Runtime thread only.

## Platforms

Whole-number arithmetic, the same on the desktop and on Android; no font of the system is used. The shaping is code of the engine, the same everywhere.

## Editor impact

None: a `.fnt` file is written by the font tools, not by the editor, and has no parameter schema.

## Tests

- `BitmapFontTest`, `BitmapFontMetricsTest`, `TextStyleTest`: positions, offsets, kerning, fallbacks, surrogates, refusals, no allocation.
- `TrueTypeFontTest`, `TrueTypeLoaderTest`: a small font written by the tests: measures, outlines, parts of glyphs, both kernings, edges, shared images, each refusal, and every byte of the file damaged in turn.
- `ScriptShaperTest`: the glyphs and the places of 1,203 texts, equal to those HarfBuzz gives (`shaping.txt`): real words and mixed letters in five fonts, and random texts in `shape-rules.ttf`, a font of squares made by `scripts/make-shape-font.py` for the rules real fonts seldom use together; every glyph a text needs is among those loaded.
- `BidiLevelsTest`, `TextClustersTest` (`core`): the order and the edges of the characters.
- `GlyphLineTest`, `TextShapingTest`: order, carets, selection, pictures, boxes, joined letters, refusals, no allocation.
- The page of `web/verification`: the pixels and the measures of FreeSans and the places of an Arabic and a Hindi text in a browser, equal to those of the Java machine (`TrueTypeFontExampleTest`, `ScriptTextExampleTest`).
- `BitmapFontBuilderTest`: a font and a sheet made in code.
- `FontLoaderTest`: the file rules, and each refusal with its line, column and path.
- `TextBoxTest`: each layout rule, paging to the end, a grid font and a file font of equal advances laid out the same way, no allocation.
- `BitmapFontExampleTest`, `ProportionalFontExampleTest`, `TrueTypeFontExampleTest`, `ScriptTextExampleTest`, `TextBoxExampleTest`; `ShowcaseFontTest`: every character of the games has a glyph.
- On an Android device or emulator: `GraphicsTest` of `android/verification`.

## Not done

- Fonts of PostScript outlines (`.otf`), collections (`.ttc`), the axes of a variable font, hints, and glyphs added to a font once it is loaded.
- Other scripts that need shaping (Bengali, Tamil, Thai, Khmer…), forms that depend on the language, several font files behind one font, color emoji fonts.
- The dotted circle under a vowel sign without letter: the sign is drawn alone. Hebrew points in a font without `GPOS` are not placed.
- Styles inside one text, clipping of a glyph at the edge of a box.
- The XML and binary forms of BMFont, and fonts of several pages.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 290
-->
