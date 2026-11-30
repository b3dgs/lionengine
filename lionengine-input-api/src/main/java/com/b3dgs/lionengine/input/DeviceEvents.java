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
 * thread, and the {@link InputDevice} it gives the game (REQ-IN-002, REQ-IN-003, REQ-IN-004, ADR-0035, ADR-0040,
 * ADR-0046, ADR-0097, ADR-0098).
 *
 * <p>
 * {@link #press(int)}, {@link #release(int)}, {@link #axis(int, double)}, {@link #move(int, double, double)} and
 * {@link #exit(int)} post an inbox event taken from a ring of {@code capacity} preallocated events, so posting
 * allocates nothing, and the events of one device keep their order. Each event is freed at its delivery, on the
 * runtime thread, where it applies the press, release, axis value or pointer position to the attached state. When the
 * next event of the ring still waits for its delivery, or the inbox rejects it, the event is dropped and counted
 * ({@link #getDroppedCount()}). A press of a code already pressed (key repeat), a release of a code not pressed and an
 * axis value equal to the last one posted are not posted.
 * </p>
 *
 * <p>
 * Pointer positions are posted in device pixels of the output surface and converted at delivery by the
 * {@link PointerConversion} of the device, with the presentation geometry current at that frame boundary (ADR-0046).
 * A device created without one posts positions already in logical-frame pixels, always inside.
 * </p>
 *
 * <p>
 * Threads: the posting methods from one platform thread at a time; {@link #getDroppedCount()} from any thread;
 * {@link #attach(InputState)}, {@link #detach()} and {@link #isAttached()} on the runtime thread, or on the
 * application thread before the loop starts.
 * </p>
 *
 * @since 11.0.0
 */
public final class DeviceEvents implements InputDevice
{
    /** Default number of events that may wait for one delivery: the default inbox capacity of the loop. */
    public static final int DEFAULT_CAPACITY = 1024;

    /** Event kind: press or release of a button. */
    private static final int BUTTON = 0;
    /** Event kind: axis value. */
    private static final int AXIS = 1;
    /** Event kind: pointer position. */
    private static final int MOVE = 2;
    /** Event kind: pointer exit. */
    private static final int EXIT = 3;

    /** Conversion of a device without one: positions already in logical-frame pixels, always inside. */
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

    /** Inbox posted to. */
    private final Inbox inbox;
    /** Ring of reused events. */
    private final DeviceEvent[] events;
    /** Whether each code is posted as pressed, by code (platform thread). */
    private final boolean[] posted = new boolean[InputCodes.LIMIT];
    /** Last value posted for each axis, by code minus {@link GamepadAxis#FIRST} (platform thread). */
    private final double[] postedAxes = new double[GamepadAxis.NAMES.length];
    /** Runtime side: the attached state and what the device changed in it. */
    private final DeviceRoute route = new DeviceRoute();
    /** Number of dropped events. */
    private final AtomicLong dropped = new AtomicLong();
    /** Index of the next event of the ring (platform thread). */
    private int next;

    /**
     * Creates the events of a device without pointer conversion, detached: positions are posted in logical-frame
     * pixels.
     *
     * @param inbox The inbox of the loop (never {@code null}).
     * @param capacity The number of events that may wait for one delivery (strictly positive), usually
     *            {@link #DEFAULT_CAPACITY} or the inbox capacity of the loop.
     * @throws IllegalArgumentException If {@code inbox} is {@code null} or {@code capacity} is not strictly positive.
     */
    public DeviceEvents(Inbox inbox, int capacity)
    {
        this(inbox, capacity, IDENTITY);
    }

    /**
     * Creates the events of a device, detached.
     *
     * @param inbox The inbox of the loop (never {@code null}).
     * @param capacity The number of events that may wait for one delivery (strictly positive), usually
     *            {@link #DEFAULT_CAPACITY} or the inbox capacity of the loop.
     * @param conversion The conversion of the pointer positions at delivery (never {@code null}).
     * @throws IllegalArgumentException If {@code inbox} or {@code conversion} is {@code null}, or {@code capacity} is
     *             not strictly positive.
     */
    public DeviceEvents(Inbox inbox, int capacity, PointerConversion conversion)
    {
        if (inbox == null || conversion == null)
        {
            throw new IllegalArgumentException("Inbox and conversion must not be null");
        }
        if (capacity < 1)
        {
            throw new IllegalArgumentException("Capacity must be strictly positive: " + capacity);
        }
        this.inbox = inbox;
        events = new DeviceEvent[capacity];
        for (int i = 0; i < capacity; i++)
        {
            events[i] = new DeviceEvent(route, conversion);
        }
    }

    /**
     * Posts the press of a button. Platform thread.
     *
     * @param code The input code of a button, such as {@link Key#SPACE}.
     * @return {@code true} if the press was posted or was a repeat, {@code false} if it was dropped.
     * @throws IllegalArgumentException If the code is not defined, or is an axis.
     */
    public boolean press(int code)
    {
        return post(code, true);
    }

    /**
     * Posts the release of a button. Platform thread.
     *
     * @param code The input code of a button, such as {@link Key#SPACE}.
     * @return {@code true} if the release was posted or the code was not pressed, {@code false} if it was dropped.
     * @throws IllegalArgumentException If the code is not defined, or is an axis.
     */
    public boolean release(int code)
    {
        return post(code, false);
    }

    /**
     * Posts the raw value of an axis, before the dead zone. Platform thread.
     *
     * @param axis The axis code, such as {@link GamepadAxis#LEFT_X}.
     * @param value The raw value, in {@code [-1, 1]} for a stick axis and {@code [0, 1]} for a trigger (clamped at
     *            delivery).
     * @return {@code true} if the value was posted or equals the last one posted, {@code false} if it was dropped.
     * @throws IllegalArgumentException If the code is not an axis, or the value is not a number.
     */
    public boolean axis(int axis, double value)
    {
        InputCodes.checkAxis(axis);
        if (Double.isNaN(value))
        {
            throw new IllegalArgumentException("Axis value must be a number");
        }
        final int index = axis - GamepadAxis.FIRST;
        boolean accepted = true;
        if (Double.compare(postedAxes[index], value) != 0)
        {
            accepted = send(AXIS, axis, false, value, 0.0);
            if (accepted)
            {
                postedAxes[index] = value;
            }
        }
        return accepted;
    }

    /**
     * Posts the position of a pointer, converted at delivery. Platform thread.
     *
     * @param pointer The pointer index, in {@code [0, }{@link InputState#POINTERS}{@code )}, {@code 0} for the mouse.
     * @param deviceX The horizontal position in device pixels of the output surface.
     * @param deviceY The vertical position in device pixels of the output surface, Y down.
     * @return {@code true} if posted, {@code false} if dropped.
     * @throws IllegalArgumentException If the index is out of range or a position is not finite.
     */
    public boolean move(int pointer, double deviceX, double deviceY)
    {
        InputState.checkPointer(pointer);
        if (!Double.isFinite(deviceX) || !Double.isFinite(deviceY))
        {
            throw new IllegalArgumentException("Pointer position must be finite");
        }
        return send(MOVE, pointer, false, deviceX, deviceY);
    }

    /**
     * Posts the exit of a pointer from the surface: at delivery it keeps its last position, flagged outside. Platform
     * thread.
     *
     * @param pointer The pointer index, in {@code [0, }{@link InputState#POINTERS}{@code )}, {@code 0} for the mouse.
     * @return {@code true} if posted, {@code false} if dropped.
     * @throws IllegalArgumentException If the index is out of range.
     */
    public boolean exit(int pointer)
    {
        InputState.checkPointer(pointer);
        return send(EXIT, pointer, false, 0.0, 0.0);
    }

    /**
     * Returns the number of events dropped because the ring or the inbox was full.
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
     * @throws IllegalArgumentException If the code is not defined, or is an axis.
     */
    private boolean post(int code, boolean down)
    {
        InputCodes.checkButton(code);
        boolean accepted = true;
        if (posted[code] != down)
        {
            accepted = send(BUTTON, code, down, 0.0, 0.0);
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
     * @param kind The event kind.
     * @param code The input code, or the pointer index.
     * @param down {@code true} for a press.
     * @param x The axis value, or the horizontal device position.
     * @param y The vertical device position.
     * @return {@code true} if posted, {@code false} if dropped.
     */
    private boolean send(int kind, int code, boolean down, double x, double y)
    {
        final DeviceEvent event = events[next];
        boolean sent = false;
        if (!event.pending)
        {
            event.kind = kind;
            event.code = code;
            event.down = down;
            event.x = x;
            event.y = y;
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
     * One raw event, reused through the ring and applied at its delivery.
     */
    private static final class DeviceEvent implements InboxEvent
    {
        /** Runtime side of the device. */
        private final DeviceRoute route;
        /** Conversion of the pointer positions. */
        private final PointerConversion conversion;
        /** Event kind, written by the platform thread before the post. */
        private int kind;
        /** Code or pointer index, written by the platform thread before the post. */
        private int code;
        /** {@code true} for a press, written by the platform thread before the post. */
        private boolean down;
        /** Axis value or horizontal device position, written by the platform thread before the post. */
        private double x;
        /** Vertical device position, written by the platform thread before the post. */
        private double y;
        /** {@code true} from the post to the end of the delivery. */
        private volatile boolean pending;

        /**
         * Creates an event.
         *
         * @param route The runtime side of the device.
         * @param conversion The conversion of the pointer positions.
         */
        DeviceEvent(DeviceRoute route, PointerConversion conversion)
        {
            this.route = route;
            this.conversion = conversion;
        }

        @Override
        public void deliver()
        {
            switch (kind)
            {
                case BUTTON -> route.apply(code, down);
                case AXIS -> route.applyAxis(code, x);
                case MOVE -> route.applyMove(code,
                                             conversion.toLogicalX(x),
                                             conversion.toLogicalY(y),
                                             conversion.contains(x, y));
                default -> route.applyExit(code);
            }
            pending = false;
        }
    }
}
