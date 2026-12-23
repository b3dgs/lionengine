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

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.input.AdapterDevice;
import com.b3dgs.lionengine.input.DeviceEvents;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;

/**
 * Runs {@link KeyCaptureExample} step by step, applying the presses as the inbox delivery would (REQ-DOC-001,
 * REQ-IN-006).
 */
final class KeyCaptureExampleTest
{
    /**
     * Runs one step.
     *
     * @param menu The menu.
     */
    private static void step(KeyCaptureExample menu)
    {
        menu.getInput().advance();
        menu.update();
    }

    /**
     * {@code ENTER} starts the capture without being captured; the next key pressed becomes the jump key and jumps.
     */
    @Test
    void testCapture()
    {
        final KeyCaptureExample menu = new KeyCaptureExample();
        final InputState input = menu.getInput();

        input.press(Key.ENTER);
        step(menu);
        assertTrue(menu.isCapturing());
        step(menu);
        input.release(Key.ENTER);
        step(menu);
        assertTrue(menu.isCapturing());

        input.press(Key.W);
        step(menu);
        assertFalse(menu.isCapturing());
        assertEquals("KEY_W", menu.getJumpKeyName());
        input.release(Key.W);
        step(menu);

        input.press(Key.W);
        step(menu);
        assertTrue(input.wasPressed(KeyCaptureExample.JUMP));
    }

    /**
     * A trigger, then the upper half of a stick, are captured and jump, and are shown by their name; a key is shown by
     * what it prints when the keyboard tells it.
     */
    @Test
    void testCaptureAxis()
    {
        final KeyCaptureExample menu = new KeyCaptureExample();
        final InputState input = menu.getInput();
        final InputDevice keyboard = new Keyboard();
        assertEquals("SPACE", menu.getJumpLabel(keyboard));

        capture(menu, () -> input.setAxis(GamepadAxis.RIGHT_TRIGGER, 1.0));
        assertEquals("RIGHT_TRIGGER", menu.getJumpLabel(keyboard));

        capture(menu, () -> input.setAxis(GamepadAxis.LEFT_Y, -1.0));
        assertEquals("LEFT_Y -", menu.getJumpLabel(keyboard));
        input.setAxis(GamepadAxis.LEFT_Y, 1.0);
        step(menu);
        assertFalse(input.isDown(KeyCaptureExample.JUMP));
        input.setAxis(GamepadAxis.LEFT_Y, -1.0);
        step(menu);
        assertTrue(input.wasPressed(KeyCaptureExample.JUMP));

        capture(menu, () -> input.press(Key.W));
        assertEquals("Z", menu.getJumpLabel(keyboard));
    }

    /**
     * Starts the capture and gives what the player presses or pushes.
     *
     * @param menu The menu.
     * @param player What the player does.
     */
    private static void capture(KeyCaptureExample menu, Runnable player)
    {
        menu.getInput().press(Key.ENTER);
        step(menu);
        menu.getInput().release(Key.ENTER);
        step(menu);
        assertTrue(menu.isCapturing());
        player.run();
        step(menu);
        assertFalse(menu.isCapturing());
    }

    /**
     * Keyboard of a French layout.
     */
    private static final class Keyboard extends AdapterDevice
    {
        /**
         * Creates the keyboard.
         */
        Keyboard()
        {
            super(new DeviceEvents(new InboxSpy()));
        }

        @Override
        public String getKeyCharacter(int code)
        {
            return code == Key.W ? "Z" : null;
        }
    }

    /**
     * The key chosen by a player is saved and read back by the next run.
     */
    @Test
    void testSaveAndLoad()
    {
        final KeyCaptureExample menu = new KeyCaptureExample();
        menu.getInput().press(Key.ENTER);
        step(menu);
        menu.getInput().press(Key.W);
        step(menu);
        final KeyCaptureExample next = new KeyCaptureExample();
        assertEquals("KEY_SPACE", next.getJumpKeyName());

        next.load(menu.save());

        assertEquals("KEY_W", next.getJumpKeyName());
        next.getInput().press(Key.ENTER);
        step(next);
        assertTrue(next.isCapturing());
    }

    /**
     * {@code ESCAPE} cancels the capture and keeps the key.
     */
    @Test
    void testCancel()
    {
        final KeyCaptureExample menu = new KeyCaptureExample();
        final InputState input = menu.getInput();
        input.press(Key.ENTER);
        step(menu);

        input.press(Key.ESCAPE);
        step(menu);

        assertFalse(menu.isCapturing());
        assertEquals("KEY_SPACE", menu.getJumpKeyName());
    }
}
