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
 * The codes held in the pending state, each until its last source releases it, and what they do to a text (REQ-IN-001,
 * REQ-IN-021, ADR-0593). Runtime thread only; allocates nothing but in {@link #count(Bindings)}.
 */
final class HeldCodes
{
    /** Sources that hold each code, by code, one bit per source. */
    private final int[] heldBy = new int[InputCodes.LIMIT];

    /**
     * Creates the codes, none held.
     */
    HeldCodes()
    {
        super();
    }

    /**
     * Holds a code by a source.
     *
     * @param source The index of the source.
     * @param code The input code of a button.
     * @return {@code true} if no source held it.
     */
    boolean press(int source, int code)
    {
        final boolean first = heldBy[code] == 0;
        heldBy[code] |= 1 << source;
        return first;
    }

    /**
     * Releases a code by a source.
     *
     * @param source The index of the source.
     * @param code The input code of a button.
     * @return {@code true} if it was held and no source holds it any more.
     */
    boolean release(int source, int code)
    {
        final boolean before = isHeld(code);
        heldBy[code] &= ~(1 << source);
        return before && !isHeld(code);
    }

    /**
     * Tells whether a code is held.
     *
     * @param code The input code of a button.
     * @return {@code true} if a source holds it.
     */
    boolean isHeld(int code)
    {
        return heldBy[code] != 0;
    }

    /**
     * Counts the held codes of each action of bindings.
     *
     * @param bindings The bindings.
     * @return The number of held codes per action id.
     */
    int[] count(Bindings bindings)
    {
        final int[] counts = new int[bindings.getIdLimit()];
        for (int code = 0; code < InputCodes.LIMIT; code++)
        {
            if (isHeld(code))
            {
                final int[] ids = bindings.getActionIds(code);
                for (int i = 0; i < ids.length; i++)
                {
                    counts[ids[i]]++;
                }
            }
        }
        return counts;
    }

    /**
     * Adds what a key pressed or repeated does to a text, unless an input method composes one: the key is its own.
     *
     * @param code The input code of a button.
     * @param text What the player types, receiving it.
     */
    void edit(int code, PlayerText text)
    {
        final boolean word = isHeld(Key.CONTROL_LEFT, Key.CONTROL_RIGHT) || isHeld(Key.ALT_LEFT, Key.ALT_RIGHT);
        final TextEdit edit = TextKeys.get(code, word, isHeld(Key.SUPER_LEFT, Key.SUPER_RIGHT));
        if (edit != null && !text.getComposition().isPending())
        {
            text.getEdits().add(edit, isHeld(Key.SHIFT_LEFT, Key.SHIFT_RIGHT));
        }
    }

    /**
     * Tells whether one of two keys is held.
     *
     * @param left The input code of the left one.
     * @param right The input code of the right one.
     * @return {@code true} if a source holds one.
     */
    private boolean isHeld(int left, int right)
    {
        return isHeld(left) || isHeld(right);
    }
}
