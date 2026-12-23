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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.InboxSpy;

/**
 * Test the gamepad and the rumble of a {@link Player} (REQ-IN-007, REQ-MP-001, ADR-0202, ADR-0472).
 */
final class PlayerRumbleTest
{
    /** Steps of the allocation test. */
    private static final int STEPS = 10_000;
    /** Bytes tolerated for the allocation measurement itself: far below one allocation per step. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /** Inbox of the devices. */
    private final InboxSpy inbox = new InboxSpy();
    /** Player under test. */
    private final Player player = new Player(new BindingsBuilder().build());

    /**
     * Every device of the player that can rumble does; the one of another player, one moved away and one without motor
     * do not.
     */
    @Test
    void testRumble()
    {
        final Motors phone = new Motors(0, true);
        final Motors gamepad = new Motors(1, true);
        final Motors keyboard = new Motors(2, false);
        final Motors moved = new Motors(3, true);
        player.assign(phone);
        player.assign(gamepad);
        player.assign(keyboard);
        player.assign(moved);
        new Player(new BindingsBuilder().build()).assign(moved);

        player.rumble(0.5, 1.0, 0.25);
        assertEquals("rumble 0.5 1.0 0.25;", phone.calls.toString());
        assertEquals(phone.calls.toString(), gamepad.calls.toString());
        assertEquals("", keyboard.calls.toString());
        assertEquals("", moved.calls.toString());

        player.stopRumble();
        assertTrue(gamepad.calls.toString().endsWith(";stop;"));
        assertEquals("", moved.calls.toString());
    }

    /**
     * Turning the rumble off stops it and ignores the requests until it is on again.
     */
    @Test
    void testSetRumble()
    {
        final Motors gamepad = new Motors(1, true);
        player.assign(gamepad);
        assertTrue(player.isRumbleEnabled());

        player.setRumble(false);
        assertFalse(player.isRumbleEnabled());
        player.rumble(1.0, 1.0, 1.0);
        assertEquals("stop;", gamepad.calls.toString());

        player.setRumble(true);
        player.rumble(1.0, 1.0, 1.0);
        assertEquals("stop;rumble 1.0 1.0 1.0;", gamepad.calls.toString());
    }

    /**
     * The arguments are checked even without device and with the rumble off.
     *
     * @param low The heavy motor.
     * @param high The light motor.
     * @param seconds The duration.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "-0.1, 0, 1", "0, 1.1, 1", "0, 0, 0", "0, 0, 10.5", "NaN, 0, 1"
    })
    void testArguments(double low, double high, double seconds)
    {
        player.setRumble(false);

        assertThrows(IllegalArgumentException.class, () -> player.rumble(low, high, seconds));
    }

    /**
     * A gamepad is a connected device of index 1 or more: neither the keyboard nor an empty slot is one, and a slot
     * counts as soon as its gamepad is plugged in.
     */
    @Test
    void testGamepadConnected()
    {
        final FakeDevice keyboard = new FakeDevice(inbox, player.getState(), 0, true);
        final FakeDevice slot = new FakeDevice(inbox, player.getState(), 1, false);
        player.assign(keyboard);
        assertFalse(player.isGamepadConnected());
        player.assign(slot);
        assertFalse(player.isGamepadConnected());

        slot.connect();
        inbox.deliverAll();
        assertTrue(player.isGamepadConnected());

        slot.disconnect();
        inbox.deliverAll();
        assertFalse(player.isGamepadConnected());

        slot.connect();
        inbox.deliverAll();
        player.unassign(slot);
        assertFalse(player.isGamepadConnected());
    }

    /**
     * Asking for the gamepad and rumbling at each step allocates nothing.
     */
    @Test
    void testNoAllocation()
    {
        player.assign(new FakeDevice(inbox, player.getState(), 0, true));
        player.assign(new FakeDevice(inbox, player.getState(), 1, false));
        final int[] connected = new int[1];
        final Runnable round = () ->
        {
            for (int i = 0; i < STEPS; i++)
            {
                connected[0] += player.isGamepadConnected() ? 1 : 0;
                player.rumble(1.0, 1.0, 1.0);
            }
        };

        final long allocated = AllocationMeasure.steadyState(round, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertEquals(0, connected[0]);
    }

    /**
     * Device that writes down what is asked to its motors.
     */
    private final class Motors extends AdapterDevice
    {
        /** Whether it has motors. */
        private final boolean motors;
        /** Calls received. */
        private final StringBuilder calls = new StringBuilder();

        /**
         * Creates a connected device.
         *
         * @param index The device index.
         * @param motors {@code true} if it can rumble.
         */
        Motors(int index, boolean motors)
        {
            super(new DeviceEvents(inbox, index, true));
            this.motors = motors;
        }

        @Override
        public boolean canRumble()
        {
            return motors;
        }

        @Override
        public void rumble(double low, double high, double seconds)
        {
            calls.append("rumble ").append(low).append(' ').append(high).append(' ').append(seconds).append(';');
        }

        @Override
        public void stopRumble()
        {
            if (motors)
            {
                calls.append("stop;");
            }
        }
    }
}
