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

import java.util.concurrent.atomic.AtomicLong;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.InboxEvent;

/**
 * The raw events of one input device on their way to an {@link InputState}: what an adapter calls from its platform
 * thread, and the {@link InputDevice} it gives the game (REQ-IN-002, REQ-IN-003, ADR-0035, ADR-0040, ADR-0097).
 *
 * <p>
 * {@link #press(int)} and {@link #release(int)} post an inbox event taken from a ring of {@code capacity} preallocated
 * events, so posting allocates nothing. Each event is freed at its delivery, on the runtime thread, where it applies
 * the press or release to the attached state. When the next event of the ring still waits for its delivery, or the
 * inbox rejects it, the press or release is dropped and counted ({@link #getDroppedCount()}). A press of a code
 * already pressed (key repeat) and a release of a code not pressed are not posted.
 * </p>
 *
 * <p>
 * Threads: {@link #press(int)} and {@link #release(int)} from one platform thread at a time;
 * {@link #getDroppedCount()} from any thread; {@link #attach(InputState)}, {@link #detach()} and {@link #isAttached()}
 * on the runtime thread, or on the application thread before the loop starts.
 * </p>
 *
 * @since 11.0.0
 */
public final class DeviceEvents implements InputDevice
{
    /** Default number of events that may wait for one delivery: the default inbox capacity of the loop. */
    public static final int DEFAULT_CAPACITY = 1024;

    /** Inbox posted to. */
    private final Inbox inbox;
    /** Ring of reused events. */
    private final CodeEvent[] events;
    /** Whether each code is posted as pressed, by code (platform thread). */
    private final boolean[] posted = new boolean[InputCodes.LIMIT];
    /** Runtime side: the attached state and the codes pressed in it. */
    private final DeviceRoute route = new DeviceRoute();
    /** Number of dropped presses and releases. */
    private final AtomicLong dropped = new AtomicLong();
    /** Index of the next event of the ring (platform thread). */
    private int next;

    /**
     * Creates the events of a device, detached.
     *
     * @param inbox The inbox of the loop (never {@code null}).
     * @param capacity The number of events that may wait for one delivery (strictly positive), usually
     *            {@link #DEFAULT_CAPACITY} or the inbox capacity of the loop.
     * @throws IllegalArgumentException If {@code inbox} is {@code null} or {@code capacity} is not strictly positive.
     */
    public DeviceEvents(Inbox inbox, int capacity)
    {
        if (inbox == null)
        {
            throw new IllegalArgumentException("Inbox must not be null");
        }
        if (capacity < 1)
        {
            throw new IllegalArgumentException("Capacity must be strictly positive: " + capacity);
        }
        this.inbox = inbox;
        events = new CodeEvent[capacity];
        for (int i = 0; i < capacity; i++)
        {
            events[i] = new CodeEvent(route);
        }
    }

    /**
     * Posts the press of a code. Platform thread.
     *
     * @param code The input code, such as {@link Key#SPACE}.
     * @return {@code true} if the press was posted or was a repeat, {@code false} if it was dropped.
     * @throws IllegalArgumentException If the code is not defined.
     */
    public boolean press(int code)
    {
        return post(code, true);
    }

    /**
     * Posts the release of a code. Platform thread.
     *
     * @param code The input code, such as {@link Key#SPACE}.
     * @return {@code true} if the release was posted or the code was not pressed, {@code false} if it was dropped.
     * @throws IllegalArgumentException If the code is not defined.
     */
    public boolean release(int code)
    {
        return post(code, false);
    }

    /**
     * Returns the number of presses and releases dropped because the ring or the inbox was full.
     *
     * @return The number of dropped events since the creation (zero or more).
     */
    public long getDroppedCount()
    {
        return dropped.get();
    }

    /**
     * Posts a press or release unless it does not change the posted state of the code.
     *
     * @param code The input code.
     * @param down {@code true} for a press, {@code false} for a release.
     * @return {@code true} if posted or nothing to post, {@code false} if dropped.
     * @throws IllegalArgumentException If the code is not defined.
     */
    private boolean post(int code, boolean down)
    {
        InputCodes.checkCode(code);
        boolean accepted = true;
        if (posted[code] != down)
        {
            accepted = send(code, down);
            if (accepted)
            {
                posted[code] = down;
            }
        }
        return accepted;
    }

    /**
     * Posts the next event of the ring, or counts a drop.
     *
     * @param code The input code.
     * @param down {@code true} for a press, {@code false} for a release.
     * @return {@code true} if posted, {@code false} if dropped.
     */
    private boolean send(int code, boolean down)
    {
        final CodeEvent event = events[next];
        boolean sent = false;
        if (!event.pending)
        {
            event.code = code;
            event.down = down;
            event.pending = true;
            sent = inbox.post(event);
            if (sent)
            {
                next = (next + 1) % events.length;
            }
            else
            {
                event.pending = false;
            }
        }
        if (!sent)
        {
            dropped.incrementAndGet();
        }
        return sent;
    }

    @Override
    public void attach(InputState state)
    {
        if (state == null)
        {
            throw new IllegalArgumentException("State must not be null");
        }
        route.attach(state);
    }

    @Override
    public void detach()
    {
        route.detach();
    }

    @Override
    public boolean isAttached()
    {
        return route.isAttached();
    }

    /**
     * Press or release of one code, reused through the ring and applied at its delivery.
     */
    private static final class CodeEvent implements InboxEvent
    {
        /** Runtime side of the device. */
        private final DeviceRoute route;
        /** Code, written by the platform thread before the post. */
        private int code;
        /** {@code true} for a press, written by the platform thread before the post. */
        private boolean down;
        /** {@code true} from the post to the end of the delivery. */
        private volatile boolean pending;

        /**
         * Creates an event.
         *
         * @param route The runtime side of the device.
         */
        CodeEvent(DeviceRoute route)
        {
            this.route = route;
        }

        @Override
        public void deliver()
        {
            route.apply(code, down);
            pending = false;
        }
    }
}
