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
package com.b3dgs.lionengine.showcase.demos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;

/**
 * Tests the controls of the demos.
 */
final class DemoControlsTest
{
    /** Tolerance of the comparisons. */
    private static final double DELTA = 1.0e-9;

    /** What is tested. */
    private final DemoControls controls = new DemoControls();
    /** The keys and the pointer. */
    private final InputState state = controls.getInput().getState();

    /**
     * Creates the test.
     */
    DemoControlsTest()
    {
        super();
    }

    /**
     * Test the moves: the keys, both against each other, and the pointer by its distance from the middle.
     */
    @Test
    void testMoves()
    {
        state.press(Key.RIGHT);
        state.press(Key.UP);
        controls.getInput().advance();

        assertEquals(1.0, controls.getMoveX(), DELTA);
        assertEquals(1.0, controls.getMoveY(), DELTA);

        state.press(Key.LEFT);
        controls.getInput().advance();

        assertEquals(0.0, controls.getMoveX(), DELTA);

        state.release(Key.LEFT);
        state.release(Key.RIGHT);
        state.release(Key.UP);
        state.setPointer(0, DemoKit.WIDTH / 2.0 + 80.0, DemoKit.HEIGHT, true);
        state.press(PointerButton.LEFT);
        controls.getInput().advance();

        assertEquals(0.5, controls.getSteerX(), DELTA);
        assertEquals(-1.0, controls.getSteerY(), DELTA);
        assertEquals(0.0, controls.getMoveX(), DELTA);
    }

    /**
     * Test a click on a button: an action for one step, and no click for the demo until it is released.
     */
    @Test
    void testTake()
    {
        state.press(PointerButton.LEFT);
        controls.getInput().advance();

        assertTrue(controls.wasPointed());

        controls.take(DemoControls.FIRST);

        assertTrue(controls.wasPressed(DemoControls.FIRST));
        assertFalse(controls.wasPointed());
        assertFalse(controls.isPointing());

        controls.endStep();
        controls.getInput().advance();

        assertFalse(controls.wasPressed(DemoControls.FIRST));
        assertFalse(controls.isPointing());

        state.release(PointerButton.LEFT);
        controls.getInput().advance();
        controls.endStep();
        state.press(PointerButton.LEFT);
        controls.getInput().advance();

        assertTrue(controls.isPointing());
    }

    /**
     * Test the keys kept by a demo: only the one left to the menu answers.
     */
    @Test
    void testReserve()
    {
        controls.reserve(DemoControls.QUIT);
        state.press(Key.N);
        state.press(Key.ESCAPE);
        controls.getInput().advance();

        assertFalse(controls.wasPressed(DemoControls.NEXT));
        assertTrue(controls.wasPressed(DemoControls.QUIT));

        controls.free();

        assertTrue(controls.wasPressed(DemoControls.NEXT));
    }
}
