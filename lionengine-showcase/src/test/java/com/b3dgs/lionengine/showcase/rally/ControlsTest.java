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
package com.b3dgs.lionengine.showcase.rally;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.input.Key;

/**
 * Test {@link Controls}: movement keys of each view, rebinding, edges, pointer movement and key capture.
 */
final class ControlsTest
{
    /** Index of the mouse pointer. */
    private static final int MOUSE = 0;

    /** The settings. */
    private Settings settings;
    /** The controls. */
    private Controls controls;

    /**
     * Creates the settings and the controls of each test.
     */
    @BeforeEach
    void prepare()
    {
        settings = new Settings();
        controls = new Controls(settings);
    }

    /**
     * In the horizontal view, the up key moves toward negative and the down key toward positive; the left key is
     * not a move.
     */
    @Test
    void testMoveHorizontal()
    {
        controls.getState().press(Key.UP);
        controls.advance();
        assertEquals(-1.0, controls.getMove(), 0.0);

        controls.getState().release(Key.UP);
        controls.getState().press(Key.DOWN);
        controls.advance();
        assertEquals(1.0, controls.getMove(), 0.0);

        controls.getState().release(Key.DOWN);
        controls.getState().press(Key.LEFT);
        controls.advance();
        assertEquals(0.0, controls.getMove(), 0.0);
    }

    /**
     * After the rotation, the left and right keys move and the up key does not.
     */
    @Test
    void testMoveVertical()
    {
        settings.rotate();
        controls.apply(settings);

        controls.getState().press(Key.LEFT);
        controls.advance();
        assertEquals(-1.0, controls.getMove(), 0.0);

        controls.getState().release(Key.LEFT);
        controls.getState().press(Key.RIGHT);
        controls.advance();
        assertEquals(1.0, controls.getMove(), 0.0);

        controls.getState().release(Key.RIGHT);
        controls.getState().press(Key.UP);
        controls.advance();
        assertEquals(0.0, controls.getMove(), 0.0);
    }

    /**
     * A rebinding of the keys of the settings is used once applied.
     */
    @Test
    void testRebind()
    {
        settings.setKey(Settings.KEY_UP, Key.A);
        settings.setKey(Settings.KEY_SERVE, Key.B);
        controls.apply(settings);

        controls.getState().press(Key.A);
        controls.getState().press(Key.B);
        controls.advance();

        assertEquals(-1.0, controls.getMove(), 0.0);
        assertTrue(controls.wasPressed(Controls.SERVE));
    }

    /**
     * A press is seen by one step only.
     */
    @Test
    void testWasPressed()
    {
        controls.advance();
        assertFalse(controls.wasPressed(Controls.SERVE));

        controls.getState().press(Key.SPACE);
        controls.advance();
        assertTrue(controls.wasPressed(Controls.SERVE));

        controls.advance();
        assertFalse(controls.wasPressed(Controls.SERVE));
    }

    /**
     * The pointer is reported as moved only on the step it moved inside the frame.
     */
    @Test
    void testPointerMoved()
    {
        controls.advance();
        assertFalse(controls.hasPointerMoved());

        controls.getState().setPointer(MOUSE, 100.0, 50.0, true);
        controls.advance();
        assertTrue(controls.hasPointerMoved());
        assertEquals(100.0, controls.getPointerX(), 0.0);
        assertEquals(50.0, controls.getPointerY(), 0.0);

        controls.advance();
        assertFalse(controls.hasPointerMoved());

        controls.getState().setPointer(MOUSE, 120.0, 60.0, false);
        controls.advance();
        assertFalse(controls.hasPointerMoved());
    }

    /**
     * A capture started while a key is still held waits for every key to be released, then returns the next pressed
     * key.
     */
    @Test
    void testCapture()
    {
        controls.getState().press(Key.ENTER);
        controls.advance();
        controls.startCapture();
        assertTrue(controls.isCapturing());

        controls.advance();
        assertEquals(Controls.NONE, controls.pollCapture());

        controls.getState().release(Key.ENTER);
        controls.advance();
        assertEquals(Controls.NONE, controls.pollCapture());

        controls.getState().press(Key.F);
        controls.advance();
        assertEquals(Key.F, controls.pollCapture());
    }

    /**
     * While capturing there is no move and no edge; stopping the capture restores the game bindings.
     */
    @Test
    void testStopCapture()
    {
        controls.startCapture();
        controls.getState().press(Key.UP);
        controls.getState().press(Key.SPACE);
        controls.advance();

        assertEquals(0.0, controls.getMove(), 0.0);
        assertFalse(controls.wasPressed(Controls.SERVE));

        controls.getState().release(Key.SPACE);
        controls.stopCapture(settings);
        controls.advance();

        assertFalse(controls.isCapturing());
        assertEquals(-1.0, controls.getMove(), 0.0);
        controls.getState().press(Key.SPACE);
        controls.advance();
        assertTrue(controls.wasPressed(Controls.SERVE));
    }

    /**
     * The key capture returns nothing while no key is pressed after the arming.
     */
    @Test
    void testCaptureIdle()
    {
        controls.startCapture();
        controls.advance();
        assertEquals(Controls.NONE, controls.pollCapture());
        controls.advance();
        assertEquals(Controls.NONE, controls.pollCapture());
    }
}
