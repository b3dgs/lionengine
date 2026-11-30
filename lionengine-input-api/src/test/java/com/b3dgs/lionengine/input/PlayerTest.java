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

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;

/**
 * Test {@link Player}: two local players with separate devices and bindings, assignment, moves, unassignment
 * (REQ-MP-001, ADR-0035, ADR-0099).
 */
final class PlayerTest
{
    /** Jump. */
    private static final Action JUMP = new Action(0, "jump", ActionKind.DIGITAL);
    /** Walk. */
    private static final Action MOVE = new Action(1, "move", ActionKind.ANALOG);
    /** Bindings of the first player: the keyboard. */
    private static final Bindings KEYBOARD = new BindingsBuilder().bind(JUMP, Key.W)
                                                                  .bind(MOVE, Key.A, -1)
                                                                  .bind(MOVE, Key.D, 1)
                                                                  .build();
    /** Bindings of the second player: a gamepad. */
    private static final Bindings GAMEPAD = new BindingsBuilder().bind(JUMP, GamepadButton.A)
                                                                 .bind(MOVE, GamepadAxis.LEFT_X, 1, 0.0)
                                                                 .build();

    /**
     * Creates a detached device.
     *
     * @param inbox The inbox.
     * @param index The device index.
     * @return The device.
     */
    private static DeviceEvents device(InboxSpy inbox, int index)
    {
        return new DeviceEvents(inbox,
                                DeviceEvents.DEFAULT_CAPACITY,
                                new PointerConversion()
                                {
                                    @Override
                                    public boolean contains(double deviceX, double deviceY)
                                    {
                                        return true;
                                    }

                                    @Override
                                    public double toLogicalX(double deviceX)
                                    {
                                        return deviceX;
                                    }

                                    @Override
                                    public double toLogicalY(double deviceY)
                                    {
                                        return deviceY;
                                    }
                                },
                                index,
                                true);
    }

    /**
     * Two players read their own devices through their own bindings.
     */
    @Test
    void testTwoPlayers()
    {
        final InboxSpy inbox = new InboxSpy();
        final Player first = new Player(KEYBOARD);
        final Player second = new Player(GAMEPAD);
        final DeviceEvents keyboard = device(inbox, 0);
        final DeviceEvents gamepad = device(inbox, 1);
        first.assign(keyboard);
        second.assign(gamepad);

        keyboard.press(Key.W);
        keyboard.press(Key.D);
        gamepad.axis(GamepadAxis.LEFT_X, -0.5);
        keyboard.press(GamepadButton.A);
        inbox.deliverAll();
        first.getState().advance();
        second.getState().advance();

        assertTrue(first.getState().wasPressed(JUMP));
        assertEquals(1.0, first.getState().getValue(MOVE));
        assertFalse(second.getState().wasPressed(JUMP));
        assertEquals(-0.5, second.getState().getValue(MOVE));
        assertEquals(List.of(keyboard), first.getDevices());
        assertEquals(List.of(gamepad), second.getDevices());
        assertEquals(KEYBOARD, first.getState().getBindings());
    }

    /**
     * A device assigned to another player moves, releasing what it held in the first one.
     */
    @Test
    void testMove()
    {
        final InboxSpy inbox = new InboxSpy();
        final Player first = new Player(KEYBOARD);
        final Player second = new Player(KEYBOARD);
        final DeviceEvents keyboard = device(inbox, 0);
        first.assign(keyboard);
        first.assign(keyboard);
        assertEquals(1, first.getDevices().size());

        keyboard.press(Key.W);
        inbox.deliverAll();
        first.getState().advance();
        assertTrue(first.getState().isDown(JUMP));

        second.assign(keyboard);
        first.getState().advance();
        assertTrue(first.getState().wasReleased(JUMP));
        assertFalse(first.isAssigned(keyboard));
        assertTrue(second.isAssigned(keyboard));
        assertTrue(first.getDevices().isEmpty());
        assertFalse(first.unassign(keyboard));
        assertTrue(keyboard.isAttachedTo(second.getState()));

        keyboard.release(Key.W);
        keyboard.press(Key.W);
        inbox.deliverAll();
        second.getState().advance();
        assertTrue(second.getState().wasPressed(JUMP));
    }

    /**
     * Unassigning detaches and releases; refusals.
     */
    @Test
    void testUnassign()
    {
        final InboxSpy inbox = new InboxSpy();
        final Player player = new Player(KEYBOARD);
        final DeviceEvents keyboard = device(inbox, 0);
        final DeviceEvents other = device(inbox, 1);
        player.assign(keyboard);
        keyboard.press(Key.W);
        inbox.deliverAll();
        player.getState().advance();

        assertFalse(player.unassign(other));
        assertFalse(player.unassign(null));
        assertFalse(player.isAssigned(null));
        assertTrue(player.unassign(keyboard));
        assertFalse(keyboard.isAttached());
        player.getState().advance();
        assertTrue(player.getState().wasReleased(JUMP));
        assertTrue(player.getDevices().isEmpty());

        keyboard.attach(player.getState());
        assertFalse(player.isAssigned(keyboard));
        assertThrows(IllegalArgumentException.class, () -> player.assign(null));
        assertThrows(IllegalArgumentException.class, () -> new Player(null));
        final List<InputDevice> devices = player.getDevices();
        assertThrows(UnsupportedOperationException.class, () -> devices.add(other));
    }
}
