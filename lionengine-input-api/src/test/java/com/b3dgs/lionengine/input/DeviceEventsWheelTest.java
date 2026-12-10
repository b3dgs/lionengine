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
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.InboxSpy;

/**
 * Binds the {@link WheelDeviceContract} to {@link DeviceEvents}, whose platform wheel event is its own
 * {@link DeviceEvents#wheel(double)}, and tests its arguments, drops, disconnection and focus loss (REQ-IN-009,
 * ADR-0351).
 */
final class DeviceEventsWheelTest extends WheelDeviceContract
{
    /** Action bound to a notch turned down. */
    private static final Action DOWN = new Action(0, "down", ActionKind.DIGITAL);
    /** Bindings of the tests. */
    private static final Bindings BINDINGS = new BindingsBuilder().bind(DOWN, PointerButton.WHEEL_DOWN).build();
    /** Identity conversion. */
    private static final PointerConversion IDENTITY = new PointerConversion()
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
    };

    @Override
    protected InputDevice createDevice(Inbox inbox)
    {
        return new DeviceEvents(inbox, DeviceEvents.DEFAULT_CAPACITY);
    }

    @Override
    protected void wheel(InputDevice device, double notches)
    {
        ((DeviceEvents) device).wheel(notches);
    }

    /**
     * A turn that is not finite is refused.
     *
     * @param notches The turn.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY
    })
    void testNotFinite(double notches)
    {
        final DeviceEvents events = new DeviceEvents(new InboxSpy(), 1);

        assertThrows(IllegalArgumentException.class, () -> events.wheel(notches));
    }

    /**
     * A notch posts a press and a release, a fraction or a zero turn nothing.
     */
    @Test
    void testPosted()
    {
        final InboxSpy inbox = new InboxSpy();
        final DeviceEvents events = new DeviceEvents(inbox, DeviceEvents.DEFAULT_CAPACITY);

        assertTrue(events.wheel(0.0));
        assertTrue(events.wheel(0.25));
        assertTrue(inbox.getPosted().isEmpty());
        assertTrue(events.wheel(2.0));
        assertEquals(2, inbox.getPosted().size());
    }

    /**
     * A notch whose release does not fit in the ring is dropped and counted: its code stays held until the release of
     * the next notch.
     */
    @Test
    void testDropped()
    {
        final InboxSpy inbox = new InboxSpy();
        final DeviceEvents events = new DeviceEvents(inbox, 1);
        final InputState state = new InputState(BINDINGS);
        events.attach(state);

        assertFalse(events.wheel(1.0));
        assertEquals(1L, events.getDroppedCount());
        inbox.deliverAll();
        state.advance();
        assertTrue(state.wasPressed(DOWN));
        assertTrue(state.isDown(DOWN));

        assertTrue(events.wheel(1.0));
        assertEquals(1L, events.getDroppedCount());
        inbox.deliverAll();
        state.advance();
        assertFalse(state.wasPressed(DOWN));
        assertTrue(state.wasReleased(DOWN));
        assertFalse(state.isDown(DOWN));
    }

    /**
     * A disconnected device posts no notch.
     */
    @Test
    void testDisconnected()
    {
        final InboxSpy inbox = new InboxSpy();
        final DeviceEvents events = new DeviceEvents(inbox, 1, IDENTITY, 0, false);

        assertTrue(events.wheel(3.0));
        assertTrue(inbox.getPosted().isEmpty());
    }

    /**
     * A release of everything drops the fraction of a notch held.
     */
    @Test
    void testFocusLostDropsFraction()
    {
        final InboxSpy inbox = new InboxSpy();
        final DeviceEvents events = new DeviceEvents(inbox, DeviceEvents.DEFAULT_CAPACITY);
        final InputState state = new InputState(BINDINGS);
        events.attach(state);

        assertTrue(events.wheel(0.75));
        assertTrue(events.releaseAll());
        assertTrue(events.wheel(0.5));
        inbox.deliverAll();
        state.advance();
        assertFalse(state.wasPressed(DOWN));
    }
}
