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

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.Key;

/**
 * Plays {@link StickMenuExample} with a stick, a trigger and keys (REQ-IN-001, REQ-DOC-001, ADR-0472).
 */
final class StickMenuExampleTest
{
    /** The menu. */
    private final StickMenuExample menu = new StickMenuExample();

    /**
     * Sets an axis and runs one step.
     *
     * @param axis The axis.
     * @param value The value.
     */
    private void push(int axis, double value)
    {
        menu.getInput().setAxis(axis, value);
        step();
    }

    /**
     * Runs one step.
     */
    private void step()
    {
        menu.getInput().advance();
        menu.update();
    }

    /**
     * The stick moves the menu once per push, whatever its noise, and the trigger chooses past its threshold.
     */
    @Test
    void testStick()
    {
        push(GamepadAxis.LEFT_Y, 0.4);
        assertEquals(0, menu.getSelected());
        push(GamepadAxis.LEFT_Y, 0.9);
        push(GamepadAxis.LEFT_Y, 0.45);
        push(GamepadAxis.LEFT_Y, 0.9);
        assertEquals(1, menu.getSelected());
        push(GamepadAxis.LEFT_Y, 0.0);
        push(GamepadAxis.LEFT_Y, 0.9);
        assertEquals(2, menu.getSelected());
        push(GamepadAxis.LEFT_Y, -0.9);
        assertEquals(1, menu.getSelected());

        push(GamepadAxis.RIGHT_TRIGGER, 0.7);
        assertEquals(-1, menu.getChosen());
        push(GamepadAxis.RIGHT_TRIGGER, 0.8);
        assertEquals(1, menu.getChosen());
    }

    /**
     * The keys play the same actions, and the menu stops at its ends.
     */
    @Test
    void testKeys()
    {
        for (int i = 0; i < StickMenuExample.OPTIONS; i++)
        {
            menu.getInput().press(Key.DOWN);
            step();
            menu.getInput().release(Key.DOWN);
            step();
        }
        assertEquals(StickMenuExample.OPTIONS - 1, menu.getSelected());
        menu.getInput().press(Key.ENTER);
        step();
        assertEquals(StickMenuExample.OPTIONS - 1, menu.getChosen());
    }
}
