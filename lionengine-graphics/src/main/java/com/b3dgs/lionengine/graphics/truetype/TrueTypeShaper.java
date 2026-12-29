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
package com.b3dgs.lionengine.graphics.truetype;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.GlyphRun;
import com.b3dgs.lionengine.graphics.TextShaper;

/**
 * Chooses and places the glyphs of the Arabic, Hebrew and Devanagari scripts with the rules of a font, in whole pixels
 * at the size of the font.
 */
final class TrueTypeShaper implements TextShaper
{
    /** Longest chain of marks on marks. */
    private static final int LONGEST = 64;

    /** The rules. */
    private final FontScripts scripts;
    /** The numbers of the glyphs. */
    private final GlyphMap numbers;
    /** The pixels per unit of the font. */
    private final double scale;
    /** The glyphs of a part. */
    private final ShapeBuffer buffer = new ShapeBuffer();
    /** The position of each glyph of the part, in pixels. */
    private int[] pens = new int[0];

    /**
     * Creates a shaper.
     *
     * @param scripts The rules.
     * @param numbers The numbers of the glyphs in the font built.
     * @param scale The pixels per unit of the font.
     */
    TrueTypeShaper(FontScripts scripts, GlyphMap numbers, double scale)
    {
        super();

        this.scripts = scripts;
        this.numbers = numbers;
        this.scale = scale;
    }

    @Override
    public boolean isShaped(char character)
    {
        return scripts.has(character);
    }

    @Override
    public void shape(CharSequence text, int start, int end, boolean rightToLeft, GlyphRun run)
    {
        int index = rightToLeft ? end : start;
        while (rightToLeft ? index > start : index < end)
        {
            final int edge = rightToLeft ? getStart(text, start, index) : getEnd(text, index, end);
            shapeScript(text, Math.min(index, edge), Math.max(index, edge), rightToLeft, run);
            index = edge;
        }
    }

    /**
     * Returns the end of the characters of one script.
     *
     * @param text The text.
     * @param start The first index.
     * @param limit The greatest end.
     * @return The index after the last character of the script.
     */
    private static int getEnd(CharSequence text, int start, int limit)
    {
        int script = FontScripts.NONE;
        int index = start;
        while (index < limit)
        {
            final int next = FontScripts.getScript(text.charAt(index));
            if (script != FontScripts.NONE && next != FontScripts.NONE && next != script)
            {
                break;
            }
            script = next == FontScripts.NONE ? script : next;
            index++;
        }
        return index;
    }

    /**
     * Returns the start of the characters of one script.
     *
     * @param text The text.
     * @param limit The least start.
     * @param end The index after the last character.
     * @return The index of the first character of the script.
     */
    private static int getStart(CharSequence text, int limit, int end)
    {
        int start = limit;
        int next = getEnd(text, start, end);
        while (next < end)
        {
            start = next;
            next = getEnd(text, start, end);
        }
        return start;
    }

    /**
     * Adds the glyphs of a part of one script.
     *
     * @param text The text.
     * @param start The first index.
     * @param end The index after the last character.
     * @param rightToLeft {@code true} if the first character is at the right.
     * @param run The run the glyphs are added to.
     */
    private void shapeScript(CharSequence text, int start, int end, boolean rightToLeft, GlyphRun run)
    {
        int script = FontScripts.NONE;
        buffer.clear(rightToLeft);
        for (int i = start; i < end; i++)
        {
            buffer.add(text.charAt(i), i);
            script = Math.max(script, FontScripts.getScript(text.charAt(i)));
        }
        if (script != FontScripts.NONE)
        {
            scripts.get(script).shape(buffer);
            write(rightToLeft, run);
        }
    }

    /**
     * Adds the glyphs of the part, in whole pixels: each mark is placed from the pixel of its letter.
     *
     * @param rightToLeft {@code true} if the first glyph is at the right.
     * @param run The run the glyphs are added to.
     */
    private void write(boolean rightToLeft, GlyphRun run)
    {
        final int count = buffer.getLength();
        if (pens.length < count)
        {
            pens = new int[count * 2];
        }
        int pen = 0;
        for (int i = 0; i < count; i++)
        {
            final int glyph = rightToLeft ? count - 1 - i : i;
            pens[glyph] = pen;
            pen += round(buffer.get(glyph, ShapeBuffer.ADVANCE));
        }
        for (int i = 0; i < count; i++)
        {
            final int glyph = rightToLeft ? count - 1 - i : i;
            if (!GlyphPlacer.isInvisible(buffer, glyph))
            {
                final int number = numbers.get(buffer.get(glyph, ShapeBuffer.GLYPH));
                run.add(number == GlyphMap.NONE ? BitmapFont.NO_GLYPH : number,
                        buffer.get(glyph, ShapeBuffer.CLUSTER),
                        getLeft(glyph) - pens[glyph],
                        -round(buffer.get(glyph, ShapeBuffer.Y)),
                        round(buffer.get(glyph, ShapeBuffer.ADVANCE)));
            }
        }
    }

    /**
     * Returns the position a glyph is drawn at.
     *
     * @param glyph The glyph.
     * @return The position from the start of the part, in pixels.
     */
    private int getLeft(int glyph)
    {
        int index = glyph;
        int offset = buffer.get(index, ShapeBuffer.X);
        for (int i = 0; isOnGlyph(index) && i < LONGEST; i++)
        {
            index += buffer.get(index, ShapeBuffer.PARENT);
            offset += buffer.get(index, ShapeBuffer.X);
        }
        return pens[index] + round(offset);
    }

    /**
     * Tells whether a glyph is a mark on another one.
     *
     * @param glyph The glyph.
     * @return {@code true} if it is.
     */
    private boolean isOnGlyph(int glyph)
    {
        return buffer.get(glyph, ShapeBuffer.LINK) == ShapeBuffer.MARK_LINK
               && buffer.get(glyph, ShapeBuffer.PARENT) != 0;
    }

    /**
     * Rounds a measure to the nearest whole pixel.
     *
     * @param value The measure, in units of the font.
     * @return The pixels.
     */
    private int round(int value)
    {
        return GlyphPictures.round(value * scale);
    }
}
