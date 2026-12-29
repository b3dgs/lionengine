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
package com.b3dgs.lionengine.text;

import com.b3dgs.lionengine.Checks;

/**
 * Characters as a player counts them: a letter with the marks over and under it, a flag, a picture made of several
 * characters joined together. A caret stops between them, never inside one.
 *
 * @since 11.0.0
 */
public final class TextClusters
{
    /** Joins two characters into one picture. */
    private static final int JOINER = 0x200D;
    /** Keeps two characters apart, drawn as nothing. */
    private static final int NON_JOINER = 0x200C;
    /** First of the skin tones, which change the picture before them. */
    private static final int TONE_FIRST = 0x1F3FB;
    /** Last of the skin tones. */
    private static final int TONE_LAST = 0x1F3FF;
    /** First of the letters that make a flag by two. */
    private static final int FLAG_FIRST = 0x1F1E6;
    /** Last of the letters that make a flag by two. */
    private static final int FLAG_LAST = 0x1F1FF;
    /** First of the characters that may be pictures. */
    private static final int PICTURES = 0x2190;

    /**
     * Tells whether a character belongs to the one before it.
     *
     * @param codePoint The character.
     * @return {@code true} for a mark, a joiner or a skin tone.
     */
    private static boolean isAttached(int codePoint)
    {
        final int type = Character.getType(codePoint);
        final boolean mark = type == Character.NON_SPACING_MARK
                             || type == Character.COMBINING_SPACING_MARK
                             || type == Character.ENCLOSING_MARK;
        final boolean tone = codePoint >= TONE_FIRST && codePoint <= TONE_LAST;
        return mark || tone || codePoint == JOINER || codePoint == NON_JOINER;
    }

    /**
     * Tells whether a character is half of a flag.
     *
     * @param codePoint The character.
     * @return {@code true} if it is.
     */
    private static boolean isFlag(int codePoint)
    {
        return codePoint >= FLAG_FIRST && codePoint <= FLAG_LAST;
    }

    /**
     * Counts the halves of flags right before an index.
     *
     * @param text The text.
     * @param index The index.
     * @return Their count.
     */
    private static int countFlags(CharSequence text, int index)
    {
        int count = 0;
        int i = index;
        while (i > 0 && isFlag(Character.codePointBefore(text, i)))
        {
            i -= 2;
            count++;
        }
        return count;
    }

    /**
     * Tells whether a caret may stop at an index.
     *
     * @param text The text, not {@code null}.
     * @param index The index, from {@code 0} to the length of the text.
     * @return {@code true} if the index is not inside a character as a player counts them.
     * @throws IllegalArgumentException If an argument is {@code null}, or if the index is outside the text.
     * @since 11.0.0
     */
    public static boolean isEdge(CharSequence text, int index)
    {
        check(text, index);
        final boolean edge;
        if (index == 0 || index == text.length())
        {
            edge = true;
        }
        else if (Character.isSurrogatePair(text.charAt(index - 1), text.charAt(index)))
        {
            edge = false;
        }
        else
        {
            final int before = Character.codePointBefore(text, index);
            edge = isEdgeBetween(text, index, before, Character.codePointAt(text, index));
        }
        return edge;
    }

    /**
     * Tells whether a caret may stop between two characters.
     *
     * @param text The text.
     * @param index The index between them.
     * @param before The character before.
     * @param after The character after.
     * @return {@code true} if it may.
     */
    private static boolean isEdgeBetween(CharSequence text, int index, int before, int after)
    {
        final boolean first = Character.isISOControl(before) || before == ' ';
        final boolean joined = before == JOINER && after >= PICTURES;
        final boolean flag = isFlag(after) && isFlag(before) && countFlags(text, index) % 2 != 0;
        return !joined && !flag && (first || !isAttached(after));
    }

    /**
     * Returns the next index where a caret may stop.
     *
     * @param text The text, not {@code null}.
     * @param index The index, from {@code 0} to the length of the text.
     * @return The next index, the length of the text at its end.
     * @throws IllegalArgumentException If an argument is {@code null}, or if the index is outside the text.
     * @since 11.0.0
     */
    public static int getNext(CharSequence text, int index)
    {
        check(text, index);
        int next = Math.min(text.length(), index + 1);
        while (!isEdge(text, next))
        {
            next++;
        }
        return next;
    }

    /**
     * Returns the previous index where a caret may stop.
     *
     * @param text The text, not {@code null}.
     * @param index The index, from {@code 0} to the length of the text.
     * @return The previous index, {@code 0} at the start of the text.
     * @throws IllegalArgumentException If an argument is {@code null}, or if the index is outside the text.
     * @since 11.0.0
     */
    public static int getPrevious(CharSequence text, int index)
    {
        check(text, index);
        int previous = Math.max(0, index - 1);
        while (!isEdge(text, previous))
        {
            previous--;
        }
        return previous;
    }

    /**
     * Checks an index.
     *
     * @param text The text.
     * @param index The index.
     */
    private static void check(CharSequence text, int index)
    {
        Checks.notNull(text, "Text");
        if (index < 0 || index > text.length())
        {
            throw new IllegalArgumentException("Index outside 0 to " + text.length() + ": " + index);
        }
    }

    /**
     * Private constructor.
     */
    private TextClusters()
    {
        throw new UnsupportedOperationException();
    }
}
