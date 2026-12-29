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
package com.b3dgs.lionengine.input;

/**
 * What the player did to a text during one update step, in order: the characters typed and erased, the moves of the
 * caret, the selection and the commands of the clipboard (REQ-IN-021, ADR-0593).
 *
 * <p>
 * An {@link InputState} owns one, reached with {@link InputState#getTextEdits()}. It is what a text field with a caret
 * needs; a game that only adds characters at the end of a text and erases them from there reads {@link TypedText}, fed
 * by the same events. The entries of a step belong to exactly one step, as typed characters do: they wait while no step
 * runs. They come from fixed keys, whatever the actions of the game are bound to, with the repeats of a held key where
 * the system repeats it; {@link TextEdit} names the key of each. A shift key held makes a move of the caret extend the
 * selection ({@link #isSelecting(int)}). While an input method composes a text, the keys belong to it and give no
 * entry.
 * </p>
 *
 * <p>
 * At most {@link #CAPACITY} entries wait between two steps, the next ones being dropped. Runtime thread only; reading
 * allocates nothing.
 * </p>
 *
 * @since 11.0.0
 */
public final class TextEdits
{
    /** Most entries kept between two steps, and so the most a step reads. */
    public static final int CAPACITY = 128;

    /** Entries of the current step. */
    private Entries step = new Entries();
    /** Entries that wait for the next step. */
    private Entries pending = new Entries();

    /**
     * Creates no entry. An {@link InputState} creates its own.
     */
    TextEdits()
    {
        super();
    }

    /**
     * Returns the number of entries of the current step.
     *
     * @return The number, from {@code 0} to {@link #CAPACITY}.
     */
    public int getCount()
    {
        return step.count;
    }

    /**
     * Returns what an entry does.
     *
     * @param index The position in the order of the player, in {@code [0, }{@link #getCount()}{@code )}.
     * @return The kind.
     * @throws IllegalArgumentException If the index is out of range.
     */
    public TextEdit getKind(int index)
    {
        return step.kinds[check(index)];
    }

    /**
     * Returns the number an entry carries.
     *
     * @param index The position, in {@code [0, }{@link #getCount()}{@code )}.
     * @return The code point of {@link TextEdit#TYPE}, the number of characters of {@link TextEdit#ERASE} (one or
     *         more), {@code 0} for another kind.
     * @throws IllegalArgumentException If the index is out of range.
     */
    public int getValue(int index)
    {
        return step.values[check(index)];
    }

    /**
     * Returns the text an entry carries.
     *
     * @param index The position, in {@code [0, }{@link #getCount()}{@code )}.
     * @return The text of {@link TextEdit#PASTE} as the clipboard holds it, line breaks included, empty for another
     *         kind.
     * @throws IllegalArgumentException If the index is out of range.
     */
    public String getText(int index)
    {
        final String text = step.texts[check(index)];
        return text == null ? "" : text;
    }

    /**
     * Tells whether a move of the caret extends the selection.
     *
     * @param index The position, in {@code [0, }{@link #getCount()}{@code )}.
     * @return {@code true} if a shift key was held for {@link TextEdit#LEFT}, {@link TextEdit#RIGHT},
     *         {@link TextEdit#WORD_LEFT}, {@link TextEdit#WORD_RIGHT}, {@link TextEdit#START} or {@link TextEdit#END}.
     * @throws IllegalArgumentException If the index is out of range.
     */
    public boolean isSelecting(int index)
    {
        return step.selecting[check(index)];
    }

    /**
     * Adds an entry without a value to the next step.
     *
     * @param kind The kind.
     * @param extend {@code true} if it extends the selection.
     */
    void add(TextEdit kind, boolean extend)
    {
        pending.add(kind, 0, extend, null);
    }

    /**
     * Adds an entry with a value to the next step.
     *
     * @param kind The kind, {@link TextEdit#TYPE} or {@link TextEdit#ERASE}.
     * @param value The code point or the number of characters.
     */
    void add(TextEdit kind, int value)
    {
        pending.add(kind, value, false, null);
    }

    /**
     * Adds a text pasted to the next step.
     *
     * @param text The text.
     */
    void paste(String text)
    {
        pending.add(TextEdit.PASTE, 0, false, text);
    }

    /**
     * Makes the entries that wait those of the step.
     */
    void advance()
    {
        final Entries last = step;
        last.clear();
        step = pending;
        pending = last;
    }

    /**
     * Checks a position.
     *
     * @param index The position.
     * @return The position.
     * @throws IllegalArgumentException If it is out of range.
     */
    private int check(int index)
    {
        if (index < 0 || index >= step.count)
        {
            throw new IllegalArgumentException("Text edit index out of range: " + index);
        }
        return index;
    }

    /**
     * The entries of one step, or those that wait for the next one.
     */
    private static final class Entries
    {
        /** Kinds. */
        private final TextEdit[] kinds = new TextEdit[CAPACITY];
        /** Code points or numbers of characters. */
        private final int[] values = new int[CAPACITY];
        /** Whether each move extends the selection. */
        private final boolean[] selecting = new boolean[CAPACITY];
        /** Texts pasted, {@code null} for the other kinds. */
        private final String[] texts = new String[CAPACITY];
        /** Number of entries. */
        private int count;

        /**
         * Creates no entry.
         */
        Entries()
        {
            super();
        }

        /**
         * Adds an entry, or drops it when there is no room.
         *
         * @param kind The kind.
         * @param value The code point or the number of characters.
         * @param extend {@code true} if it extends the selection.
         * @param text The text pasted, {@code null} for another kind.
         */
        void add(TextEdit kind, int value, boolean extend, String text)
        {
            if (count < CAPACITY)
            {
                kinds[count] = kind;
                values[count] = value;
                selecting[count] = extend;
                texts[count] = text;
                count++;
            }
        }

        /**
         * Removes every entry and lets the texts go.
         */
        void clear()
        {
            for (int i = 0; i < count; i++)
            {
                texts[i] = null;
            }
            count = 0;
        }
    }
}
