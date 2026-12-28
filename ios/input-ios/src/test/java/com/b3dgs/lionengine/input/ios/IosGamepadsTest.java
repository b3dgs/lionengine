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
package com.b3dgs.lionengine.input.ios;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputState;

/**
 * Test the gamepad slots on the JVM: the lowest free slot, the state posted when it changes and the release at the
 * disconnection (REQ-IN-004, REQ-IN-005, ADR-0099, ADR-0543).
 */
final class IosGamepadsTest
{
    /** Inbox of the tests. */
    private final InboxSpy inbox = new InboxSpy();
    /** Slots under test. */
    private final IosGamepads gamepads = new IosGamepads(inbox);

    /**
     * Returns the state of a slot after one step.
     *
     * @param state The state.
     */
    private void step(InputState state)
    {
        inbox.deliverAll();
        state.advance();
    }

    /**
     * The buttons and the axes of a gamepad reach its slot; a state that did not change posts nothing.
     */
    @Test
    void testPoll()
    {
        final InputState state = IosFixtures.state();
        gamepads.getDevice(0).attach(state);
        final FakePad pad = new FakePad();
        gamepads.connect(pad, pad);
        pad.setPressed(GamepadButton.A, true);
        pad.setAxis(GamepadAxis.LEFT_X, -0.5);
        pad.setAxis(GamepadAxis.RIGHT_TRIGGER, 1.0);
        gamepads.poll();
        step(state);
        assertTrue(state.wasPressed(IosFixtures.FIRE));
        assertEquals(-0.5, state.getValue(IosFixtures.STEER), 0.001);
        assertEquals(1.0, state.getValue(IosFixtures.THROTTLE), 0.001);

        final int posted = inbox.getPosted().size();
        gamepads.poll();
        assertEquals(posted, inbox.getPosted().size());

        gamepads.releaseAll();
        step(state);
        assertFalse(state.isDown(IosFixtures.FIRE));
        assertEquals(0L, gamepads.getDroppedCount());
    }

    /**
     * A gamepad keeps its slot, the freed slot goes to the next one, and one too many is ignored.
     */
    @Test
    void testSlots()
    {
        final FakePad[] pads = new FakePad[IosGamepads.SLOTS + 1];
        for (int i = 0; i < pads.length; i++)
        {
            pads[i] = new FakePad();
            pads[i].setPressed(GamepadButton.A, true);
            gamepads.connect(pads[i], pads[i]);
            gamepads.connect(pads[i], pads[i]);
        }
        final InputState second = IosFixtures.state();
        gamepads.getDevice(1).attach(second);
        gamepads.poll();
        step(second);
        assertTrue(second.isDown(IosFixtures.FIRE));

        gamepads.disconnect(pads[1]);
        gamepads.disconnect(pads[IosGamepads.SLOTS]);
        step(second);
        assertFalse(second.isDown(IosFixtures.FIRE));

        gamepads.connect(pads[IosGamepads.SLOTS], pads[IosGamepads.SLOTS]);
        gamepads.poll();
        step(second);
        assertTrue(second.isDown(IosFixtures.FIRE));
    }

    /**
     * A slot that does not exist is refused.
     */
    @Test
    void testInvalidSlot()
    {
        assertThrows(IllegalArgumentException.class, () -> gamepads.getDevice(-1));
        assertThrows(IllegalArgumentException.class, () -> gamepads.getDevice(IosGamepads.SLOTS));
    }
}
