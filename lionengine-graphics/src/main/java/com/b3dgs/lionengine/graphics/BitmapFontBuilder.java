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

import com.b3dgs.lionengine.Checks;

/**
 * Builds a proportional {@link BitmapFont} in code, from the glyphs of an image the caller has: a font drawn by the
 * game, or read from a file the engine does not know (REQ-TEXT-004, ADR-0606).
 *
 * <p>
 * The glyphs are added one by one, each character once, the space included, then the kerning pairs of characters added,
 * each pair once. {@link #build(SpriteSheet)} checks them against the image and copies them, so a builder may build
 * again. Every size is in pixels at scale {@code 1}. Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class BitmapFontBuilder
{
    /** Most glyphs of a font. */
    private static final int MAX_GLYPHS = Short.MAX_VALUE;
    /** Initial capacity of the glyphs and of the pairs. */
    private static final int CAPACITY = 128;

    /** The height of a line. */
    private final int lineHeight;
    /** The characters, in glyph order. */
    private final StringBuilder characters = new StringBuilder(CAPACITY);
    /** The number of glyphs. */
    private int count;
    /** The shaper, {@code null} for none. */
    private TextShaper shaper;
    /** The metrics of the glyphs, {@link BitmapFont#GLYPH_METRICS} values per glyph. */
    private int[] metrics = new int[CAPACITY * BitmapFont.GLYPH_METRICS];
    /** The kerning pairs, {@link BitmapFont#KERNING} values per pair. */
    private int[] kerning = new int[CAPACITY * BitmapFont.KERNING];
    /** The number of values of the kerning pairs. */
    private int kerningLength;

    /**
     * Creates a builder without glyph.
     *
     * @param lineHeight The height of a line at scale {@code 1}, in pixels (positive).
     * @throws IllegalArgumentException If the height is not positive.
     */
    public BitmapFontBuilder(int lineHeight)
    {
        super();

        this.lineHeight = Checks.positive(lineHeight, "Line height");
    }

    /**
     * Adds the glyph of a character.
     *
     * @param character The character.
     * @param glyph The glyph (never {@code null}).
     * @return This builder.
     * @throws IllegalArgumentException If the glyph is {@code null}.
     * @throws IllegalStateException If the font already has 32,767 glyphs, or one without character.
     */
    public BitmapFontBuilder glyph(char character, FontGlyph glyph)
    {
        if (count > characters.length())
        {
            throw new IllegalStateException("Glyph of a character after those without: " + character);
        }
        addGlyph(glyph);
        characters.append(character);
        return this;
    }

    /**
     * Adds a glyph without character, which only the shaper of the font draws. The glyphs of the characters come first.
     *
     * @param glyph The glyph (never {@code null}).
     * @return The number of the glyph in the font: the number of glyphs added before it.
     * @throws IllegalArgumentException If the glyph is {@code null}.
     * @throws IllegalStateException If the font already has 32,767 glyphs.
     */
    public int addGlyph(FontGlyph glyph)
    {
        Checks.notNull(glyph, "Glyph");
        if (count == MAX_GLYPHS)
        {
            throw new IllegalStateException("More than " + MAX_GLYPHS + " glyphs");
        }
        final int base = count * BitmapFont.GLYPH_METRICS;
        if (base == metrics.length)
        {
            metrics = Arrays.copyOf(metrics, base * 2);
        }
        metrics[base + BitmapFont.X] = glyph.x();
        metrics[base + BitmapFont.Y] = glyph.y();
        metrics[base + BitmapFont.WIDTH] = glyph.width();
        metrics[base + BitmapFont.HEIGHT] = glyph.height();
        metrics[base + BitmapFont.OFFSET_X] = glyph.offsetX();
        metrics[base + BitmapFont.OFFSET_Y] = glyph.offsetY();
        metrics[base + BitmapFont.ADVANCE] = glyph.advance();
        count++;
        return count - 1;
    }

    /**
     * Sets what draws the scripts whose letters change with their neighbours.
     *
     * @param newShaper The shaper, which gives the numbers of the glyphs of this font; {@code null} for none, the
     *            default.
     * @return This builder.
     */
    public BitmapFontBuilder shaper(TextShaper newShaper)
    {
        shaper = newShaper;
        return this;
    }

    /**
     * Adds the kerning of a pair of characters.
     *
     * @param first The first character, one with a glyph when the font is built.
     * @param second The second character, one with a glyph when the font is built.
     * @param amount The pixels added between them at scale {@code 1} (any; negative to bring them closer).
     * @return This builder.
     */
    public BitmapFontBuilder kerning(char first, char second, int amount)
    {
        if (kerningLength == kerning.length)
        {
            kerning = Arrays.copyOf(kerning, kerningLength * 2);
        }
        kerning[kerningLength] = first;
        kerning[kerningLength + 1] = second;
        kerning[kerningLength + 2] = amount;
        kerningLength += BitmapFont.KERNING;
        return this;
    }

    /**
     * Builds the font.
     *
     * @param sheet The sheet whose image holds the glyphs (never {@code null}); it stays owned by its group.
     * @return The font.
     * @throws IllegalArgumentException If the sheet is {@code null}, the space has no glyph, a character is added
     *             twice, a glyph leaves the image, a pair has a character without glyph or is added twice, or a
     *             glyph has no character in a font without shaper.
     */
    public BitmapFont build(SpriteSheet sheet)
    {
        return new BitmapFont(sheet,
                              lineHeight,
                              characters.toString(),
                              Arrays.copyOf(metrics, count * BitmapFont.GLYPH_METRICS),
                              Arrays.copyOf(kerning, kerningLength),
                              shaper);
    }
}
