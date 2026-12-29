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

import com.b3dgs.lionengine.text.BidiLevels;
import com.b3dgs.lionengine.text.TextClusters;
import com.b3dgs.lionengine.text.TextDirection;

/**
 * The lines of a text laid out by a {@link TextBox} at scale {@code 1}: where each line starts and ends in the text and
 * how wide it is, by the rules of the box (breaks after spaces and at line ends, a word wider than the box broken,
 * trailing spaces not measured). The line arrays are allocated at construction; a layout allocates nothing.
 *
 * <p>
 * A paragraph that is not plain ({@link BitmapFont#isPlain}) is laid out whole first: its letters have the width they
 * have among their neighbours, and a line never ends between a letter and its marks. Each of its lines is then a
 * {@link GlyphLine}. A text with such a paragraph is kept, so that it is laid out again only when it changes.
 * </p>
 */
final class TextLayout
{
    /** Character of the break opportunities. */
    private static final char SPACE = ' ';
    /** Character ending a line. */
    private static final char LINE_FEED = '\n';
    /** Character dropped right before a line feed. */
    private static final char CARRIAGE_RETURN = '\r';

    /**
     * Returns the number of characters of the line end at an index.
     *
     * @param text The text.
     * @param index The index, inside the text.
     * @return {@code 1} for a {@code \n}, {@code 2} for a {@code \r} followed by a {@code \n}, {@code 0} otherwise.
     */
    private static int lineEnd(CharSequence text, int index)
    {
        final char character = text.charAt(index);
        int length = 0;
        if (character == LINE_FEED)
        {
            length = 1;
        }
        else if (character == CARRIAGE_RETURN && index + 1 < text.length() && text.charAt(index + 1) == LINE_FEED)
        {
            length = 2;
        }
        return length;
    }

    /** The font. */
    private final BitmapFont font;
    /** The first index of each line laid out. */
    private final int[] lineStarts;
    /** The index after the last character drawn of each line laid out. */
    private final int[] lineEnds;
    /** The width of each line laid out, at scale {@code 1}. */
    private final int[] lineWidths;
    /** The lines with their glyphs, {@code null} for those never used. */
    private final GlyphLine[] glyphLines;
    /** Whether each line laid out has its glyphs. */
    private final boolean[] shaped;
    /** The paragraph being laid out, when it is not plain. */
    private final GlyphLine paragraph = new GlyphLine();
    /** The order of the characters of this paragraph, {@code null} for a plain one. */
    private BidiLevels levels;
    /** The index after the last character of the paragraph being laid out. */
    private int paragraphEnd;
    /** The last text laid out, unless its paragraphs are plain. */
    private final KeptText kept = new KeptText();
    /** The number of lines of the last layout. */
    private int count;
    /** The width of the widest line of the last layout, at scale {@code 1}. */
    private int widest;
    /** The index where the line after the last layout would start. */
    private int end;
    /** Line being laid out: the pen position after the last character, at scale {@code 1}. */
    private int pen;
    /** Line being laid out: the glyph of the last character, {@link BitmapFont#NO_GLYPH} for none. */
    private int previous;
    /** Line being laid out: the glyph of the character being added. */
    private int advancing;
    /** Line being laid out: its width without its trailing spaces, at scale {@code 1}. */
    private int filled;
    /** Line being laid out: the index after its last character that is not a space. */
    private int drawnEnd;
    /** Line being laid out: the first index of the word being added. */
    private int wordStart;
    /** Line being laid out: {@code true} once a space follows its last character that is not a space. */
    private boolean afterSpace;
    /** Line being laid out: {@code true} if a word precedes the word being added. */
    private boolean hasBreak;
    /** Line being laid out: the value of {@link #drawnEnd} before the word being added. */
    private int breakEnd;
    /** Line being laid out: the value of {@link #filled} before the word being added. */
    private int breakWidth;
    /** Line being laid out: the index where the next line starts, once the line is full. */
    private int next;

    /**
     * Creates the lines of a box.
     *
     * @param font The font, not {@code null}.
     * @param capacity The most lines of a layout, positive.
     */
    TextLayout(BitmapFont font, int capacity)
    {
        this.font = font;
        lineStarts = new int[capacity];
        lineEnds = new int[capacity];
        lineWidths = new int[capacity];
        glyphLines = new GlyphLine[capacity];
        shaped = new boolean[capacity];
    }

    /**
     * Lays out a text from an index into the line arrays.
     *
     * @param text The text, not {@code null}.
     * @param start The first index, from {@code 0} to the length of the text.
     * @param limit The widest line at scale {@code 1}, in pixels.
     * @param lines The most lines laid out, from {@code 1} to the capacity.
     * @param direction The direction of the paragraphs, not {@code null}.
     */
    void layout(CharSequence text, int start, int limit, int lines, TextDirection direction)
    {
        if (!kept.isSame(text, start, limit, lines, direction))
        {
            count = 0;
            widest = 0;
            paragraphEnd = -1;
            boolean plain = true;
            int index = start;
            while (index < text.length() && count < lines)
            {
                if (index > paragraphEnd)
                {
                    openParagraph(text, index, direction);
                    plain &= levels == null;
                }
                index = layoutLine(text, index, limit);
                widest = Math.max(widest, lineWidths[count]);
                count++;
            }
            end = index;
            kept.keep(plain ? "" : text, start, limit, lines, direction);
        }
    }

    /**
     * Lays out the paragraph of a line, unless it is plain.
     *
     * @param text The text.
     * @param index The first index of the line, which may be inside the paragraph for the first line.
     * @param direction The direction asked for.
     */
    private void openParagraph(CharSequence text, int index, TextDirection direction)
    {
        int first = index;
        while (first > 0 && text.charAt(first - 1) != LINE_FEED)
        {
            first--;
        }
        paragraphEnd = index;
        while (paragraphEnd < text.length() && lineEnd(text, paragraphEnd) == 0)
        {
            paragraphEnd++;
        }
        levels = null;
        if (!font.isPlain(text, first, paragraphEnd, direction))
        {
            levels = paragraph.layout(font, text, first, paragraphEnd, direction);
        }
    }

    /**
     * Returns the most lines of a layout.
     *
     * @return The capacity.
     */
    int getCapacity()
    {
        return lineStarts.length;
    }

    /**
     * Returns the number of lines of the last layout.
     *
     * @return The number of lines.
     */
    int getCount()
    {
        return count;
    }

    /**
     * Returns the width of the widest line of the last layout, at scale {@code 1}.
     *
     * @return The width, in pixels, {@code 0} without line.
     */
    int getWidest()
    {
        return widest;
    }

    /**
     * Returns the index where the line after the last layout would start.
     *
     * @return The index.
     */
    int getEnd()
    {
        return end;
    }

    /**
     * Returns the first index of a line of the last layout.
     *
     * @param line The line, from {@code 0} to {@link #getCount()} excluded.
     * @return The index of its first character.
     */
    int getStart(int line)
    {
        return lineStarts[line];
    }

    /**
     * Returns the index after the last character drawn of a line of the last layout: its trailing spaces and its line
     * end are not included.
     *
     * @param line The line, from {@code 0} to {@link #getCount()} excluded.
     * @return The index.
     */
    int getStop(int line)
    {
        return lineEnds[line];
    }

    /**
     * Returns the width of a line of the last layout, at scale {@code 1}.
     *
     * @param line The line, from {@code 0} to {@link #getCount()} excluded.
     * @return The width, in pixels.
     */
    int getWidth(int line)
    {
        return lineWidths[line];
    }

    /**
     * Returns the glyphs of a line of the last layout.
     *
     * @param line The line, from {@code 0} to {@link #getCount()} excluded.
     * @return The glyphs, {@code null} for a line of a plain paragraph.
     */
    GlyphLine getLine(int line)
    {
        return shaped[line] ? glyphLines[line] : null;
    }

    /**
     * Lays out one line into the line arrays at {@link #count}.
     *
     * @param text The text.
     * @param lineStart The first index of the line, inside the text.
     * @param limit The widest line at scale {@code 1}, in pixels.
     * @return The index where the next line starts.
     */
    private int layoutLine(CharSequence text, int lineStart, int limit)
    {
        pen = 0;
        previous = BitmapFont.NO_GLYPH;
        filled = 0;
        drawnEnd = lineStart;
        wordStart = lineStart;
        afterSpace = false;
        hasBreak = false;
        next = -1;
        int index = lineStart;
        while (next < 0)
        {
            if (index >= text.length())
            {
                next = text.length();
            }
            else if (lineEnd(text, index) > 0)
            {
                next = index + lineEnd(text, index);
            }
            else if (text.charAt(index) == SPACE)
            {
                addSpace(text, index);
                index = getNext(text, index);
            }
            else if (addCharacter(text, index, lineStart, limit))
            {
                index = getNext(text, index);
            }
        }
        lineStarts[count] = lineStart;
        lineEnds[count] = drawnEnd;
        shaped[count] = levels != null;
        if (levels == null)
        {
            lineWidths[count] = filled;
        }
        else
        {
            lineWidths[count] = shape(text, lineStart);
        }
        return next;
    }

    /**
     * Lays out the glyphs of the line at {@link #count}.
     *
     * @param text The text.
     * @param lineStart The first index of the line.
     * @return The width of the line.
     */
    private int shape(CharSequence text, int lineStart)
    {
        if (glyphLines[count] == null)
        {
            glyphLines[count] = new GlyphLine();
        }
        final GlyphLine line = glyphLines[count];
        line.layout(font, text, lineStart, drawnEnd, levels);
        return line.getWidth();
    }

    /**
     * Returns the index after a character, and after its marks in a paragraph that is not plain.
     *
     * @param text The text.
     * @param index The index of the character.
     * @return The next index.
     */
    private int getNext(CharSequence text, int index)
    {
        final int after;
        if (levels == null)
        {
            after = index + BitmapFont.units(text, index);
        }
        else
        {
            after = Math.min(paragraphEnd, TextClusters.getNext(text, index));
        }
        return after;
    }

    /**
     * Returns how much a character moves the pen, and keeps its glyph for the next one.
     *
     * @param text The text.
     * @param index The index of the character.
     * @return The pixels at scale {@code 1}.
     */
    private int getAdvance(CharSequence text, int index)
    {
        final int advance;
        if (levels == null)
        {
            advancing = font.resolve(text.charAt(index));
            advance = font.getKerning(previous, advancing) + font.getGlyphAdvance(advancing);
        }
        else
        {
            advance = paragraph.getClusterWidth(index);
        }
        return advance;
    }

    /**
     * Adds a space to the line being laid out: it moves the pen, but not the width of the line.
     *
     * @param text The text.
     * @param index The index of the space.
     */
    private void addSpace(CharSequence text, int index)
    {
        pen += getAdvance(text, index);
        previous = advancing;
        afterSpace = true;
    }

    /**
     * Adds a character that is not a space to the line being laid out, if it fits; otherwise ends the line at the
     * break before its word, or before it when its word is the first of the line.
     *
     * @param text The text.
     * @param index The index of the character.
     * @param lineStart The first index of the line.
     * @param limit The widest line at scale {@code 1}, in pixels.
     * @return {@code true} if added, {@code false} if the line ended ({@link #next} set).
     */
    private boolean addCharacter(CharSequence text, int index, int lineStart, int limit)
    {
        if (afterSpace)
        {
            hasBreak = drawnEnd > lineStart;
            breakEnd = drawnEnd;
            breakWidth = filled;
            wordStart = index;
            afterSpace = false;
        }
        final int advanced = pen + getAdvance(text, index);
        final boolean added = advanced <= limit || index == lineStart;
        if (added)
        {
            pen = advanced;
            filled = advanced;
            previous = advancing;
            drawnEnd = getNext(text, index);
        }
        else if (hasBreak)
        {
            filled = breakWidth;
            drawnEnd = breakEnd;
            next = wordStart;
        }
        else
        {
            next = index;
        }
        return added;
    }
}
