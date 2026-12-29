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

import com.b3dgs.lionengine.Checks;

/**
 * The characters typed during one update step: the text a player enters, as Unicode code points, apart from the key
 * codes that actions are bound to (REQ-IN-008, REQ-IN-018, ADR-0205, ADR-0550).
 *
 * <p>
 * An {@link InputState} owns one, reached with {@link InputState#getTypedText()}. Adapters post the characters the
 * platform reports ({@link DeviceEvents#type(int)}); at their delivery, on the runtime thread, they wait in a pending
 * list, and {@link InputState#advance()} makes them the characters of the step, in the order they were typed. Like an
 * edge, the characters of a step belong to exactly one step: when an iteration runs no step they wait, when it runs
 * several only the first sees them. The step reads {@link #getCount()} and {@link #get(int)}, or appends them to a
 * text with {@link #appendTo(StringBuilder)}, and they stay constant until the next advance.
 * </p>
 *
 * <p>
 * What a character is: the character produced by the keyboard layout and the modifiers of the player, not a key, so
 * that an accented letter, a capital or a symbol arrives as the player typed it, whatever the key code. A held key
 * repeats its character as the system repeats it, while the key repeat stays ignored by the actions. Control
 * characters (backspace, enter, tab, delete, escape) are never typed: a game reads them with the key codes of
 * {@link Key}, as for any other action. A character outside the Basic Multilingual Plane is one code point.
 * </p>
 *
 * <p>
 * Erasing (ADR-0550): the player erases with a key that repeats while it is held, and the input method of a system or
 * an on-screen keyboard erases several characters at once. {@link #getErasedCount()} gives the characters to take off
 * the end of the text before the typed ones are added, and {@link #applyTo(StringBuilder)} does both: a character typed
 * then erased before the same step shows in neither. A game reads the erasing either here or as an action bound to
 * {@link Key#BACKSPACE}, never both.
 * </p>
 *
 * <p>
 * At most {@link #CAPACITY} characters wait between two steps: the following ones are dropped and counted
 * ({@link #getDroppedCount()}). A replay driven by {@link InputState#advance(ActionFrame)} takes the characters of the
 * devices as it takes the pointers; a game that records its inputs records the characters with
 * {@link #get(int)}.
 * </p>
 *
 * <p>
 * Runtime thread only; allocates nothing.
 * </p>
 *
 * @since 11.0.0
 */
public final class TypedText
{
    /** Most characters kept between two steps, and so the most a step reads. */
    public static final int CAPACITY = 64;

    /** First code point of the surrogates. */
    private static final int SURROGATE_FIRST = 0xD800;
    /** Name of a text in the refusals. */
    private static final String NAME_BUILDER = "Builder";
    /** Last code point of the surrogates. */
    private static final int SURROGATE_LAST = 0xDFFF;

    /**
     * Tells whether a code point can be typed: a valid Unicode code point that is neither a control character nor a
     * lone surrogate.
     *
     * @param codePoint The code point.
     * @return {@code true} if it is a character a player types, {@code false} for a control character (such as
     *         backspace, enter or tab), a surrogate half, or a value out of {@code [0, 0x10FFFF]}.
     */
    public static boolean isTypable(int codePoint)
    {
        return Character.isValidCodePoint(codePoint)
               && !Character.isISOControl(codePoint)
               && (codePoint < SURROGATE_FIRST || codePoint > SURROGATE_LAST);
    }

    /** Characters typed since the last step (pending state). */
    private final int[] pending = new int[CAPACITY];
    /** Characters of the current step. */
    private final int[] step = new int[CAPACITY];
    /** Number of pending characters. */
    private int pendingCount;
    /** Number of characters of the current step. */
    private int count;
    /** Number of characters of the text to erase before the pending ones. */
    private int pendingErased;
    /** Number of characters of the text to erase before those of the current step. */
    private int erased;
    /** Number of characters dropped for lack of room. */
    private long dropped;

    /**
     * Creates an empty text. An {@link InputState} creates its own.
     */
    TypedText()
    {
        // Arrays initialized above.
    }

    /**
     * Returns the number of characters typed in the current step.
     *
     * @return The number of characters, from {@code 0} to {@link #CAPACITY}.
     */
    public int getCount()
    {
        return count;
    }

    /**
     * Returns a character typed in the current step.
     *
     * @param index The position in the order typed, in {@code [0, }{@link #getCount()}{@code )}.
     * @return The code point.
     * @throws IllegalArgumentException If the index is out of range.
     */
    public int get(int index)
    {
        if (index < 0 || index >= count)
        {
            throw new IllegalArgumentException("Typed character index out of range: " + index);
        }
        return step[index];
    }

    /**
     * Appends the characters typed in the current step to a text, in the order typed. Allocates nothing itself.
     *
     * @param builder The text to append to (never {@code null}).
     * @return The same builder, to chain.
     * @throws IllegalArgumentException If {@code builder} is {@code null}.
     */
    public StringBuilder appendTo(StringBuilder builder)
    {
        Checks.notNull(builder, NAME_BUILDER);
        for (int i = 0; i < count; i++)
        {
            final int codePoint = step[i];
            if (Character.isBmpCodePoint(codePoint))
            {
                builder.append((char) codePoint);
            }
            else
            {
                // Not appendCodePoint: it makes a char array for such a code point, which only the C2 compiler
                // removes (the 32-bit Windows runtime compiles with C1 by default, ADR-0394).
                builder.append(Character.highSurrogate(codePoint));
                builder.append(Character.lowSurrogate(codePoint));
            }
        }
        return builder;
    }

    /**
     * Returns the number of characters the player erased in the current step from what was typed in the steps before,
     * to take off the end of the text before the characters of the step are added.
     *
     * @return The number of characters, as code points (zero or more, whatever the length of the text).
     */
    public int getErasedCount()
    {
        return erased;
    }

    /**
     * Applies the current step to a text: takes the erased characters off its end, as many as it has, then appends the
     * typed ones. Allocates nothing itself.
     *
     * @param builder The text to change (never {@code null}).
     * @return The same builder, to chain.
     * @throws IllegalArgumentException If {@code builder} is {@code null}.
     */
    public StringBuilder applyTo(StringBuilder builder)
    {
        Checks.notNull(builder, NAME_BUILDER);
        int length = builder.length();
        for (int i = 0; i < erased && length > 0; i++)
        {
            length -= Character.charCount(builder.codePointBefore(length));
        }
        builder.setLength(length);
        return appendTo(builder);
    }

    /**
     * Returns the number of characters dropped because {@link #CAPACITY} characters already waited for a step.
     *
     * @return The number of dropped characters since the creation (zero or more).
     */
    public long getDroppedCount()
    {
        return dropped;
    }

    /**
     * Adds a character to the pending list, or counts a drop when the list is full.
     *
     * @param codePoint The code point, checked by the caller with {@link #isTypable(int)}.
     */
    void add(int codePoint)
    {
        if (pendingCount < CAPACITY)
        {
            pending[pendingCount] = codePoint;
            pendingCount++;
        }
        else
        {
            dropped++;
        }
    }

    /**
     * Adds the characters of a text pasted, until there is no room left; the others are not counted as dropped.
     *
     * @param text The text, its control characters and lone surrogates ignored.
     */
    void paste(String text)
    {
        int i = 0;
        while (i < text.length() && pendingCount < CAPACITY)
        {
            final int codePoint = text.codePointAt(i);
            if (isTypable(codePoint))
            {
                add(codePoint);
            }
            i += Character.charCount(codePoint);
        }
    }

    /**
     * Erases characters: the pending ones first, from the last typed, then those of the text of the game.
     *
     * @param characters The number of characters (zero or more).
     */
    void erase(int characters)
    {
        final int waiting = Math.min(characters, pendingCount);
        pendingCount -= waiting;
        pendingErased += characters - waiting;
    }

    /**
     * Makes the pending characters the characters of the step, and empties the pending list.
     */
    void advance()
    {
        System.arraycopy(pending, 0, step, 0, pendingCount);
        count = pendingCount;
        pendingCount = 0;
        erased = pendingErased;
        pendingErased = 0;
    }
}
