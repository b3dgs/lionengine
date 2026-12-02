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
package com.b3dgs.lionengine.composition;

import com.b3dgs.lionengine.input.InputState;

/**
 * The input states of a {@link GameWiring}, advanced in order at each step: an array replaced at each change, so the
 * step reads it without allocation.
 */
final class InputStates
{
    /** No input state. */
    private static final InputState[] NONE = new InputState[0];

    /** The input states, in their order. */
    private InputState[] states = NONE;

    /**
     * Creates an empty group.
     */
    InputStates()
    {
        super();
    }

    /**
     * Adds an input state after the others.
     *
     * @param state The input state.
     * @throws IllegalArgumentException If {@code state} is {@code null} or already added.
     */
    void add(InputState state)
    {
        if (state == null || indexOf(state) >= 0)
        {
            throw new IllegalArgumentException("Input state null or already added");
        }
        final InputState[] next = new InputState[states.length + 1];
        System.arraycopy(states, 0, next, 0, states.length);
        next[states.length] = state;
        states = next;
    }

    /**
     * Removes an input state; no effect if not added.
     *
     * @param state The input state.
     */
    void remove(InputState state)
    {
        final int index = indexOf(state);
        if (index >= 0)
        {
            final InputState[] next = new InputState[states.length - 1];
            System.arraycopy(states, 0, next, 0, index);
            System.arraycopy(states, index + 1, next, index, next.length - index);
            states = next;
        }
    }

    /**
     * Advances every input state, in order.
     */
    void advance()
    {
        for (final InputState state : states)
        {
            state.advance();
        }
    }

    /**
     * Returns the index of an input state.
     *
     * @param state The input state.
     * @return The index, {@code -1} if not added.
     */
    private int indexOf(InputState state)
    {
        for (int i = 0; i < states.length; i++)
        {
            if (states[i] == state)
            {
                return i;
            }
        }
        return -1;
    }
}
