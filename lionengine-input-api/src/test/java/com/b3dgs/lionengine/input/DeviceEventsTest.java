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
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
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
 * Test {@link DeviceEvents}: arguments, the ring of reused events, drops and allocation (REQ-IN-002, REQ-IN-003,
 * ADR-0040, ADR-0097).
 */
final class DeviceEventsTest
{
    /** Events posted and delivered by the allocation test. */
    private static final int EVENTS = 10_000;
    /** Bytes tolerated for the allocation measurement itself: far below one allocation per event. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Action bound to space. */
    private static final Action JUMP = new Action(0, "jump", ActionKind.DIGITAL);
    /** Bindings of the tests. */
    private static final Bindings BINDINGS = new BindingsBuilder().bind(JUMP, Key.SPACE).build();

    /**
     * Invalid arguments are refused.
     */
    @Test
    void testArguments()
    {
        final InboxSpy inbox = new InboxSpy();
        final DeviceEvents events = new DeviceEvents(inbox, 1, DeviceEvents.IDENTITY, 0, true);

        assertThrows(IllegalArgumentException.class, () -> new DeviceEvents(null, 1, DeviceEvents.IDENTITY, 0, true));
        assertThrows(IllegalArgumentException.class, () -> new DeviceEvents(inbox, 0, DeviceEvents.IDENTITY, 0, true));
        assertThrows(IllegalArgumentException.class, () -> events.press(0));
        assertThrows(IllegalArgumentException.class, () -> events.release(InputCodes.LIMIT));
        assertEquals(0L, events.getDroppedCount());
    }

    /**
     * Events are reused through the ring: when the next one still waits for its delivery, the press is dropped and
     * counted; once delivered, it is reused.
     */
    @Test
    void testRingFull()
    {
        final InboxSpy inbox = new InboxSpy();
        final DeviceEvents events = new DeviceEvents(inbox, 2, DeviceEvents.IDENTITY, 0, true);
        final InputState state = new InputState(BINDINGS);
        events.attach(state);

        assertTrue(events.press(Key.SPACE));
        assertTrue(events.release(Key.SPACE));
        assertFalse(events.press(Key.SPACE));
        assertEquals(1L, events.getDroppedCount());
        assertEquals(2, inbox.getPosted().size());
        assertNotSame(inbox.getPosted().get(0), inbox.getPosted().get(1));

        inbox.deliverAll();
        state.advance();
        assertTrue(state.wasPressed(JUMP));
        assertTrue(state.wasReleased(JUMP));

        assertTrue(events.press(Key.SPACE));
        assertSame(inbox.getPosted().get(0), inbox.getPosted().get(2));
        inbox.deliverAll();
        state.advance();
        assertTrue(state.isDown(JUMP));
    }

    /**
     * A press rejected by the inbox is dropped and counted, and posted again by the next press of its code.
     */
    @Test
    void testInboxFull()
    {
        final InboxSpy inbox = new InboxSpy(1);
        final DeviceEvents events = new DeviceEvents(inbox);
        final InputState state = new InputState(BINDINGS);
        events.attach(state);

        assertTrue(events.press(Key.A));
        assertFalse(events.press(Key.SPACE));
        assertEquals(1L, events.getDroppedCount());

        inbox.deliverAll();
        assertTrue(events.press(Key.SPACE));
        inbox.deliverAll();
        state.advance();
        assertTrue(state.wasPressed(JUMP));
        assertEquals(1L, events.getDroppedCount());
    }

    /**
     * A release of a code that was never pressed is not posted.
     */
    @Test
    void testReleaseNotPressed()
    {
        final InboxSpy inbox = new InboxSpy();
        final DeviceEvents events = new DeviceEvents(inbox, 1, DeviceEvents.IDENTITY, 0, true);

        assertTrue(events.release(Key.SPACE));
        assertTrue(inbox.getPosted().isEmpty());
    }

    /**
     * Posting and delivering presses and releases through the inbox of a game loop allocates nothing, measured in
     * steady state by {@link AllocationMeasure}.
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
        final DeviceEvents events = new DeviceEvents(inbox);
        final InputState state = new InputState(BINDINGS);
        events.attach(state);
        final int[] pressed = new int[1];
        final Runnable round = () -> pressed[0] = play(events, inbox, state);

        final long allocated = AllocationMeasure.steadyState(round, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertEquals(EVENTS, pressed[0]);
    }

    /**
     * Posts presses and releases, each pair followed by a delivery and a step.
     *
     * @param events The device.
     * @param inbox The inbox.
     * @param state The state.
     * @return The number of steps that saw a press of the action.
     */
    private static int play(DeviceEvents events, Inbox inbox, InputState state)
    {
        int pressed = 0;
        for (int i = 0; i < EVENTS; i++)
        {
            events.press(Key.SPACE);
            events.release(Key.SPACE);
            inbox.deliverAll();
            state.advance();
            pressed += state.wasPressed(JUMP) ? 1 : 0;
        }
        return pressed;
    }
}
