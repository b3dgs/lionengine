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
 * A bitmap font: the glyphs of a {@link SpriteSheet}, one per cell, drawn as text with one render command per
 * character, scaled by a whole factor and tinted (REQ-SPRITE-011, ADR-0109).
 *
 * <p>
 * The font is monospaced: each character advances the same number of pixels ({@link #getAdvance()}), the glyphs are
 * drawn from the top-left corner of their cell, and a line is as high as a cell ({@link #getLineHeight()}). The
 * characters of the cells are given in cell order: cell {@code 0} shows the first character, cell {@code 1} the
 * second, and so on, row by row as the sheet numbers its cells. A space is never drawn, it only advances. A character
 * the font lacks is drawn as its upper-case form if the font has it, so an upper-case font draws any text; otherwise as
 * {@code ?} if the font has it; otherwise it is not drawn and only advances. Text is one line; the width of a text is
 * its number of characters times the advance, times the scale.
 * </p>
 *
 * <p>
 * Each character drawn adds one entry to the command buffer: the texture of the sheet image, the source rectangle of
 * its cell, the position of its top-left corner, the scale, the tint and the layer of the font ({@link #setLayer(int)},
 * {@code 0} by default). The position of a text is its top edge and, depending on its {@link TextAlign}, its left edge,
 * its center or its right edge, in pixels of the logical frame relative to the viewport, Y down. A {@link CharSequence}
 * is read, never copied: a game writes numbers into a reused {@link StringBuilder} and draws it, so drawing allocates
 * nothing (ADR-0019).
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
    /** Cell of a character without glyph. */
    public static final int NO_GLYPH = -1;

    /** Character never drawn. */
    private static final char SPACE = ' ';
    /** Character drawn for a missing one, if the font has it. */
    private static final char QUESTION = '?';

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
     * Maps each character to its cell.
     *
     * @param characters The characters, in cell order.
     * @return The cells, by character code.
     * @throws IllegalArgumentException If a character is listed twice.
     */
    private static int[] createCells(String characters)
    {
        int max = 0;
        for (int i = 0; i < characters.length(); i++)
        {
            max = Math.max(max, characters.charAt(i));
        }
        final int[] cells = new int[max + 1];
        Arrays.fill(cells, NO_GLYPH);
        for (int i = 0; i < characters.length(); i++)
        {
            final char character = characters.charAt(i);
            if (cells[character] != NO_GLYPH)
            {
                throw new IllegalArgumentException("Character listed twice: " + character);
            }
            cells[character] = i;
        }
        return cells;
    }

    /** The sheet of the glyphs, owned by its acquirer. */
    private final SpriteSheet sheet;
    /** The horizontal advance of a character at scale {@code 1}, in pixels. */
    private final int advance;
    /** The cell of each character, by character code, {@link #NO_GLYPH} without glyph. */
    private final int[] cells;
    /** The cell of the character drawn for a missing one, {@link #NO_GLYPH} without it. */
    private final int missing;
    /** The layer of the commands. */
    private int layer;

    /**
     * Creates a font over a sheet.
     *
     * @param sheet The sheet of the glyphs (never {@code null}), one glyph per cell.
     * @param characters The character of each cell, in cell order (never {@code null}, not empty, each character once,
     *            at most one per cell of the sheet).
     * @param advance The horizontal advance of a character at scale {@code 1}, in pixels (positive).
     * @throws IllegalArgumentException If an argument is invalid.
     */
    public BitmapFont(SpriteSheet sheet, String characters, int advance)
    {
        ImageCache.checkNotNull(sheet, "Sheet");
        ImageCache.checkNotNull(characters, "Characters");
        if (characters.isEmpty() || characters.length() > sheet.getCellCount())
        {
            throw new IllegalArgumentException("Characters must be 1 to " + sheet.getCellCount() + ", not "
                                               + characters.length());
        }
        if (advance < 1)
        {
            throw new IllegalArgumentException("Advance not positive: " + advance);
        }
        this.sheet = sheet;
        this.advance = advance;
        cells = createCells(characters);
        missing = find(QUESTION);
    }

    /**
     * Returns the cell listed for a character.
     *
     * @param character The character.
     * @return The cell, {@link #NO_GLYPH} if not listed.
     */
    private int find(char character)
    {
        return character < cells.length ? cells[character] : NO_GLYPH;
    }

    /**
     * Returns the sheet of the glyphs.
     *
     * @return The sheet.
     */
    public SpriteSheet getSheet()
    {
        return sheet;
    }

    /**
     * Returns the horizontal advance of a character at scale {@code 1}.
     *
     * @return The advance, in pixels.
     */
    public int getAdvance()
    {
        return advance;
    }

    /**
     * Returns the height of a line at scale {@code 1}: the height of a cell.
     *
     * @return The height, in pixels.
     */
    public int getLineHeight()
    {
        return sheet.getCellHeight();
    }

    /**
     * Returns the cell drawn for a character: its own, else its upper-case form's, else the one of {@code ?}; a space
     * has none.
     *
     * @param character The character.
     * @return The cell index, {@link #NO_GLYPH} if the character is not drawn.
     */
    public int getGlyph(char character)
    {
        int cell = NO_GLYPH;
        if (character != SPACE)
        {
            cell = find(character);
            if (cell == NO_GLYPH)
            {
                cell = find(Character.toUpperCase(character));
            }
            if (cell == NO_GLYPH)
            {
                cell = missing;
            }
        }
        return cell;
    }

    /**
     * Returns the width of a text.
     *
     * @param text The text (never {@code null}).
     * @param scale The scale, a whole factor (positive).
     * @return The width in pixels: the number of characters times the advance, times the scale.
     * @throws IllegalArgumentException If the text is {@code null} or the scale is not positive.
     */
    public int getWidth(CharSequence text, int scale)
    {
        ImageCache.checkNotNull(text, "Text");
        checkScale(scale);
        return text.length() * advance * scale;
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
     * Draws a text: one render command per drawn character.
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
        final int step = advance * scale;
        for (int i = 0; i < text.length(); i++)
        {
            final int cell = getGlyph(text.charAt(i));
            if (cell != NO_GLYPH)
            {
                commands.add(texture,
                             sheet.getCellX(cell),
                             sheet.getCellY(cell),
                             sheet.getCellWidth(),
                             sheet.getCellHeight())
                        .position((float) (left + i * step), (float) y)
                        .scale((float) scale, (float) scale)
                        .tint(tint)
                        .layer(layer);
            }
        }
    }
}
