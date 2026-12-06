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
package com.b3dgs.lionengine.showcase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.FakeDevice;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;

/**
 * Test {@link GamepadSeats}: the slots attached to the seats in order, the hot-plug told by the label and the second
 * seat advanced with its own bindings (REQ-IN-002, REQ-IN-004, ADR-0138).
 */
final class GamepadSeatsTest
{
    /** The texts, in English. */
    private static final GameStrings STRINGS = TestStrings.create();
    /** Action of the first seat. */
    private static final Action FIRST_JUMP = new Action(0, "jump", ActionKind.DIGITAL);
    /** Action of the second seat. */
    private static final Action SECOND_JUMP = new Action(0, "jump", ActionKind.DIGITAL);
    /** Label with no gamepad. */
    private static final String NONE = "PAD 1: OFF   PAD 2: OFF";

    /** The inbox of the devices. */
    private final InboxSpy inbox = new InboxSpy();
    /** State of the first player. */
    private InputState first;
    /** The seats. */
    private GamepadSeats seats;
    /** Gamepad slots, disconnected. */
    private List<FakeDevice> pads;

    /**
     * Creates the seats and three slots of each test.
     */
    @BeforeEach
    void prepare()
    {
        first = new InputState(new BindingsBuilder().bind(FIRST_JUMP, GamepadButton.A).build());
        final Bindings second = new BindingsBuilder().bind(SECOND_JUMP, GamepadButton.A).build();
        seats = new GamepadSeats(first, second);
        final InputState idle = new InputState(new BindingsBuilder().build());
        pads = List.of(new FakeDevice(inbox, idle, 1, false),
                       new FakeDevice(inbox, idle, 2, false),
                       new FakeDevice(inbox, idle, 3, false));
    }

    /**
     * Delivers the events and advances the seats, as a step does.
     */
    private void step()
    {
        inbox.deliverAll();
        first.advance();
        seats.advance();
    }

    /**
     * Without slots the seats have no label and no gamepad.
     */
    @Test
    void testNoSlots()
    {
        seats.advance();
        seats.attach(List.of());

        assertEquals("", seats.getLabel(STRINGS));
        assertFalse(seats.isConnected(0));
        assertFalse(seats.isConnected(1));
        assertSame(first, seats.getState(0));
    }

    /**
     * A missing slot is refused.
     */
    @Test
    void testNullSlot()
    {
        final List<InputDevice> slots = new ArrayList<>();
        slots.add(null);

        assertThrows(IllegalArgumentException.class, () -> seats.attach(slots));
    }

    /**
     * The slots are attached to the seats in order, the extra slot is left alone, and the label follows the hot-plug.
     */
    @Test
    void testHotPlug()
    {
        seats.attach(List.<InputDevice>copyOf(pads));
        assertEquals(NONE, seats.getLabel(STRINGS));
        assertTrue(pads.get(0).isAttachedTo(first));
        assertTrue(pads.get(1).isAttachedTo(seats.getState(1)));
        assertFalse(pads.get(2).isAttached() && pads.get(2).isAttachedTo(first));

        pads.get(1).connect();
        step();
        assertEquals("PAD 1: OFF   PAD 2: ON", seats.getLabel(STRINGS));
        assertTrue(seats.isConnected(1));
        assertTrue(seats.getState(1).wasConnected(2));

        pads.get(0).connect();
        pads.get(1).disconnect();
        step();
        assertEquals("PAD 1: ON   PAD 2: OFF", seats.getLabel(STRINGS));

        pads.get(0).disconnect();
        step();
        assertEquals(NONE, seats.getLabel(STRINGS));
    }

    /**
     * Each gamepad presses the actions of its own seat only.
     */
    @Test
    void testSeatsAreSeparate()
    {
        seats.attach(List.<InputDevice>copyOf(pads));
        pads.get(0).connect();
        pads.get(1).connect();
        step();

        pads.get(1).press(GamepadButton.A);
        step();
        assertTrue(seats.getState(1).wasPressed(SECOND_JUMP));
        assertFalse(first.wasPressed(FIRST_JUMP));
        pads.get(1).release(GamepadButton.A);
        pads.get(0).press(GamepadButton.A);
        step();
        assertTrue(first.wasPressed(FIRST_JUMP));
        assertFalse(seats.getState(1).isDown(SECOND_JUMP));
    }

    /**
     * Bindings given to the second seat replace its own, and a slot of a third gamepad changes nothing.
     */
    @Test
    void testSetBindings()
    {
        seats.attach(List.<InputDevice>copyOf(pads));
        pads.get(1).connect();
        step();
        final Action other = new Action(1, "other", ActionKind.DIGITAL);
        seats.setBindings(new BindingsBuilder().bind(other, GamepadButton.B).build());

        pads.get(1).press(GamepadButton.B);
        pads.get(2).connect();
        pads.get(2).press(GamepadButton.B);
        step();

        assertTrue(seats.getState(1).wasPressed(other));
        assertEquals("PAD 1: OFF   PAD 2: ON", seats.getLabel(STRINGS));
    }
}
