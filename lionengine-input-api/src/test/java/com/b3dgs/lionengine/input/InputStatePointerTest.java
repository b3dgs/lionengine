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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test the pointer positions of {@link InputState}: per pointer, per step, outside flag (REQ-IN-004, ADR-0035,
 * ADR-0046, ADR-0098).
 */
final class InputStatePointerTest
{
    /** Bindings of the tests. */
    private static final Bindings BINDINGS = new BindingsBuilder().bind(new Action(0, "fire", ActionKind.DIGITAL),
                                                                        PointerButton.LEFT)
                                                                  .build();

    /**
     * Every pointer starts at the origin, outside.
     */
    @Test
    void testInitial()
    {
        final InputState state = new InputState(BINDINGS);

        for (int pointer = 0; pointer < InputState.POINTERS; pointer++)
        {
            assertEquals(0.0, state.getPointerX(pointer));
            assertEquals(0.0, state.getPointerY(pointer));
            assertFalse(state.isPointerInside(pointer));
        }
    }

    /**
     * A position belongs to the step: it changes at the next advance, waits through iterations without a step, and
     * each pointer keeps its own.
     */
    @Test
    void testPerStep()
    {
        final InputState state = new InputState(BINDINGS);

        state.setPointer(0, 10.5, 20.25, true);
        state.setPointer(InputState.POINTERS - 1, -3.0, 300.0, false);
        assertFalse(state.isPointerInside(0));
        assertEquals(0.0, state.getPointerX(0));

        state.advance();
        assertEquals(10.5, state.getPointerX(0));
        assertEquals(20.25, state.getPointerY(0));
        assertTrue(state.isPointerInside(0));
        assertEquals(-3.0, state.getPointerX(InputState.POINTERS - 1));
        assertEquals(300.0, state.getPointerY(InputState.POINTERS - 1));
        assertFalse(state.isPointerInside(InputState.POINTERS - 1));
        assertFalse(state.isPointerInside(1));

        state.setPointer(0, 1.0, 2.0, true);
        state.setPointer(0, 3.0, 4.0, true);
        state.advance();
        assertEquals(3.0, state.getPointerX(0));
        assertEquals(4.0, state.getPointerY(0));

        state.advance();
        assertEquals(3.0, state.getPointerX(0));
    }

    /**
     * Pointer indexes outside [0, POINTERS) are refused.
     *
     * @param pointer The index.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        -1, InputState.POINTERS, Integer.MAX_VALUE
    })
    void testInvalidIndex(int pointer)
    {
        final InputState state = new InputState(BINDINGS);

        final IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                                                            () -> state.getPointerX(pointer));
        assertEquals(InputState.ERROR_POINTER + pointer, error.getMessage());
        assertThrows(IllegalArgumentException.class, () -> state.getPointerY(pointer));
        assertThrows(IllegalArgumentException.class, () -> state.isPointerInside(pointer));
        assertThrows(IllegalArgumentException.class, () -> state.setPointer(pointer, 0.0, 0.0, true));
    }

    /**
     * Positions that are not finite are refused.
     *
     * @param value The position.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY
    })
    void testInvalidPosition(double value)
    {
        final InputState state = new InputState(BINDINGS);

        assertThrows(IllegalArgumentException.class, () -> state.setPointer(0, value, 0.0, true));
        assertThrows(IllegalArgumentException.class, () -> state.setPointer(0, 0.0, value, true));
    }
}
