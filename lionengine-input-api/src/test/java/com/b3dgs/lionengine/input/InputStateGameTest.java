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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;

/**
 * Test the actions a game feeds itself, such as its touch buttons, beside the devices (REQ-IN-001, ADR-0465).
 */
final class InputStateGameTest
{
    /** Steps of the allocation test. */
    private static final int STEPS = 10_000;
    /** Bytes tolerated for the allocation measurement itself: far below one allocation per step. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Digital action. */
    private static final Action JUMP = Action.digital(0, "jump");
    /** Analog action. */
    private static final Action MOVE = Action.analog(1, "move");
    /** Digital action of other bindings. */
    private static final Action FIRE = Action.digital(2, "fire");

    /** State under test. */
    private final InputState state = new InputState(new BindingsBuilder().bind(JUMP, Key.SPACE)
                                                                         .bindNegative(MOVE, Key.LEFT)
                                                                         .bind(MOVE, Key.RIGHT)
                                                                         .build());

    /**
     * Runs one step.
     *
     * @return The state of the jump.
     */
    private String step()
    {
        state.advance();
        return InputStateTest.state(state, JUMP);
    }

    /**
     * An action held by the game has the edges of a code, once whatever the number of calls, and is no code pressed; a
     * short hold between two steps is not lost.
     */
    @Test
    void testHeld()
    {
        state.setHeld(JUMP, true);
        state.setHeld(JUMP, true);
        assertEquals("", InputStateTest.state(state, JUMP).replace("-", ""));
        assertEquals("DP", step());
        assertEquals(InputState.NO_CODE, state.getPressedCode());
        assertEquals("D", step());

        state.setHeld(JUMP, false);
        state.setHeld(JUMP, false);
        assertEquals("R", step());

        state.setHeld(JUMP, true);
        state.setHeld(JUMP, false);
        assertEquals("PR", step());
    }

    /**
     * The game and a key hold the same action together: one press at the first, one release at the last.
     */
    @Test
    void testHeldWithCode()
    {
        state.press(Key.SPACE);
        assertEquals("DP", step());
        state.setHeld(JUMP, true);
        assertEquals("D", step());
        state.release(Key.SPACE);
        assertEquals("D", step());
        state.setHeld(JUMP, false);
        assertEquals("R", step());
    }

    /**
     * The value of the game and the bindings give the one of largest magnitude; the value stays until it is set again
     * and is clamped.
     */
    @Test
    void testValue()
    {
        state.setValue(MOVE, 0.5);
        assertEquals(0.0, state.getValue(MOVE));
        state.advance();
        assertEquals(0.5, state.getValue(MOVE));
        state.advance();
        assertEquals(0.5, state.getValue(MOVE));

        state.press(Key.LEFT);
        state.advance();
        assertEquals(-1.0, state.getValue(MOVE));

        state.setValue(MOVE, 3.0);
        state.advance();
        assertEquals(1.0, state.getValue(MOVE));

        state.setValue(MOVE, 0.0);
        state.advance();
        assertEquals(-1.0, state.getValue(MOVE));
    }

    /**
     * New bindings keep what the game holds for the actions they declare too, and forget the others.
     */
    @Test
    void testRebinding()
    {
        state.setHeld(JUMP, true);
        state.setValue(MOVE, -0.25);
        step();

        state.setBindings(new BindingsBuilder().declare(JUMP).declare(MOVE).declare(FIRE).build());
        assertEquals("D", step());
        assertEquals(-0.25, state.getValue(MOVE));
        state.setHeld(JUMP, false);
        assertEquals("R", step());

        state.setHeld(FIRE, true);
        state.setBindings(new BindingsBuilder().declare(JUMP).build());
        state.setBindings(new BindingsBuilder().declare(JUMP).declare(FIRE).build());
        state.advance();
        assertEquals("-", InputStateTest.state(state, FIRE));
    }

    /**
     * The wrong kind of action, an undeclared one and a value that is not a number are refused.
     */
    @Test
    void testArguments()
    {
        assertThrows(IllegalArgumentException.class, () -> state.setHeld(MOVE, true));
        assertThrows(IllegalArgumentException.class, () -> state.setHeld(FIRE, true));
        assertThrows(IllegalArgumentException.class, () -> state.setHeld(null, true));
        assertThrows(IllegalArgumentException.class, () -> state.setValue(JUMP, 1.0));
        assertThrows(IllegalArgumentException.class, () -> state.setValue(MOVE, Double.NaN));
    }

    /**
     * Feeding the actions at each step allocates nothing.
     */
    @Test
    void testNoAllocation()
    {
        final int[] pressed = new int[1];
        final Runnable round = () ->
        {
            pressed[0] = 0;
            for (int i = 0; i < STEPS; i++)
            {
                state.setHeld(JUMP, (i & 1) == 0);
                state.setValue(MOVE, i % 2 == 0 ? 0.5 : -0.5);
                state.advance();
                pressed[0] += state.wasPressed(JUMP) ? 1 : 0;
            }
        };

        final long allocated = AllocationMeasure.steadyState(round, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertEquals(STEPS / 2, pressed[0]);
    }
}
