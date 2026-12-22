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
package com.b3dgs.lionengine.showcase.rally.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.showcase.MenuInput;
import com.b3dgs.lionengine.showcase.rally.Settings;

/**
 * Test {@link Controls}: movement keys of each view, rebinding, and through its {@link MenuInput}, edges, pointer
 * movement and key capture.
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
        controls.getInput().getState().press(Key.UP);
        controls.getInput().advance();
        assertEquals(-1.0, controls.getMove(), 0.0);

        controls.getInput().getState().release(Key.UP);
        controls.getInput().getState().press(Key.DOWN);
        controls.getInput().advance();
        assertEquals(1.0, controls.getMove(), 0.0);

        controls.getInput().getState().release(Key.DOWN);
        controls.getInput().getState().press(Key.LEFT);
        controls.getInput().advance();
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

        controls.getInput().getState().press(Key.LEFT);
        controls.getInput().advance();
        assertEquals(-1.0, controls.getMove(), 0.0);

        controls.getInput().getState().release(Key.LEFT);
        controls.getInput().getState().press(Key.RIGHT);
        controls.getInput().advance();
        assertEquals(1.0, controls.getMove(), 0.0);

        controls.getInput().getState().release(Key.RIGHT);
        controls.getInput().getState().press(Key.UP);
        controls.getInput().advance();
        assertEquals(0.0, controls.getMove(), 0.0);
    }

    /**
     * A rebinding of the keys of the settings is used once applied.
     */
    @Test
    void testRebind()
    {
        settings.getKeys().set(Settings.KEY_UP, Key.A);
        settings.getKeys().set(Settings.KEY_SERVE, Key.B);
        controls.apply(settings);

        controls.getInput().getState().press(Key.A);
        controls.getInput().getState().press(Key.B);
        controls.getInput().advance();

        assertEquals(-1.0, controls.getMove(), 0.0);
        assertTrue(controls.getInput().wasPressed(Controls.SERVE));
    }

    /**
     * A press is seen by one step only.
     */
    @Test
    void testWasPressed()
    {
        controls.getInput().advance();
        assertFalse(controls.getInput().wasPressed(Controls.SERVE));

        controls.getInput().getState().press(Key.SPACE);
        controls.getInput().advance();
        assertTrue(controls.getInput().wasPressed(Controls.SERVE));

        controls.getInput().advance();
        assertFalse(controls.getInput().wasPressed(Controls.SERVE));
    }

    /**
     * The pointer is reported as moved only on the step it moved inside the frame.
     */
    @Test
    void testPointerMoved()
    {
        controls.getInput().advance();
        assertFalse(controls.getInput().hasPointerMoved());

        controls.getInput().getState().setPointer(MOUSE, 100.0, 50.0, true);
        controls.getInput().advance();
        assertTrue(controls.getInput().hasPointerMoved());
        assertEquals(100.0, controls.getInput().getPointerX(), 0.0);
        assertEquals(50.0, controls.getInput().getPointerY(), 0.0);

        controls.getInput().advance();
        assertFalse(controls.getInput().hasPointerMoved());

        controls.getInput().getState().setPointer(MOUSE, 120.0, 60.0, false);
        controls.getInput().advance();
        assertFalse(controls.getInput().hasPointerMoved());
    }

    /**
     * A capture started by a key still held does not capture it, and returns the next pressed key; a mouse button is
     * ignored.
     */
    @Test
    void testCapture()
    {
        controls.getInput().getState().press(Key.ENTER);
        controls.getInput().advance();
        controls.getInput().startCapture();
        assertTrue(controls.getInput().isCapturing());

        controls.getInput().advance();
        assertEquals(MenuInput.NONE, controls.getInput().pollCapture());

        controls.getInput().getState().release(Key.ENTER);
        controls.getInput().advance();
        assertEquals(MenuInput.NONE, controls.getInput().pollCapture());

        controls.getInput().getState().press(PointerButton.LEFT);
        controls.getInput().advance();
        assertEquals(MenuInput.NONE, controls.getInput().pollCapture());

        controls.getInput().getState().press(Key.F);
        controls.getInput().advance();
        assertEquals(Key.F, controls.getInput().pollCapture());
    }

    /**
     * While capturing there is no move and no edge; stopping the capture restores the game bindings.
     */
    @Test
    void testStopCapture()
    {
        controls.getInput().startCapture();
        controls.getInput().getState().press(Key.UP);
        controls.getInput().getState().press(Key.SPACE);
        controls.getInput().advance();

        assertEquals(0.0, controls.getMove(), 0.0);
        assertFalse(controls.getInput().wasPressed(Controls.SERVE));

        controls.getInput().getState().release(Key.SPACE);
        controls.getInput().stopCapture();
        controls.apply(settings);
        controls.getInput().advance();

        assertFalse(controls.getInput().isCapturing());
        assertEquals(-1.0, controls.getMove(), 0.0);
        controls.getInput().getState().press(Key.SPACE);
        controls.getInput().advance();
        assertTrue(controls.getInput().wasPressed(Controls.SERVE));
    }

    /**
     * The key capture returns nothing while no key is pressed.
     */
    @Test
    void testCaptureIdle()
    {
        controls.getInput().startCapture();
        controls.getInput().advance();
        assertEquals(MenuInput.NONE, controls.getInput().pollCapture());
        controls.getInput().advance();
        assertEquals(MenuInput.NONE, controls.getInput().pollCapture());
    }
}
