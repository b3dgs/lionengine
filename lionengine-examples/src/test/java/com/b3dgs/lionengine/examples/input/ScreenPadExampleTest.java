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
package com.b3dgs.lionengine.examples.input;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;

/**
 * Tests {@link ScreenPadExample}: a finger on the button jumps once and holds, a finger on the bar walks by its place,
 * a finger elsewhere does nothing, and the keys still play (REQ-IN-005, REQ-IN-011, ADR-0465).
 */
final class ScreenPadExampleTest
{
    /** Duration of a step, in seconds. */
    private static final double STEP = 0.5;
    /** Middle of the button, horizontal. */
    private static final double BUTTON_X = ScreenPadExample.BUTTON_X + ScreenPadExample.BUTTON_SIZE / 2.0;
    /** Middle of the button, vertical. */
    private static final double BUTTON_Y = ScreenPadExample.BUTTON_Y + ScreenPadExample.BUTTON_SIZE / 2.0;
    /** Middle of the bar, vertical. */
    private static final double BAR_Y = ScreenPadExample.BAR_Y + ScreenPadExample.BAR_HEIGHT / 2.0;

    /** The input state. */
    private final InputState input = new InputState(PlayersExample.KEYBOARD);
    /** The pad. */
    private final ScreenPadExample pad = new ScreenPadExample(input);
    /** The runner. */
    private final Runner runner = new Runner(input);

    /**
     * Creates the test.
     */
    ScreenPadExampleTest()
    {
        super();
    }

    /**
     * Plays a step.
     */
    private void step()
    {
        input.advance();
        pad.update();
        runner.update(STEP);
    }

    /**
     * The button is pressed at the step of the touch, stays held while the finger is on it, and is released once the
     * finger is lifted.
     */
    @Test
    void testButton()
    {
        input.setPointer(1, BUTTON_X, BUTTON_Y, true);
        step();
        assertTrue(input.wasPressed(PlayersExample.JUMP));
        step();
        assertTrue(input.isDown(PlayersExample.JUMP));
        assertTrue(pad.isButtonHeld());
        assertEquals(1, runner.getJumps());

        input.setPointer(1, BUTTON_X, BUTTON_Y, false);
        step();
        assertFalse(input.isDown(PlayersExample.JUMP));
        assertFalse(pad.isButtonHeld());
        assertEquals(1, runner.getJumps());
    }

    /**
     * The bar gives the walk its value from its left end to its right one, nothing beside it, while another finger
     * holds the button.
     */
    @Test
    void testBar()
    {
        input.setPointer(0, ScreenPadExample.BAR_X, BAR_Y, true);
        input.setPointer(1, BUTTON_X, BUTTON_Y, true);
        step();
        step();
        assertEquals(-1.0, input.getValue(PlayersExample.MOVE));
        assertEquals(-PlayersExample.SPEED * STEP, runner.getX());
        assertTrue(input.isDown(PlayersExample.JUMP));

        input.setPointer(0, ScreenPadExample.BAR_X + ScreenPadExample.BAR_WIDTH * 0.75, BAR_Y, true);
        step();
        step();
        assertEquals(0.5, input.getValue(PlayersExample.MOVE));

        input.setPointer(0, ScreenPadExample.BAR_X + ScreenPadExample.BAR_WIDTH, BAR_Y, true);
        step();
        step();
        assertEquals(0.0, input.getValue(PlayersExample.MOVE));
    }

    /**
     * Without finger, the keys play as they do without the pad.
     */
    @Test
    void testKeys()
    {
        input.press(Key.D);
        input.press(Key.W);
        step();
        step();

        assertTrue(input.isDown(PlayersExample.JUMP));
        assertEquals(1.0, input.getValue(PlayersExample.MOVE));
        assertEquals(1, runner.getJumps());
    }
}
