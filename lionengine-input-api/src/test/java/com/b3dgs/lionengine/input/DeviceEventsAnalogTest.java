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

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.runtime.ControllableClock;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * Test the axes and pointers of {@link DeviceEvents}: posting, the conversion at delivery, exit, detach, drops and
 * allocation (REQ-IN-004, ADR-0040, ADR-0046, ADR-0098).
 */
final class DeviceEventsAnalogTest
{
    /** Events posted and delivered by the allocation test. */
    private static final int EVENTS = 10_000;
    /** Bytes tolerated for the allocation measurement itself: far below one allocation per event. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Action of the right trigger, with no dead zone. */
    private static final Action THROTTLE = new Action(0, "throttle", ActionKind.ANALOG);
    /** Bindings of the tests. */
    private static final Bindings BINDINGS = new BindingsBuilder().bindAxis(THROTTLE, GamepadAxis.RIGHT_TRIGGER, 1, 0.0)
                                                                  .build();

    /**
     * Delivers the inbox and runs one step.
     *
     * @param inbox The inbox.
     * @param state The state.
     */
    private static void step(InboxSpy inbox, InputState state)
    {
        inbox.deliverAll();
        state.advance();
    }

    /**
     * An axis value reaches the state at delivery; the same value is not posted again; detaching sets it back to 0.
     */
    @Test
    void testAxis()
    {
        final InboxSpy inbox = new InboxSpy();
        final DeviceEvents events = new DeviceEvents(inbox);
        final InputState state = new InputState(BINDINGS);
        events.attach(state);

        assertTrue(events.axis(GamepadAxis.RIGHT_TRIGGER, 0.25));
        assertTrue(events.axis(GamepadAxis.RIGHT_TRIGGER, 0.25));
        assertEquals(1, inbox.getPosted().size());
        assertEquals(0.0, state.getValue(THROTTLE));
        step(inbox, state);
        assertEquals(0.25, state.getValue(THROTTLE));

        events.detach();
        state.advance();
        assertEquals(0.0, state.getValue(THROTTLE));

        assertTrue(events.axis(GamepadAxis.RIGHT_TRIGGER, 0.5));
        step(inbox, state);
        assertEquals(0.0, state.getValue(THROTTLE));
    }

    /**
     * A pointer position is converted at its delivery, with the conversion current then, not at its post; an exit
     * keeps the last position, flagged outside.
     */
    @Test
    void testPointerConvertedAtDelivery()
    {
        final InboxSpy inbox = new InboxSpy();
        final Conversion conversion = new Conversion();
        final DeviceEvents events = new DeviceEvents(inbox, conversion);
        final InputState state = new InputState(BINDINGS);
        events.attach(state);

        assertTrue(events.exit(0));
        step(inbox, state);
        assertFalse(state.isPointerInside(0));

        assertTrue(events.move(0, 30.0, 50.0));
        conversion.scale = 2.0;
        step(inbox, state);
        assertEquals(10.0, state.getPointerX(0));
        assertEquals(20.0, state.getPointerY(0));
        assertTrue(state.isPointerInside(0));

        assertTrue(events.move(0, 5.0, 50.0));
        step(inbox, state);
        assertEquals(-2.5, state.getPointerX(0));
        assertFalse(state.isPointerInside(0));

        events.move(0, 30.0, 50.0);
        events.exit(0);
        step(inbox, state);
        assertEquals(10.0, state.getPointerX(0));
        assertEquals(20.0, state.getPointerY(0));
        assertFalse(state.isPointerInside(0));
    }

    /**
     * Detaching flags the pointers the device moved outside, keeping their position; a detached device moves nothing.
     */
    @Test
    void testDetachPointer()
    {
        final InboxSpy inbox = new InboxSpy();
        final DeviceEvents events = new DeviceEvents(inbox);
        final InputState state = new InputState(BINDINGS);
        events.attach(state);

        events.move(3, 7.0, 8.0);
        step(inbox, state);
        assertTrue(state.isPointerInside(3));

        events.detach();
        state.advance();
        assertFalse(state.isPointerInside(3));
        assertEquals(7.0, state.getPointerX(3));

        events.move(3, 1.0, 2.0);
        events.exit(3);
        step(inbox, state);
        assertEquals(7.0, state.getPointerX(3));
        assertFalse(state.isPointerInside(3));
    }

    /**
     * Any number of moves of a pointer between two frames take one event, the last position winning, so a press
     * posted after them is never dropped; the moves of another pointer take their own event.
     */
    @Test
    void testMovesMerged()
    {
        final InboxSpy inbox = new InboxSpy();
        final DeviceEvents events = new DeviceEvents(inbox, 4, DeviceEvents.IDENTITY, 0, true);
        final InputState state = new InputState(BINDINGS);
        events.attach(state);

        for (int i = 0; i < 5_000; i++)
        {
            assertTrue(events.move(0, i, -i));
            assertTrue(events.move(1, 2.0 * i, 1.0));
        }
        assertTrue(events.press(Key.SPACE));
        assertEquals(3, inbox.getPendingCount());
        assertEquals(0L, events.getDroppedCount());

        step(inbox, state);
        assertEquals(4_999.0, state.getPointerX(0));
        assertEquals(-4_999.0, state.getPointerY(0));
        assertEquals(9_998.0, state.getPointerX(1));
        assertEquals(Key.SPACE, state.getPressedCode());

        assertTrue(events.move(0, 7.0, 8.0));
        step(inbox, state);
        assertEquals(7.0, state.getPointerX(0));
        assertEquals(8.0, state.getPointerY(0));
    }

    /**
     * A move posted after an exit of its pointer, or after a connection change, is delivered after it, never merged
     * into a move that waits from before: the pointer ends inside, at the last position.
     */
    @Test
    void testMoveAfterExitNotMerged()
    {
        final InboxSpy inbox = new InboxSpy();
        final DeviceEvents events = new DeviceEvents(inbox, 8, DeviceEvents.IDENTITY, 0, true);
        final InputState state = new InputState(BINDINGS);
        events.attach(state);

        assertTrue(events.move(0, 1.0, 1.0));
        assertTrue(events.exit(0));
        assertTrue(events.move(0, 2.0, 3.0));
        assertTrue(events.move(0, 4.0, 5.0));
        step(inbox, state);
        assertEquals(4.0, state.getPointerX(0));
        assertEquals(5.0, state.getPointerY(0));
        assertTrue(state.isPointerInside(0));

        assertTrue(events.move(0, 6.0, 6.0));
        assertTrue(events.disconnect());
        assertTrue(events.connect());
        assertTrue(events.move(0, 9.0, 9.0));
        step(inbox, state);
        assertEquals(9.0, state.getPointerX(0));
        assertTrue(state.isPointerInside(0));
        assertEquals(0L, events.getDroppedCount());
    }

    /**
     * The moves of a pointer and the values of an axis are merged into their own event and do not take the ring; the
     * other events share the ring: when it is full they are dropped and counted, as a move the inbox rejects. A dropped
     * axis value, posted after a release of everything, is posted again.
     */
    @Test
    void testDropped()
    {
        final InboxSpy inbox = new InboxSpy();
        final DeviceEvents events = new DeviceEvents(inbox, 1, DeviceEvents.IDENTITY, 0, true);
        final InputState state = new InputState(BINDINGS);
        events.attach(state);

        assertTrue(events.move(0, 1.0, 1.0));
        assertTrue(events.move(0, 2.0, 2.0));
        assertTrue(events.exit(0));
        assertTrue(events.axis(GamepadAxis.RIGHT_TRIGGER, 0.5));
        assertTrue(events.axis(GamepadAxis.RIGHT_TRIGGER, 1.0));
        // A move after the exit cannot be merged into the move that waits before it: it needs the ring, which is full.
        assertFalse(events.move(0, 3.0, 3.0));
        assertEquals(1L, events.getDroppedCount());

        // An inbox of one event: the first move takes it, the move of another pointer is rejected and counted.
        final DeviceEvents small = new DeviceEvents(new InboxSpy(1), 4, DeviceEvents.IDENTITY, 0, true);
        assertTrue(small.move(0, 1.0, 1.0));
        assertFalse(small.move(1, 1.0, 1.0));
        assertTrue(small.move(0, 2.0, 2.0));
        assertEquals(1L, small.getDroppedCount());

        step(inbox, state);
        assertEquals(1.0, state.getValue(THROTTLE));

        assertTrue(events.axis(GamepadAxis.RIGHT_TRIGGER, 0.75));
        assertTrue(events.releaseAll());
        assertFalse(events.axis(GamepadAxis.RIGHT_TRIGGER, 0.25));
        step(inbox, state);
        assertEquals(0.0, state.getValue(THROTTLE));
        assertTrue(events.axis(GamepadAxis.RIGHT_TRIGGER, 0.25));
        step(inbox, state);
        assertEquals(0.25, state.getValue(THROTTLE));
    }

    /**
     * Invalid arguments are refused.
     */
    @Test
    void testArguments()
    {
        final InboxSpy inbox = new InboxSpy();
        final DeviceEvents events = new DeviceEvents(inbox, 1, DeviceEvents.IDENTITY, 0, true);

        assertThrows(IllegalArgumentException.class, () -> new DeviceEvents(inbox, 1, null, 0, true));
        final Conversion conversion = new Conversion();
        assertThrows(IllegalArgumentException.class, () -> new DeviceEvents(null, 1, conversion, 0, true));
        assertThrows(IllegalArgumentException.class, () -> events.axis(Key.A, 0.0));
        assertThrows(IllegalArgumentException.class, () -> events.axis(GamepadAxis.LEFT_X, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> events.press(GamepadAxis.LEFT_X));
        assertThrows(IllegalArgumentException.class, () -> events.move(-1, 0.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> events.move(InputState.POINTERS, 0.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> events.move(0, Double.NaN, 0.0));
        assertThrows(IllegalArgumentException.class, () -> events.move(0, 0.0, Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> events.exit(InputState.POINTERS));
        assertTrue(inbox.getPosted().isEmpty());
    }

    /**
     * Posting and delivering axis values and pointer positions through the inbox of a game loop allocates nothing,
     * measured in steady state by {@link AllocationMeasure}.
     */
    @Test
    void testNoAllocation()
    {
        final Inbox inbox = new GameLoop(LoopConfig.DEFAULT, new ControllableClock(), new Log(), step ->
        {
            // No step in this test.
        }, (alpha, delta) ->
        {
            // No rendering in this test.
        }).getInbox();
        final DeviceEvents events = new DeviceEvents(inbox, new Conversion());
        final InputState state = new InputState(BINDINGS);
        events.attach(state);
        final double[] sum = new double[1];
        final Runnable round = () -> sum[0] = play(events, inbox, state);

        final long allocated = AllocationMeasure.steadyState(round, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(sum[0] > 0.0);
    }

    /**
     * Posts axis values, pointer positions and pointer exits, each triple followed by a delivery and a step.
     *
     * @param events The device.
     * @param inbox The inbox.
     * @param state The state.
     * @return The sum of the action values and pointer positions seen by the steps.
     */
    private static double play(DeviceEvents events, Inbox inbox, InputState state)
    {
        double sum = 0.0;
        for (int i = 0; i < EVENTS; i++)
        {
            events.axis(GamepadAxis.RIGHT_TRIGGER, (i & 1) * 0.5);
            events.move(0, i, i);
            events.exit(0);
            inbox.deliverAll();
            state.advance();
            sum += state.getValue(THROTTLE) + state.getPointerX(0);
        }
        return sum;
    }

    /**
     * Conversion of the tests: a frame presented at (10, 10), 100 device pixels wide and high, with a mutable scale.
     */
    private static final class Conversion implements PointerConversion
    {
        /** Offset of the presented frame, in device pixels. */
        private static final double OFFSET = 10.0;
        /** Size of the presented frame, in device pixels. */
        private static final double SIZE = 100.0;

        /** Scale from logical-frame pixels to device pixels. */
        private double scale = 1.0;

        @Override
        public boolean contains(double deviceX, double deviceY)
        {
            return deviceX >= OFFSET && deviceY >= OFFSET && deviceX < OFFSET + SIZE && deviceY < OFFSET + SIZE;
        }

        @Override
        public double toLogicalX(double deviceX)
        {
            return (deviceX - OFFSET) / scale;
        }

        @Override
        public double toLogicalY(double deviceY)
        {
            return (deviceY - OFFSET) / scale;
        }
    }
}
