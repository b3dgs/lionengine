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

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.InboxEvent;

/**
 * Fake input device: posts presses and releases of engine codes to an inbox, as an adapter does from its platform
 * thread, and applies them to an {@link InputState} at delivery (REQ-IN-001, REQ-IN-003, ADR-0040, ADR-0045,
 * ADR-0096).
 *
 * <p>
 * Published in the {@code input-api} test JAR. Events are preallocated and reused in turn, so posting allocates
 * nothing: at most {@link #CAPACITY} posts may wait for one delivery. Posts come from one thread at a time (the test
 * thread, or one producer thread).
 * </p>
 */
public final class FakeDevice
{
    /** Number of events that may wait for one delivery. */
    public static final int CAPACITY = 256;

    /** Inbox posted to. */
    private final Inbox inbox;
    /** Reused events. */
    private final CodeEvent[] events = new CodeEvent[CAPACITY];
    /** Index of the next event to use. */
    private int next;

    /**
     * Creates a device.
     *
     * @param inbox The inbox of the loop (never {@code null}).
     * @param target The state the events are applied to (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public FakeDevice(Inbox inbox, InputState target)
    {
        if (inbox == null || target == null)
        {
            throw new IllegalArgumentException("Inbox and target must not be null");
        }
        this.inbox = inbox;
        for (int i = 0; i < CAPACITY; i++)
        {
            events[i] = new CodeEvent(target);
        }
    }

    /**
     * Posts the press of a code.
     *
     * @param code The input code.
     * @throws IllegalStateException If the inbox rejects the event.
     */
    public void press(int code)
    {
        post(code, true);
    }

    /**
     * Posts the release of a code.
     *
     * @param code The input code.
     * @throws IllegalStateException If the inbox rejects the event.
     */
    public void release(int code)
    {
        post(code, false);
    }

    /**
     * Posts the press then the release of a code, as a short tap.
     *
     * @param code The input code.
     * @throws IllegalStateException If the inbox rejects an event.
     */
    public void tap(int code)
    {
        press(code);
        release(code);
    }

    /**
     * Posts one event.
     *
     * @param code The input code.
     * @param down {@code true} for a press, {@code false} for a release.
     * @throws IllegalStateException If the inbox rejects the event.
     */
    private void post(int code, boolean down)
    {
        final CodeEvent event = events[next];
        next = (next + 1) % CAPACITY;
        event.code = code;
        event.down = down;
        if (!inbox.post(event))
        {
            throw new IllegalStateException("Inbox full");
        }
    }

    /**
     * Press or release of one code, applied at delivery.
     */
    private static final class CodeEvent implements InboxEvent
    {
        /** Target state. */
        private final InputState target;
        /** Code. */
        private int code;
        /** {@code true} for a press. */
        private boolean down;

        /**
         * Creates an event.
         *
         * @param target The target state.
         */
        CodeEvent(InputState target)
        {
            this.target = target;
        }

        @Override
        public void deliver()
        {
            if (down)
            {
                target.press(code);
            }
            else
            {
                target.release(code);
            }
        }
    }
}
