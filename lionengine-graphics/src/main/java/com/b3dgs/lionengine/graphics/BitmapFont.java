/*
 * Copyright (C) 2013-2026 Byron 3D Games Studio (www.b3dgs.com) Pierre-Alexandre (contact@b3dgs.com)
 * 
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 * 
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 * 
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package com.b3dgs.lionengine.graphics;

import java.util.Arrays;

import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * A bitmap font: glyphs cut from the image of a {@link SpriteSheet}, drawn as text with one render command per drawn
 * glyph, scaled by a whole factor and tinted (REQ-SPRITE-011, REQ-TEXT-001, ADR-0111, ADR-0195).
 *
 * <p>
 * Each glyph has a source rectangle in the image (drawn at the place of the image in its texture, for an image packed
 * in an atlas, ADR-0228), an offset from the pen position and an advance, all in pixels at scale {@code 1}; the font
 * has a line height ({@link #getLineHeight()}) and kerning amounts for pairs of glyphs. A font built from a grid
 * ({@link #BitmapFont(SpriteSheet, String, int)}) is the monospaced case: each listed character has the rectangle of
 * its cell, no offset, the same advance, and no kerning; its line is as high as a cell. The characters of the cells are
 * given in cell order: cell {@code 0} shows the first character, cell {@code 1} the second, and so on, row by row as
 * the sheet numbers its cells.
 * </p>
 *
 * <p>
 * The glyph drawn for a character is its own, else the one of its upper-case form, else the one of {@code ?}, else
 * none. A space is never drawn. A character without glyph advances as the space does: by the advance of the space glyph
 * if the font lists the space, otherwise by the advance of the space ({@link #getAdvance(char)}). A supplementary
 * character (a high surrogate followed by a low surrogate) counts as one character drawn as a missing one; a lone
 * surrogate is a missing character. Between two consecutive characters, the pen moves by the kerning amount of the
 * pair of glyphs drawn for them, none when either has no glyph. Text is one line: a {@code \n} is a character like
 * any other.
 * </p>
 *
 * <p>
 * Each drawn glyph adds one entry to the command buffer: the texture of the sheet image, the source rectangle of the
 * glyph, the position of its top-left corner, the scale, the tint and the layer of the font ({@link #setLayer(int)},
 * {@code 0} by default); a glyph of zero width or height adds none. The position of a text is its top edge and,
 * depending on its {@link TextAlign}, its left edge, its center or its right edge, in pixels of the logical frame
 * relative to the viewport, Y down; the glyph at pen position {@code pen} is drawn at
 * {@code (left + (pen + offsetX) * scale, top + offsetY * scale)}, every offset a whole number of pixels. A
 * {@link CharSequence} is read, never copied: a game writes numbers into a reused {@link StringBuilder} and draws it,
 * so drawing allocates nothing (ADR-0019).
 * </p>
 *
 * <p>
 * The font holds no image and releases nothing: the sheet stays owned by its acquirer, and once it is released the font
 * can no longer be drawn. Runtime thread only (ADR-0018).
 * </p>
 *
 * @since 11.0.0
 */
public final class BitmapFont
{
    /** Index of a character without glyph. */
    public static final int NO_GLYPH = -1;

    /** Number of metrics of a glyph. */
    static final int GLYPH_METRICS = 7;
    /** Metric: left edge of the source rectangle. */
    static final int X = 0;
    /** Metric: top edge of the source rectangle. */
    static final int Y = 1;
    /** Metric: width of the source rectangle. */
    static final int WIDTH = 2;
    /** Metric: height of the source rectangle. */
    static final int HEIGHT = 3;
    /** Metric: horizontal offset from the pen position. */
    static final int OFFSET_X = 4;
    /** Metric: vertical offset from the top of the line. */
    static final int OFFSET_Y = 5;
    /** Metric: advance of the pen. */
    static final int ADVANCE = 6;
    /** Number of values of a kerning pair: first character, second character, amount. */
    static final int KERNING = 3;

    /** Character never drawn. */
    private static final char SPACE = ' ';
    /** Character drawn for a missing one, if the font has it. */
    private static final char QUESTION = '?';
    /** Shift of the first glyph in a kerning key. */
    private static final int PAIR_SHIFT = 16;
    /** Shift of the key in a kerning entry. */
    private static final int ENTRY_SHIFT = 32;
    /** Mask of the amount in a kerning entry. */
    private static final long AMOUNT_MASK = 0xFFFF_FFFFL;
    /** Name of the sheet argument. */
    private static final String SHEET_NAME = "Sheet";
    /** Error message of a negative metric. */
    private static final String ERROR_NEGATIVE = "Metric below 0 for character ";

    /**
     * Checks a scale.
     *
     * @param scale The scale.
     * @throws IllegalArgumentException If not positive.
     */
    private static void checkScale(int scale)
    {
        if (scale < 1)
        {
            throw new IllegalArgumentException("Scale not positive: " + scale);
        }
    }

    /**
     * Checks the characters of a font.
     *
     * @param characters The characters.
     * @throws IllegalArgumentException If {@code null} or empty.
     */
    private static void checkCharacters(String characters)
    {
        ImageCache.checkNotNull(characters, "Characters");
        if (characters.isEmpty())
        {
            throw new IllegalArgumentException("No character");
        }
    }

    /**
     * Maps each character to its glyph.
     *
     * @param characters The characters, in glyph order.
     * @return The glyphs, by character code.
     * @throws IllegalArgumentException If a character is listed twice.
     */
    private static int[] createGlyphs(String characters)
    {
        int max = 0;
        for (int i = 0; i < characters.length(); i++)
        {
            max = Math.max(max, characters.charAt(i));
        }
        final int[] glyphs = new int[max + 1];
        Arrays.fill(glyphs, NO_GLYPH);
        for (int i = 0; i < characters.length(); i++)
        {
            final char character = characters.charAt(i);
            if (glyphs[character] != NO_GLYPH)
            {
                throw new IllegalArgumentException("Character listed twice: " + character);
            }
            glyphs[character] = i;
        }
        return glyphs;
    }

    /**
     * Creates the metrics of a font built from a grid: the rectangle of each cell, no offset, the same advance.
     *
     * @param sheet The sheet.
     * @param count The number of characters.
     * @param advance The advance.
     * @return The metrics, {@link #GLYPH_METRICS} values per glyph.
     */
    private static int[] createGridMetrics(SpriteSheet sheet, int count, int advance)
    {
        final int[] metrics = new int[count * GLYPH_METRICS];
        for (int glyph = 0; glyph < count; glyph++)
        {
            final int base = glyph * GLYPH_METRICS;
            metrics[base + X] = sheet.getCellX(glyph);
            metrics[base + Y] = sheet.getCellY(glyph);
            metrics[base + WIDTH] = sheet.getCellWidth();
            metrics[base + HEIGHT] = sheet.getCellHeight();
            metrics[base + ADVANCE] = advance;
        }
        return metrics;
    }

    /**
     * Moves the rectangles of the glyphs from the image to its texture, for an image packed in an atlas (ADR-0228).
     *
     * @param metrics The metrics, {@link #GLYPH_METRICS} values per glyph, their rectangles in the image.
     * @param originX The left edge of the image in its texture.
     * @param originY The top edge of the image in its texture.
     */
    private static void moveToTexture(int[] metrics, int originX, int originY)
    {
        for (int base = 0; base < metrics.length; base += GLYPH_METRICS)
        {
            metrics[base + X] += originX;
            metrics[base + Y] += originY;
        }
    }

    /**
     * Returns the number of characters of a text at an index: {@code 2} for a supplementary character, {@code 1}
     * otherwise.
     *
     * @param text The text.
     * @param index The index, inside the text.
     * @return The number of {@code char} values of the character.
     */
    static int units(CharSequence text, int index)
    {
        final int next = index + 1;
        final boolean pair = Character.isHighSurrogate(text.charAt(index))
                             && next < text.length()
                             && Character.isLowSurrogate(text.charAt(next));
        return pair ? 2 : 1;
    }

    /** The sheet whose image holds the glyphs, owned by its acquirer. */
    private final SpriteSheet sheet;
    /** The height of a line at scale {@code 1}, in pixels. */
    private final int lineHeight;
    /** The glyph of each character, by character code, {@link #NO_GLYPH} without glyph. */
    private final int[] glyphs;
    /** The metrics of the glyphs, {@link #GLYPH_METRICS} values per glyph. */
    private final int[] metrics;
    /** The kerning keys, first glyph then second glyph, sorted. */
    private final long[] kerningKeys;
    /** The kerning amounts, in the order of the keys. */
    private final int[] kerningAmounts;
    /** The glyph of the character drawn for a missing one, {@link #NO_GLYPH} without it. */
    private final int missing;
    /** The advance of a character without glyph. */
    private final int spaceAdvance;
    /** The layer of the commands. */
    private int layer;

    /**
     * Creates a monospaced font over the cells of a grid sheet.
     *
     * @param sheet The sheet of the glyphs (never {@code null}, a grid sheet: {@link SpriteSheet#isGrid()}), one glyph
     *            per cell.
     * @param characters The character of each cell, in cell order (never {@code null}, not empty, each character once,
     *            at most one per cell of the sheet).
     * @param advance The horizontal advance of a character at scale {@code 1}, in pixels (positive).
     * @throws IllegalArgumentException If an argument is invalid, or the sheet is a frame sheet (ADR-0237).
     */
    public BitmapFont(SpriteSheet sheet, String characters, int advance)
    {
        ImageCache.checkNotNull(sheet, SHEET_NAME);
        if (!sheet.isGrid())
        {
            throw new IllegalArgumentException("Frame sheet not a font grid: " + sheet.getId());
        }
        checkCharacters(characters);
        if (characters.length() > sheet.getCellCount())
        {
            throw new IllegalArgumentException("Characters must be 1 to " + sheet.getCellCount() + ", not "
                                               + characters.length());
        }
        if (advance < 1)
        {
            throw new IllegalArgumentException("Advance not positive: " + advance);
        }
        this.sheet = sheet;
        lineHeight = sheet.getCellHeight();
        glyphs = createGlyphs(characters);
        metrics = createGridMetrics(sheet, characters.length(), advance);
        kerningKeys = new long[0];
        kerningAmounts = new int[0];
        missing = find(QUESTION);
        spaceAdvance = advance;
    }

    /**
     * Creates a font from the metrics of its glyphs, for {@code FontLoader} and the tests.
     *
     * @param sheet The sheet whose image holds the glyphs (never {@code null}).
     * @param lineHeight The height of a line at scale {@code 1}, in pixels (positive).
     * @param characters The character of each glyph, in glyph order (never {@code null}, not empty, each character
     *            once, the space included).
     * @param metrics The metrics of each glyph, {@link #GLYPH_METRICS} values per glyph in glyph order: the left
     *            edge, the top edge, the width and the height of its rectangle in the image (zero or positive, inside
     *            the image), its horizontal and vertical offsets (any) and its advance (zero or positive); copied.
     * @param kerning The kerning pairs, {@link #KERNING} values per pair: the first character, the second character
     *            (both listed) and the amount in pixels at scale {@code 1} (any); each pair once; copied.
     * @throws IllegalArgumentException If an argument is invalid.
     */
    BitmapFont(SpriteSheet sheet, int lineHeight, String characters, int[] metrics, int[] kerning)
    {
        ImageCache.checkNotNull(sheet, SHEET_NAME);
        checkCharacters(characters);
        ImageCache.checkNotNull(metrics, "Metrics");
        ImageCache.checkNotNull(kerning, "Kerning");
        if (lineHeight < 1)
        {
            throw new IllegalArgumentException("Line height not positive: " + lineHeight);
        }
        if (metrics.length != characters.length() * GLYPH_METRICS || kerning.length % KERNING != 0)
        {
            throw new IllegalArgumentException("Metrics or kerning of a wrong length: " + metrics.length + " and "
                                               + kerning.length);
        }
        this.sheet = sheet;
        this.lineHeight = lineHeight;
        glyphs = createGlyphs(characters);
        this.metrics = metrics.clone();
        final Image image = sheet.getImage();
        checkMetrics(characters, image);
        moveToTexture(this.metrics, image.getTextureX(), image.getTextureY());
        final int space = find(SPACE);
        if (space == NO_GLYPH)
        {
            throw new IllegalArgumentException("No space character");
        }
        spaceAdvance = metrics[space * GLYPH_METRICS + ADVANCE];
        missing = find(QUESTION);
        final long[] entries = createKerning(kerning);
        kerningKeys = new long[entries.length];
        kerningAmounts = new int[entries.length];
        for (int i = 0; i < entries.length; i++)
        {
            kerningKeys[i] = entries[i] >>> ENTRY_SHIFT;
            kerningAmounts[i] = (int) (entries[i] & AMOUNT_MASK);
        }
    }

    /**
     * Checks the metrics of the glyphs against the image.
     *
     * @param characters The characters, in glyph order.
     * @param image The image of the glyphs.
     * @throws IllegalArgumentException If a metric is negative or a rectangle leaves the image.
     */
    private void checkMetrics(String characters, Image image)
    {
        for (int glyph = 0; glyph < characters.length(); glyph++)
        {
            final int base = glyph * GLYPH_METRICS;
            final int x = metrics[base + X];
            final int y = metrics[base + Y];
            final int width = metrics[base + WIDTH];
            final int height = metrics[base + HEIGHT];
            final boolean negative = Math.min(Math.min(x, y), Math.min(width, height)) < 0;
            if (negative || metrics[base + ADVANCE] < 0)
            {
                throw new IllegalArgumentException(ERROR_NEGATIVE + characters.charAt(glyph));
            }
            if (x + width > image.getWidth() || y + height > image.getHeight())
            {
                throw new IllegalArgumentException("Glyph outside the image: " + characters.charAt(glyph));
            }
        }
    }

    /**
     * Creates the kerning entries, sorted by key: the key of the pair of glyphs in the upper half, the amount in the
     * lower half.
     *
     * @param kerning The kerning pairs, by character.
     * @return The entries.
     * @throws IllegalArgumentException If a character is not listed or a pair is listed twice.
     */
    private long[] createKerning(int[] kerning)
    {
        final long[] entries = new long[kerning.length / KERNING];
        for (int i = 0; i < entries.length; i++)
        {
            final int base = i * KERNING;
            final int first = findListed(kerning[base]);
            final int second = findListed(kerning[base + 1]);
            final long key = ((long) first << PAIR_SHIFT) | second;
            entries[i] = (key << ENTRY_SHIFT) | (kerning[base + 2] & AMOUNT_MASK);
        }
        Arrays.sort(entries);
        for (int i = 1; i < entries.length; i++)
        {
            if (entries[i] >>> ENTRY_SHIFT == entries[i - 1] >>> ENTRY_SHIFT)
            {
                throw new IllegalArgumentException("Kerning pair listed twice");
            }
        }
        return entries;
    }

    /**
     * Returns the glyph of a character code that must be listed.
     *
     * @param code The character code.
     * @return The glyph.
     * @throws IllegalArgumentException If the character is not listed.
     */
    private int findListed(int code)
    {
        final int glyph = code >= 0 && code <= Character.MAX_VALUE ? find((char) code) : NO_GLYPH;
        if (glyph == NO_GLYPH)
        {
            throw new IllegalArgumentException("Kerning of a character not listed: " + code);
        }
        return glyph;
    }

    /**
     * Returns the glyph listed for a character.
     *
     * @param character The character.
     * @return The glyph, {@link #NO_GLYPH} if not listed.
     */
    private int find(char character)
    {
        return character < glyphs.length ? glyphs[character] : NO_GLYPH;
    }

    /**
     * Returns the glyph used for a character: its own, else its upper-case form's, else the one of {@code ?}; the
     * space its own only; a surrogate the one of {@code ?}.
     *
     * @param character The character.
     * @return The glyph, {@link #NO_GLYPH} if none.
     */
    int resolve(char character)
    {
        int glyph;
        if (Character.isSurrogate(character))
        {
            glyph = missing;
        }
        else if (character == SPACE)
        {
            glyph = find(SPACE);
        }
        else
        {
            glyph = find(character);
            if (glyph == NO_GLYPH)
            {
                glyph = find(Character.toUpperCase(character));
            }
            if (glyph == NO_GLYPH)
            {
                glyph = missing;
            }
        }
        return glyph;
    }

    /**
     * Returns the advance of a glyph.
     *
     * @param glyph The glyph, {@link #NO_GLYPH} for the advance of a character without glyph.
     * @return The advance, in pixels at scale {@code 1}.
     */
    int getGlyphAdvance(int glyph)
    {
        return glyph == NO_GLYPH ? spaceAdvance : metrics[glyph * GLYPH_METRICS + ADVANCE];
    }

    /**
     * Returns the kerning amount between two glyphs.
     *
     * @param first The first glyph, {@link #NO_GLYPH} for none.
     * @param second The second glyph, {@link #NO_GLYPH} for none.
     * @return The amount, in pixels at scale {@code 1}, {@code 0} for none.
     */
    int getKerning(int first, int second)
    {
        int amount = 0;
        if (first != NO_GLYPH && second != NO_GLYPH && kerningKeys.length > 0)
        {
            final int index = Arrays.binarySearch(kerningKeys, ((long) first << PAIR_SHIFT) | second);
            if (index >= 0)
            {
                amount = kerningAmounts[index];
            }
        }
        return amount;
    }

    /**
     * Returns the width of a part of a text at scale {@code 1}: the pen position after its last character.
     *
     * @param text The text.
     * @param start The first index of the part (included).
     * @param end The last index of the part (excluded).
     * @return The width, in pixels at scale {@code 1}.
     */
    int measure(CharSequence text, int start, int end)
    {
        int pen = 0;
        int previous = NO_GLYPH;
        int i = start;
        while (i < end)
        {
            final int glyph = resolve(text.charAt(i));
            pen += getKerning(previous, glyph) + getGlyphAdvance(glyph);
            previous = glyph;
            i += units(text, i);
        }
        return pen;
    }

    /**
     * Returns the sheet whose image holds the glyphs.
     *
     * @return The sheet.
     */
    public SpriteSheet getSheet()
    {
        return sheet;
    }

    /**
     * Returns the horizontal advance of a character at scale {@code 1}: the advance of the glyph drawn for it, the one
     * of the space for a character without glyph. Every character of a font built from a grid has the same advance.
     *
     * @param character The character.
     * @return The advance, in pixels.
     */
    public int getAdvance(char character)
    {
        return getGlyphAdvance(resolve(character));
    }

    /**
     * Returns the height of a line at scale {@code 1}: the height of a cell for a font built from a grid.
     *
     * @return The height, in pixels.
     */
    public int getLineHeight()
    {
        return lineHeight;
    }

    /**
     * Returns the glyph drawn for a character: its own, else its upper-case form's, else the one of {@code ?}; a space
     * has none. The glyph of a font built from a grid is the index of its cell.
     *
     * @param character The character.
     * @return The glyph index, {@link #NO_GLYPH} if the character is not drawn.
     */
    public int getGlyph(char character)
    {
        return character == SPACE ? NO_GLYPH : resolve(character);
    }

    /**
     * Returns the width of a text: the pen position after its last character, the sum of the advances and of the
     * kerning amounts, times the scale.
     *
     * @param text The text (never {@code null}).
     * @param scale The scale, a whole factor (positive).
     * @return The width in pixels; for a font built from a grid, the number of characters times the advance, times the
     *         scale.
     * @throws IllegalArgumentException If the text is {@code null} or the scale is not positive.
     */
    public int getWidth(CharSequence text, int scale)
    {
        ImageCache.checkNotNull(text, "Text");
        checkScale(scale);
        return measure(text, 0, text.length()) * scale;
    }

    /**
     * Returns the layer of the commands.
     *
     * @return The layer.
     */
    public int getLayer()
    {
        return layer;
    }

    /**
     * Sets the layer of the commands of the next texts drawn.
     *
     * @param layer The layer; entries are presented by ascending layer, then submission order.
     */
    public void setLayer(int layer)
    {
        this.layer = layer;
    }

    /**
     * Draws a text: one render command per drawn glyph.
     *
     * @param commands The command buffer of the frame (never {@code null}).
     * @param text The text, one line (never {@code null}); read, not copied.
     * @param x The left edge, the center or the right edge of the text, depending on the alignment, in logical-frame
     *            pixels relative to the viewport (finite).
     * @param y The top edge of the text, in logical-frame pixels relative to the viewport, Y down (finite).
     * @param align The alignment (never {@code null}).
     * @param scale The scale, a whole factor so the pixels stay sharp (positive).
     * @param tint The tint, packed {@code 0xAARRGGBB}, {@link CommandBuffer#NO_TINT} for the colors of the glyphs.
     * @throws IllegalArgumentException If an argument is invalid; nothing is added then.
     * @throws IllegalStateException If the sheet image is released; nothing is added then.
     */
    public void draw(CommandBuffer commands,
                     CharSequence text,
                     double x,
                     double y,
                     TextAlign align,
                     int scale,
                     int tint)
    {
        ImageCache.checkNotNull(commands, "Commands");
        ImageCache.checkNotNull(align, "Align");
        if (!Double.isFinite(x) || !Double.isFinite(y))
        {
            throw new IllegalArgumentException("Position not finite: " + x + ", " + y);
        }
        final int width = getWidth(text, scale);
        final double left = switch (align)
        {
            case LEFT -> x;
            case CENTER -> x - Math.floorDiv(width, 2);
            case RIGHT -> x - width;
        };
        final int texture = sheet.getImage().getTexture();
        int pen = 0;
        int previous = NO_GLYPH;
        int i = 0;
        while (i < text.length())
        {
            final char character = text.charAt(i);
            final int glyph = resolve(character);
            pen += getKerning(previous, glyph);
            if (character != SPACE && glyph != NO_GLYPH)
            {
                final int offset = (pen + metrics[glyph * GLYPH_METRICS + OFFSET_X]) * scale;
                addGlyph(commands, texture, glyph, left + offset, y, scale, tint);
            }
            pen += getGlyphAdvance(glyph);
            previous = glyph;
            i += units(text, i);
        }
    }

    /**
     * Adds the command of a glyph, if its rectangle is not empty.
     *
     * @param commands The command buffer.
     * @param texture The texture of the image.
     * @param glyph The glyph.
     * @param left The left edge of the glyph, offset included.
     * @param top The top edge of the line.
     * @param scale The scale.
     * @param tint The tint.
     */
    private void addGlyph(CommandBuffer commands,
                          int texture,
                          int glyph,
                          double left,
                          double top,
                          int scale,
                          int tint)
    {
        final int base = glyph * GLYPH_METRICS;
        final int width = metrics[base + WIDTH];
        final int height = metrics[base + HEIGHT];
        if (width > 0 && height > 0)
        {
            final double glyphTop = top + metrics[base + OFFSET_Y] * scale;
            commands.add(texture, metrics[base + X], metrics[base + Y], width, height)
                    .position((float) left, (float) glyphTop)
                    .scale((float) scale, (float) scale)
                    .tint(tint)
                    .layer(layer);
        }
    }
}
