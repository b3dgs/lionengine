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
package com.b3dgs.lionengine.input.sdl;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;

/**
 * Tests the rumble of the gamepad slots on fake SDL calls: the requests packed for SDL, the motors read at the opening,
 * the focus, the removal and the allocation (REQ-IN-007, ADR-0202).
 */
final class GamepadSlotsRumbleTest
{
    /** SDL instance id of the gamepad of the tests. */
    private static final int ID = 4;
    /** Rounds of the allocation test. */
    private static final int ROUNDS = 10_000;
    /** Bytes tolerated for the allocation measurement itself: far below one allocation per request. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /** SDL calls. */
    private final FakeSdl sdl = new FakeSdl();
    /** Inbox of the slots. */
    private final InboxSpy inbox = new InboxSpy();
    /** Slots of the tests, one. */
    private final GamepadSlots slots = new GamepadSlots(sdl, inbox, 1, 1);

    /**
     * Plugs the gamepad of the tests in and delivers its connection.
     *
     * @return The device of its slot.
     */
    private InputDevice plug()
    {
        final InputDevice device = slots.get(0);
        device.attach(new InputState(new BindingsBuilder().build()));
        slots.added(ID);
        inbox.deliverAll();
        return device;
    }

    /**
     * A request packs the 16-bit intensities and the milliseconds; intensities that round to zero stop.
     */
    @Test
    void testPack()
    {
        final long request = SdlSlot.pack(1.0, 0.5, InputDevice.MAX_RUMBLE_SECONDS);

        assertEquals(SdlSlot.FULL, SdlSlot.getLow(request));
        assertEquals(32_768, SdlSlot.getHigh(request));
        assertEquals(10_000, SdlSlot.getMillis(request));
        assertEquals(1, SdlSlot.getMillis(SdlSlot.pack(0.0, 1.0, 0.000_1)));
        assertEquals(SdlSlot.STOP, SdlSlot.pack(0.000_001, 0.0, 1.0));
        assertEquals(SdlSlot.STOP, SdlSlot.pack(0.0, 0.0, 1.0));
    }

    /**
     * A gamepad without motors cannot rumble, and its requests reach no SDL call.
     */
    @Test
    void testMotorless()
    {
        sdl.motorless(ID);
        final InputDevice device = plug();

        assertTrue(device.isConnected());
        assertFalse(device.canRumble());
        device.rumble(1.0, 1.0, 1.0);
        device.stopRumble();
        slots.applyRumble();
        slots.focusLost();
        assertEquals(0, sdl.getRumbleCalls());
    }

    /**
     * Without the input focus the requests are dropped; a focus loss stops the rumble running.
     */
    @Test
    void testFocus()
    {
        final InputDevice device = plug();
        assertTrue(device.canRumble());

        device.rumble(1.0, 0.0, 0.5);
        slots.applyRumble();
        assertArrayEquals(new int[]
        {
            SdlSlot.FULL, 0, 500
        }, sdl.getRumble(ID));

        device.rumble(0.5, 0.5, 0.5);
        slots.focusLost();
        assertArrayEquals(new int[3], sdl.getRumble(ID));
        slots.applyRumble();
        assertArrayEquals(new int[3], sdl.getRumble(ID));

        device.rumble(0.5, 0.5, 0.5);
        slots.applyRumble();
        assertArrayEquals(new int[3], sdl.getRumble(ID));
        assertEquals(2, sdl.getRumbleCalls());

        slots.setFocused(true);
        device.rumble(0.0, 1.0, 0.25);
        slots.applyRumble();
        assertArrayEquals(new int[]
        {
            0, SdlSlot.FULL, 250
        }, sdl.getRumble(ID));
    }

    /**
     * A request waiting when the gamepad is removed is dropped; the slot cannot rumble once the removal is delivered.
     */
    @Test
    void testRemoved()
    {
        final InputDevice device = plug();

        device.rumble(1.0, 1.0, 1.0);
        slots.removed(ID);
        slots.applyRumble();
        assertEquals(0, sdl.getRumbleCalls());
        inbox.deliverAll();
        assertFalse(device.canRumble());
    }

    /**
     * Asking a rumble and giving it to SDL allocate nothing.
     */
    @Test
    void testAllocation()
    {
        final InputDevice device = plug();
        final Runnable round = () ->
        {
            for (int i = 0; i < ROUNDS; i++)
            {
                device.rumble(i % 2 == 0 ? 1.0 : 0.5, 0.25, 0.5);
                slots.applyRumble();
                device.stopRumble();
                slots.applyRumble();
            }
        };

        final long allocated = AllocationMeasure.steadyState(round, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }
}
