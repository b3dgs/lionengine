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
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.text.BidiLevels;
import com.b3dgs.lionengine.text.TextClusters;
import com.b3dgs.lionengine.text.TextDirection;

/**
 * One line of text laid out: its glyphs in the order they are drawn, whatever the directions of its parts, where a
 * caret stands before each character, and which character is at a position (REQ-TEXT-007, REQ-TEXT-009, ADR-0607).
 *
 * <p>
 * A text drawn by a {@link BitmapFont} or a {@link TextBox} needs none: they lay out their lines themselves. It is for
 * what edits or points at a text, such as a text field.
 * </p>
 *
 * <p>
 * Positions are pixels at scale {@code 1} from the left edge of the line. An index is the one of a {@code char} of the
 * text. A caret stands at the side a character starts from: its left side in a part read from left to right, its right
 * side in one read from right to left; the letters drawn as one glyph share its width. At the end of the text, the
 * caret stands at the end of the line in the direction of the text.
 * </p>
 *
 * <p>
 * Laying out the same text again with the same font and direction does nothing. The line grows with the longest text,
 * then allocates nothing. Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class GlyphLine
{
    /** Characters of the first line without new arrays. */
    private static final int CAPACITY = 64;
    /** Position of a character without glyph. */
    private static final int NONE = Integer.MIN_VALUE;

    /** The order of the characters, when the line is a whole paragraph. */
    private final BidiLevels own = new BidiLevels();
    /** The glyphs. */
    private final GlyphRun run = new GlyphRun();
    /** The writer of the glyphs. */
    private final GlyphWriter writer = new GlyphWriter(run);
    /** The font, {@code null} before the first line. */
    private BitmapFont font;
    /** The direction asked for. */
    private TextDirection direction = TextDirection.AUTO;
    /** The characters of the line. */
    private char[] characters = new char[CAPACITY];
    /** The position of the start of each character, then of the end of the line. */
    private int[] starts = new int[CAPACITY];
    /** The position of the end of each character. */
    private int[] ends = new int[CAPACITY];
    /** The left edges of the parts selected. */
    private int[] lefts = new int[CAPACITY];
    /** The right edges of the parts selected. */
    private int[] rights = new int[CAPACITY];
    /** The index of the line in its text. */
    private int origin;
    /** The number of characters. */
    private int length;
    /** The width of the line. */
    private int width;
    /** {@code true} if the text is read from right to left. */
    private boolean rightToLeft;

    /**
     * Creates an empty line.
     *
     * @since 11.0.0
     */
    public GlyphLine()
    {
        super();
    }

    /**
     * Lays out a text.
     *
     * @param font The font (never {@code null}).
     * @param text The text, one line (never {@code null}); read, not kept.
     * @param direction The direction of the text (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @since 11.0.0
     */
    public void layout(BitmapFont font, CharSequence text, TextDirection direction)
    {
        Checks.notNull(font, "Font");
        Checks.notNull(text, "Text");
        Checks.notNull(direction, "Direction");
        if (!isSame(font, text, direction))
        {
            layout(font, text, 0, text.length(), direction);
        }
    }

    /**
     * Lays out a paragraph of a text.
     *
     * @param font The font.
     * @param text The text.
     * @param start The first index of the paragraph.
     * @param end The index after its last character.
     * @param direction The direction of the paragraph.
     * @return The order of the characters of the paragraph, valid until the next layout.
     */
    BidiLevels layout(BitmapFont font, CharSequence text, int start, int end, TextDirection direction)
    {
        own.resolve(text, start, end, direction);
        layout(font, text, start, end, own);
        this.direction = direction;
        return own;
    }

    /**
     * Lays out a line of a paragraph.
     *
     * @param font The font.
     * @param text The text.
     * @param start The first index of the line.
     * @param end The index after its last character.
     * @param levels The order of the characters of the paragraph.
     */
    void layout(BitmapFont font, CharSequence text, int start, int end, BidiLevels levels)
    {
        this.font = font;
        origin = start;
        length = end - start;
        rightToLeft = levels.isRightToLeft();
        width = 0;
        grow();
        for (int i = 0; i < length; i++)
        {
            characters[i] = text.charAt(start + i);
        }
        levels.order(start, end);
        run.clear();
        for (int part = 0; part < levels.getCount(); part++)
        {
            final int first = run.getCount();
            writer.write(font, text, levels.getStart(part), levels.getEnd(part), levels.isRightToLeft(part));
            place(text, levels, part, first);
        }
        starts[length] = rightToLeft ? 0 : width;
    }

    /**
     * Tells whether a text is the one laid out.
     *
     * @param otherFont The font.
     * @param text The text.
     * @param otherDirection The direction.
     * @return {@code true} if it is.
     */
    boolean isSame(BitmapFont otherFont, CharSequence text, TextDirection otherDirection)
    {
        boolean same = font == otherFont && direction == otherDirection && text.length() == length && origin == 0;
        for (int i = 0; i < length && same; i++)
        {
            same = text.charAt(i) == characters[i];
        }
        return same;
    }

    /**
     * Makes room for the characters.
     */
    private void grow()
    {
        if (length >= characters.length)
        {
            final int size = length * 2;
            characters = new char[size];
            starts = new int[size];
            ends = new int[size];
            lefts = new int[size];
            rights = new int[size];
        }
    }

    /**
     * Places the characters of a part from its glyphs.
     *
     * @param text The text.
     * @param levels The order of the characters.
     * @param part The part.
     * @param firstGlyph The first glyph of the part.
     */
    private void place(CharSequence text, BidiLevels levels, int part, int firstGlyph)
    {
        final int start = levels.getStart(part);
        final int end = levels.getEnd(part);
        final int left = width;
        Arrays.fill(starts, start - origin, end - origin, NONE);
        for (int i = firstGlyph; i < run.getCount(); i++)
        {
            final int index = run.getIndex(i) - origin;
            final int next = width + run.getAdvance(i);
            final boolean known = starts[index] != NONE;
            starts[index] = known ? Math.min(starts[index], width) : width;
            ends[index] = known ? Math.max(ends[index], next) : next;
            width = next;
        }
        shareAll(text, start, end, levels.isRightToLeft(part), levels.isRightToLeft(part) ? width : left);
    }

    /**
     * Shares the width of the glyphs of a part between its letters.
     *
     * @param text The text.
     * @param start The first index of the part.
     * @param end The index after its last character.
     * @param turned {@code true} if the part is read from right to left.
     * @param from The side the part starts from.
     */
    private void shareAll(CharSequence text, int start, int end, boolean turned, int from)
    {
        int edge = from;
        int index = start;
        while (index < end)
        {
            int count = 1;
            int next = joinCluster(text, index, end);
            while (next < end && isInside(next))
            {
                joinCluster(text, next, end);
                next = Math.min(end, TextClusters.getNext(text, next));
                count++;
            }
            edge = share(text, index, next, turned ? -count : count, edge);
            index = next;
        }
    }

    /**
     * Tells whether a character is drawn with the ones before it.
     *
     * @param index The index of the character.
     * @return {@code true} if it has no glyph although it is not one that is never drawn.
     */
    private boolean isInside(int index)
    {
        return starts[index - origin] == NONE && !BitmapFont.isIgnored(characters[index - origin]);
    }

    /**
     * Joins the places of the characters between which no caret stands: a letter and its marks.
     *
     * @param text The text.
     * @param index The index of the first one.
     * @param limit The last index.
     * @return The index after the last one.
     */
    private int joinCluster(CharSequence text, int index, int limit)
    {
        final int next = Math.min(limit, TextClusters.getNext(text, index));
        final int first = index - origin;
        for (int i = first + 1; i < next - origin; i++)
        {
            if (starts[first] == NONE)
            {
                starts[first] = starts[i];
                ends[first] = ends[i];
            }
            else if (starts[i] != NONE)
            {
                starts[first] = Math.min(starts[first], starts[i]);
                ends[first] = Math.max(ends[first], ends[i]);
            }
        }
        return next;
    }

    /**
     * Shares the width of a glyph between the letters it is drawn for.
     *
     * @param text The text.
     * @param start The index of the first letter.
     * @param end The index after the last one.
     * @param count The number of letters, negative if they are read from right to left.
     * @param edge The end of the letters before them.
     * @return The end of the letters.
     */
    private int share(CharSequence text, int start, int end, int count, int edge)
    {
        final int first = start - origin;
        final int left = starts[first] == NONE ? edge : starts[first];
        final int size = starts[first] == NONE ? 0 : ends[first] - left;
        final int from = count > 0 ? left : left + size;
        int index = start;
        for (int i = 0; index < end; i++)
        {
            final int next = Math.min(end, TextClusters.getNext(text, index));
            Arrays.fill(starts, index - origin, next - origin, from + size * i / count);
            Arrays.fill(ends, index - origin, next - origin, from + size * (i + 1) / count);
            index = next;
        }
        return ends[end - 1 - origin];
    }

    /**
     * Returns the number of {@code char} of the text.
     *
     * @return The length of the text.
     * @since 11.0.0
     */
    public int getLength()
    {
        return length;
    }

    /**
     * Returns the width of the line.
     *
     * @return The width, in pixels at scale {@code 1}.
     * @since 11.0.0
     */
    public int getWidth()
    {
        return width;
    }

    /**
     * Tells whether the text is read from right to left.
     *
     * @return {@code true} if its first character is at the right.
     * @since 11.0.0
     */
    public boolean isRightToLeft()
    {
        return rightToLeft;
    }

    /**
     * Returns the position of the caret before a character.
     *
     * @param index The index of the character, the length of the text for the caret at its end.
     * @return The position, in pixels at scale {@code 1} from the left edge of the line.
     * @throws IllegalArgumentException If the index is outside the text.
     * @since 11.0.0
     */
    public int getCaretX(int index)
    {
        check(index);
        return starts[index];
    }

    /**
     * Returns the width of a character, with its marks.
     *
     * @param index The index of its first {@code char} in the text.
     * @return The width.
     */
    int getClusterWidth(int index)
    {
        return Math.abs(ends[index - origin] - starts[index - origin]);
    }

    /**
     * Checks an index.
     *
     * @param index The index.
     */
    private void check(int index)
    {
        if (index < 0 || index > length)
        {
            throw new IllegalArgumentException("Index outside 0 to " + length + ": " + index);
        }
    }

    /**
     * Returns the index of the caret nearest to a position: before a character on the half it starts from, after it on
     * the other one. Off the line, the start or the end of the text.
     *
     * @param x The position, in pixels at scale {@code 1} from the left edge of the line.
     * @return The index, from {@code 0} to the length of the text.
     * @since 11.0.0
     */
    public int getIndexAt(double x)
    {
        int index = 0;
        while (index < length && !isAt(index, x))
        {
            index++;
        }
        final int found;
        if (index == length)
        {
            found = x < 0 == rightToLeft ? length : 0;
        }
        else
        {
            final boolean second = x >= (starts[index] + ends[index]) / 2.0;
            found = second == starts[index] < ends[index] ? getNext(index) : index;
        }
        return found;
    }

    /**
     * Tells whether a character is at a position.
     *
     * @param index The index of the character.
     * @param x The position.
     * @return {@code true} if it is.
     */
    private boolean isAt(int index, double x)
    {
        return x >= Math.min(starts[index], ends[index]) && x < Math.max(starts[index], ends[index]);
    }

    /**
     * Returns the index after a character and those of the same place.
     *
     * @param index The index of the character.
     * @return The index.
     */
    private int getNext(int index)
    {
        int next = index + 1;
        while (next < length && starts[next] == starts[index] && ends[next] == ends[index])
        {
            next++;
        }
        return next;
    }

    /**
     * Finds the parts of the line that a range of characters covers: several when the range holds the two directions.
     *
     * @param from The index of the first character.
     * @param to The index after the last one.
     * @return The number of parts, for {@link #getLeft(int)} and {@link #getRight(int)}, valid until the next call.
     * @throws IllegalArgumentException If an index is outside the text.
     * @since 11.0.0
     */
    public int select(int from, int to)
    {
        check(from);
        check(to);
        int count = 0;
        for (int i = from; i < to; i++)
        {
            final int left = Math.min(starts[i], ends[i]);
            final int right = Math.max(starts[i], ends[i]);
            if (count > 0 && left <= rights[count - 1] && right >= lefts[count - 1])
            {
                lefts[count - 1] = Math.min(lefts[count - 1], left);
                rights[count - 1] = Math.max(rights[count - 1], right);
            }
            else
            {
                lefts[count] = left;
                rights[count] = right;
                count++;
            }
        }
        return count;
    }

    /**
     * Returns the left edge of a part selected.
     *
     * @param part The part, from {@code 0} to the number {@link #select(int, int)} returned, excluded.
     * @return The position, in pixels at scale {@code 1} from the left edge of the line.
     * @since 11.0.0
     */
    public int getLeft(int part)
    {
        return lefts[part];
    }

    /**
     * Returns the right edge of a part selected.
     *
     * @param part The part, from {@code 0} to the number {@link #select(int, int)} returned, excluded.
     * @return The position, in pixels at scale {@code 1} from the left edge of the line.
     * @since 11.0.0
     */
    public int getRight(int part)
    {
        return rights[part];
    }

    /**
     * Draws the line, one render command per glyph.
     *
     * @param commands The command buffer of the frame (never {@code null}).
     * @param x The left edge of the line, whatever the alignment of the style, in logical-frame pixels.
     * @param y The top edge of the line, in logical-frame pixels, Y down.
     * @param style The scale, the tint and the layer (never {@code null}).
     * @throws IllegalArgumentException If an argument is invalid.
     * @throws IllegalStateException If the image of the font is released.
     * @since 11.0.0
     */
    public void draw(CommandBuffer commands, double x, double y, TextStyle style)
    {
        draw(commands, x, y, style, 0, width);
    }

    /**
     * Draws the glyphs of the line that stand whole between two positions.
     *
     * @param commands The command buffer of the frame (never {@code null}).
     * @param x The left edge of the line, whatever the alignment of the style, in logical-frame pixels.
     * @param y The top edge of the line, in logical-frame pixels, Y down.
     * @param style The scale, the tint and the layer (never {@code null}).
     * @param from The first position, in pixels at scale {@code 1} from the left edge of the line.
     * @param to The last position.
     * @throws IllegalArgumentException If an argument is invalid.
     * @throws IllegalStateException If the image of the font is released.
     * @since 11.0.0
     */
    public void draw(CommandBuffer commands, double x, double y, TextStyle style, int from, int to)
    {
        Checks.notNull(commands, "Commands");
        Checks.notNull(style, "Style");
        Checks.finite(x, y, "Position");
        int pen = 0;
        for (int i = 0; i < run.getCount(); i++)
        {
            final int next = pen + run.getAdvance(i);
            final int glyph = run.getGlyph(i);
            if (glyph != BitmapFont.NO_GLYPH && pen >= from && next <= to)
            {
                final int scale = style.getScale();
                font.drawGlyph(commands,
                               glyph,
                               x + (pen + run.getOffsetX(i)) * scale,
                               y + run.getOffsetY(i) * scale,
                               style);
            }
            pen = next;
        }
    }
}
