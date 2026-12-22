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
package com.b3dgs.lionengine.showcase.reef.app;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.showcase.reef.Direction;

/**
 * Test {@link Swipe}: the threshold, the dominant axis, the screen Y down, a turn as a press, a new anchor after each
 * turn, the lift and the disabled state (ADR-0145).
 */
final class SwipeTest
{
    /** Start of the finger. */
    private static final double START = 100.0;

    /** The touches. */
    private final InputState state = new InputState(new BindingsBuilder().build());
    /** The swipes. */
    private final Swipe swipe = new Swipe();

    /**
     * Creates the test.
     */
    SwipeTest()
    {
        super();
    }

    /**
     * Moves the first finger and runs one step.
     *
     * @param x The horizontal position.
     * @param y The vertical position.
     * @param inside {@code true} while the finger touches.
     * @return The direction pressed at the step.
     */
    private Direction move(double x, double y, boolean inside)
    {
        state.setPointer(0, x, y, inside);
        state.advance();
        swipe.update(state, true);
        return swipe.getPressed();
    }

    /**
     * Below the threshold nothing is pressed; past it the dominant axis gives the direction, the screen being Y down.
     */
    @Test
    void testDirections()
    {
        assertEquals(Direction.NONE, move(START, START, true));
        assertEquals(Direction.NONE, move(START + Swipe.THRESHOLD - 1.0, START, true));
        assertEquals(Direction.RIGHT, move(START + Swipe.THRESHOLD, START + 2.0, true));
        assertEquals(Direction.NONE, move(START + Swipe.THRESHOLD, START + 2.0, true));

        assertEquals(Direction.UP, move(START + Swipe.THRESHOLD, START - Swipe.THRESHOLD, true));
        assertEquals(Direction.LEFT, move(START - Swipe.THRESHOLD, START - Swipe.THRESHOLD, true));
        assertEquals(Direction.DOWN, move(START - Swipe.THRESHOLD, START + Swipe.THRESHOLD, true));
    }

    /**
     * Going on in the same direction presses nothing more; lifting the finger ends the swipe, and a new one presses
     * the same direction again.
     */
    @Test
    void testLift()
    {
        move(START, START, true);
        assertEquals(Direction.RIGHT, move(START + Swipe.THRESHOLD, START, true));
        assertEquals(Direction.NONE, move(START + 2.0 * Swipe.THRESHOLD, START, true));

        assertEquals(Direction.NONE, move(START + 2.0 * Swipe.THRESHOLD, START, false));
        assertEquals(Direction.NONE, move(START, START, true));
        assertEquals(Direction.RIGHT, move(START + Swipe.THRESHOLD, START, true));
    }

    /**
     * Disabled, a finger presses nothing.
     */
    @Test
    void testDisabled()
    {
        state.setPointer(0, START, START, true);
        state.advance();
        swipe.update(state, false);
        state.setPointer(0, START + 2.0 * Swipe.THRESHOLD, START, true);
        state.advance();
        swipe.update(state, false);

        assertEquals(Direction.NONE, swipe.getPressed());
    }
}
