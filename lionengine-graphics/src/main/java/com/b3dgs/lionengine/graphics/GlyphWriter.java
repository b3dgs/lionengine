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

import com.b3dgs.lionengine.text.BidiLevels;

/**
 * Writes the glyphs of a part of a line that is read in one direction: the pictures, the letters of the shaper of the
 * font, and the other characters, one glyph each.
 */
final class GlyphWriter
{
    /** The space, never drawn. */
    private static final char SPACE = ' ';
    /** Kind of the characters drawn by the shaper. */
    private static final int SHAPED = Integer.MIN_VALUE;
    /** Kind of a character never drawn. */
    private static final int IGNORED = SHAPED + 1;
    /** Kind of a character drawn by the font. */
    private static final int PLAIN = IGNORED + 1;
    /** Pieces of the first part without new arrays. */
    private static final int CAPACITY = 32;

    /** The glyphs. */
    private final GlyphRun run;
    /** The font. */
    private BitmapFont font;
    /** The kind of each piece, its cell for a picture. */
    private int[] kinds = new int[CAPACITY];
    /** The first index of each piece. */
    private int[] starts = new int[CAPACITY];
    /** The index after each piece. */
    private int[] ends = new int[CAPACITY];
    /** The number of pieces. */
    private int count;
    /** The glyph before the next one, {@link BitmapFont#NO_GLYPH} for none. */
    private int previous;

    /**
     * Creates a writer.
     *
     * @param run The run the glyphs are added to.
     */
    GlyphWriter(GlyphRun run)
    {
        super();

        this.run = run;
    }

    /**
     * Writes the glyphs of a part.
     *
     * @param font The font.
     * @param text The text.
     * @param start The first index.
     * @param end The index after the last character.
     * @param rightToLeft {@code true} if the first character is at the right.
     */
    void write(BitmapFont font, CharSequence text, int start, int end, boolean rightToLeft)
    {
        this.font = font;
        count = 0;
        previous = BitmapFont.NO_GLYPH;
        int index = start;
        while (index < end)
        {
            index = addPiece(text, index, end);
        }
        for (int i = 0; i < count; i++)
        {
            writePiece(text, rightToLeft ? count - 1 - i : i, rightToLeft);
        }
    }

    /**
     * Adds the piece that starts at an index.
     *
     * @param text The text.
     * @param index The index.
     * @param limit The last index.
     * @return The index after it.
     */
    private int addPiece(CharSequence text, int index, int limit)
    {
        final TextPictures pictures = font.getPictures();
        final char character = text.charAt(index);
        final int cell = pictures == null || character < TextPictures.FIRST ? -1 : pictures.find(text, index, limit);
        int end = index + 1;
        final int kind;
        if (cell >= 0)
        {
            kind = cell;
            end = pictures.getEnd();
        }
        else if (font.isShaped(character))
        {
            kind = SHAPED;
            while (end < limit && font.isShaped(text.charAt(end)))
            {
                end++;
            }
        }
        else if (BitmapFont.isIgnored(character))
        {
            kind = IGNORED;
        }
        else
        {
            kind = PLAIN;
            end = Math.min(limit, index + BitmapFont.units(text, index));
        }
        if (count == kinds.length)
        {
            kinds = Arrays.copyOf(kinds, count * 2);
            starts = Arrays.copyOf(starts, count * 2);
            ends = Arrays.copyOf(ends, count * 2);
        }
        kinds[count] = kind;
        starts[count] = index;
        ends[count] = end;
        count++;
        return end;
    }

    /**
     * Writes the glyphs of a piece.
     *
     * @param text The text.
     * @param piece The piece.
     * @param rightToLeft {@code true} if the first character is at the right.
     */
    private void writePiece(CharSequence text, int piece, boolean rightToLeft)
    {
        final int start = starts[piece];
        final int kind = kinds[piece];
        if (kind == PLAIN)
        {
            final char character = text.charAt(start);
            writeCharacter(rightToLeft ? BidiLevels.getMirror(character) : character, start);
        }
        else if (kind == SHAPED)
        {
            font.getShaper().shape(text, start, ends[piece], rightToLeft, run);
            previous = BitmapFont.NO_GLYPH;
        }
        else if (kind >= 0)
        {
            final SpriteSheet sheet = font.getPictures().getSheet();
            final int width = sheet.getCellOffsetX(kind) + sheet.getCellWidth(kind);
            run.add(BitmapFont.toGlyph(kind), start, 0, 0, width);
            previous = BitmapFont.NO_GLYPH;
        }
    }

    /**
     * Writes the glyph of a character of the font.
     *
     * @param character The character.
     * @param index Its index in the text.
     */
    private void writeCharacter(char character, int index)
    {
        final int glyph = font.resolve(character);
        final int amount = font.getKerning(previous, glyph);
        if (amount != 0)
        {
            run.space(amount);
        }
        run.add(character == SPACE ? BitmapFont.NO_GLYPH : glyph, index, 0, 0, font.getGlyphAdvance(glyph));
        previous = glyph;
    }
}
