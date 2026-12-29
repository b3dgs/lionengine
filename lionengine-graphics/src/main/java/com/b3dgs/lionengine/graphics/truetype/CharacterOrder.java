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

import java.util.BitSet;

/**
 * Puts the marks of the letters in one order, whatever the order they were typed in, and uses the letters that the font
 * has with their mark already.
 */
final class CharacterOrder
{
    /** Values of a letter with its mark: the letter with the mark, the letter, the mark. */
    private static final int ITEM = 3;
    /** Most marks of a letter that are put in order. */
    private static final int LONGEST = 32;

    /** The font. */
    private final ShapeFont font;
    /** The letters taken apart, {@link #ITEM} values each. */
    private final int[] parts;
    /** The letters put together, {@link #ITEM} values each. */
    private final int[] wholes;
    /** {@code true} to take apart the letters without other mark too. */
    private final boolean always;

    /**
     * Creates an order.
     *
     * @param font The font.
     * @param parts The letters taken apart: the letter with its mark, the letter, the mark.
     * @param wholes The letters put together: the letter with its mark, the letter, the mark.
     * @param always {@code true} to take apart the letters without other mark too.
     */
    CharacterOrder(ShapeFont font, int[] parts, int[] wholes, boolean always)
    {
        super();

        this.font = font;
        this.parts = parts.clone();
        this.wholes = wholes.clone();
        this.always = always;
    }

    /**
     * Orders the marks of a text.
     *
     * @param buffer The characters; their class is in the column of the category.
     * @param action What the script does to the marks of a letter once they are in order.
     */
    void apply(ShapeBuffer buffer, MarkAction action)
    {
        takeApart(buffer);
        for (int i = 0; i < buffer.getLength(); i++)
        {
            buffer.set(i, ShapeBuffer.CATEGORY, LetterClasses.getOrder(buffer.get(i, ShapeBuffer.CODE)));
        }
        int start = 0;
        while (start < buffer.getLength())
        {
            int end = start;
            while (end < buffer.getLength() && buffer.get(end, ShapeBuffer.CATEGORY) != 0)
            {
                end++;
            }
            if (end > start && end - start <= LONGEST)
            {
                sort(buffer, start, end);
                action.run(buffer, start, end);
            }
            start = end + 1;
        }
        putTogether(buffer);
    }

    /**
     * Puts the marks of a letter in order.
     *
     * @param buffer The characters.
     * @param start The first mark.
     * @param end The character after the last one.
     */
    private static void sort(ShapeBuffer buffer, int start, int end)
    {
        boolean ordered = true;
        for (int i = start + 1; i < end && ordered; i++)
        {
            ordered = buffer.get(i, ShapeBuffer.CATEGORY) >= buffer.get(i - 1, ShapeBuffer.CATEGORY);
        }
        if (!ordered)
        {
            buffer.merge(start, end);
            buffer.sort(start, end, ShapeBuffer.CATEGORY);
        }
    }

    /**
     * Takes apart the letters whose parts the font has.
     *
     * @param buffer The characters.
     */
    private void takeApart(ShapeBuffer buffer)
    {
        for (int i = buffer.getLength() - 1; i >= 0; i--)
        {
            final boolean marked = always
                                   || i + 1 < buffer.getLength()
                                      && LetterClasses.getOrder(buffer.get(i + 1, ShapeBuffer.CODE)) != 0;
            final int item = marked ? find(parts, 0, buffer.get(i, ShapeBuffer.CODE)) : -1;
            if (item >= 0 && font.has(parts[item + 1]) && font.has(parts[item + 2]) && buffer.repeat(i, 1))
            {
                buffer.set(i, ShapeBuffer.CODE, parts[item + 1]);
                buffer.set(i + 1, ShapeBuffer.CODE, parts[item + 2]);
            }
        }
    }

    /**
     * Finds a letter in a list.
     *
     * @param list The list.
     * @param from The first value looked at.
     * @param code The letter.
     * @return The index of the letter, {@code -1} if not in the list.
     */
    private static int find(int[] list, int from, int code)
    {
        int index = from;
        while (index < list.length && list[index] != code)
        {
            index += ITEM;
        }
        return index < list.length ? index : -1;
    }

    /**
     * Returns the letter that the font has for a letter and a mark.
     *
     * @param letter The letter.
     * @param mark The mark.
     * @return The letter with its mark, {@code 0} if none.
     */
    private int join(int letter, int mark)
    {
        int joined = 0;
        for (int i = 0; i < wholes.length && joined == 0; i += ITEM)
        {
            if (wholes[i + 1] == letter && wholes[i + 2] == mark && font.has(wholes[i]))
            {
                joined = wholes[i];
            }
        }
        return joined;
    }

    /**
     * Uses the letters that the font has with their mark.
     *
     * @param buffer The characters.
     */
    private void putTogether(ShapeBuffer buffer)
    {
        int letter = 0;
        int i = 1;
        while (i < buffer.getLength())
        {
            final int order = buffer.get(i, ShapeBuffer.CATEGORY);
            final boolean next = letter == i - 1 || buffer.get(i - 1, ShapeBuffer.CATEGORY) < order;
            final int joined = order == 0 || !next ? 0 : join(buffer.get(letter, ShapeBuffer.CODE),
                                                              buffer.get(i, ShapeBuffer.CODE));
            if (joined == 0)
            {
                letter = order == 0 ? i : letter;
                i++;
            }
            else
            {
                buffer.merge(letter, i + 1);
                buffer.set(letter, ShapeBuffer.CODE, joined);
                buffer.remove(i);
            }
        }
    }

    /**
     * Adds the letters that putting together may give.
     *
     * @param codes The characters of a text, completed.
     */
    void close(BitSet codes)
    {
        for (int i = 0; i < parts.length; i += ITEM)
        {
            if (codes.get(parts[i]) && font.has(parts[i + 1]) && font.has(parts[i + 2]))
            {
                codes.set(parts[i + 1]);
                codes.set(parts[i + 2]);
            }
        }
        for (int i = 0; i < wholes.length; i += ITEM)
        {
            if (codes.get(wholes[i + 1]) && codes.get(wholes[i + 2]) && font.has(wholes[i]))
            {
                codes.set(wholes[i]);
            }
        }
    }
}
