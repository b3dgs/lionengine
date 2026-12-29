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
 * Posting side of a {@link DeviceEvents}: a ring of reused events, the drops, and the changes owed to the runtime side
 * after a drop (REQ-IN-002, REQ-IN-005, ADR-0040, ADR-0097, ADR-0465).
 *
 * <p>
 * The changes of a device are what the runtime side must not miss: a release of everything, the exit of a pointer, a
 * disconnection and a connection. They are recorded with {@link #owe(int)}, {@link #connect()} and {@link
 * #disconnect()}, and every event of the ring takes those recorded with it: its delivery applies them, in that order,
 * before the event itself. When the event is dropped they stay recorded for the next one, so the state catches up at
 * the first event that is posted again.
 * </p>
 *
 * <p>
 * Threads: the platform thread; {@link #getDroppedCount()} from any thread, the deliveries on the runtime thread.
 * Allocates nothing after the creation.
 * </p>
 */
final class EventRing
{
    /** Event kind: press or release of a button. */
    static final int BUTTON = 0;
    /** Event kind: axis value. */
    static final int AXIS = 1;
    /** Event kind: pointer position. */
    static final int MOVE = 2;
    /** Event kind: typed character. */
    static final int TYPED = 3;
    /** Kind of event: characters erased, their number as the code. */
    static final int ERASED = 4;

    /** Kind of event: repeat of a key held, that edits a text. */
    static final int REPEATED = 5;
    /** Kind of event: command of a text, the rank of its {@link TextEdit} as the code. */
    static final int EDITED = 6;

    /** Event kind: the changes owed alone. */
    private static final int CHANGES = 7;

    /** Inbox posted to. */
    private final Inbox inbox;
    /** Runtime side of the device. */
    private final DeviceRoute route;
    /** Ring of reused events. */
    private final DeviceEvent[] events;
    /** Number of dropped events. */
    private final AtomicLong dropped = new AtomicLong();
    /** Index of the next event of the ring. */
    private int next;
    /** Changes to deliver before the next event, bits of {@link DeviceRoute}, {@code 0} if none. */
    private int owed;

    /**
     * Creates the ring.
     *
     * @param inbox The inbox of the loop.
     * @param capacity The number of events, strictly positive.
     * @param route The runtime side of the device.
     * @param conversion The conversion of the pointer positions.
     */
    EventRing(Inbox inbox, int capacity, DeviceRoute route, PointerConversion conversion)
    {
        this.inbox = inbox;
        this.route = route;
        events = new DeviceEvent[capacity];
        for (int i = 0; i < capacity; i++)
        {
            events[i] = new DeviceEvent(route, conversion);
        }
    }

    /**
     * Records changes to deliver with the next event.
     *
     * @param changes The changes: {@link DeviceRoute#RELEASE}, or a pointer bit from {@link DeviceRoute#EXIT} on.
     */
    void owe(int changes)
    {
        owed |= changes;
    }

    /**
     * Records the connection of the device.
     */
    void connect()
    {
        owed |= DeviceRoute.CONNECT;
    }

    /**
     * Records the disconnection of the device. When its connection was not delivered yet, both cancel out.
     */
    void disconnect()
    {
        if ((owed & DeviceRoute.CONNECT) != 0)
        {
            owed &= ~DeviceRoute.CONNECT;
        }
        else
        {
            owed |= DeviceRoute.DISCONNECT;
        }
    }

    /**
     * Posts the changes just recorded, or counts a drop.
     *
     * @return {@code true} if posted or nothing to post, {@code false} if dropped: they stay recorded.
     */
    boolean flush()
    {
        return owed == 0 || send(CHANGES, 0, false, 0.0, 0.0);
    }

    /**
     * Tries again to post the changes recorded by a call that was dropped, counted already.
     *
     * @return {@code true} if posted or nothing to post, {@code false} if they still wait.
     */
    boolean retry()
    {
        return owed == 0 || post(CHANGES, 0, false, 0.0, 0.0);
    }

    /**
     * Posts an event with the changes recorded, or counts a drop.
     *
     * @param kind The event kind.
     * @param code The input code, the pointer index or the character.
     * @param down {@code true} for a press.
     * @param x The axis value, or the horizontal device position.
     * @param y The vertical device position.
     * @return {@code true} if posted, {@code false} if dropped.
     */
    boolean send(int kind, int code, boolean down, double x, double y)
    {
        final boolean sent = post(kind, code, down, x, y);
        if (!sent)
        {
            dropped.incrementAndGet();
        }
        return sent;
    }

    /**
     * Posts a value of a merged event, or counts a drop: the event takes the value while it waits and is open;
     * otherwise it is posted, or an event of the ring when it still waits, closed, or when changes are owed.
     *
     * @param event The merged event of the pointer or the axis.
     * @param kind The event kind: {@link #MOVE} or {@link #AXIS}.
     * @param code The pointer index, or the axis code.
     * @param x The horizontal device position, or the axis value.
     * @param y The vertical device position.
     * @return {@code true} if posted or merged, {@code false} if dropped.
     */
    boolean send(MergedEvent event, int kind, int code, double x, double y)
    {
        final boolean sent;
        if (event.merge(x, y))
        {
            sent = true;
        }
        else if (owed == 0 && event.start(x, y))
        {
            sent = inbox.post(event);
            if (!sent)
            {
                event.cancel();
                dropped.incrementAndGet();
            }
        }
        else
        {
            event.close();
            sent = send(kind, code, false, x, y);
        }
        return sent;
    }

    /**
     * Posts a text pasted, as an event of its own.
     *
     * @param text The text.
     * @return {@code true} if posted, {@code false} if dropped.
     */
    boolean paste(String text)
    {
        return send(new PasteEvent(route, text));
    }

    /**
     * Posts an event of its own after what is missing, or drops and counts it.
     *
     * @param event The event.
     * @return {@code true} if posted.
     */
    boolean send(InboxEvent event)
    {
        final boolean sent = retry() && inbox.post(event);
        if (!sent)
        {
            dropped.incrementAndGet();
        }
        return sent;
    }

    /**
     * Returns the number of dropped events. Any thread.
     *
     * @return The number of dropped events since the creation.
     */
    long getDroppedCount()
    {
        return dropped.get();
    }

    /**
     * Posts the next event of the ring with the changes recorded.
     *
     * @param kind The event kind.
     * @param code The input code, the pointer index or the character.
     * @param down {@code true} for a press.
     * @param x The axis value, or the horizontal device position.
     * @param y The vertical device position.
     * @return {@code true} if posted, {@code false} if the event still waits or the inbox rejects it.
     */
    private boolean post(int kind, int code, boolean down, double x, double y)
    {
        final DeviceEvent event = events[next];
        boolean sent = false;
        if (!event.pending)
        {
            event.changes = owed;
            event.kind = kind;
            event.code = code;
            event.down = down;
            event.x = x;
            event.y = y;
            event.pending = true;
            sent = inbox.post(event);
            if (sent)
            {
                owed = 0;
                next = (next + 1) % events.length;
            }
            else
            {
                event.pending = false;
            }
        }
        return sent;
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
        /** Changes applied before the event, written by the platform thread before the post. */
        private int changes;
        /** Event kind, written by the platform thread before the post. */
        private int kind;
        /** Code, pointer index or character, written by the platform thread before the post. */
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
            route.applyChanges(changes);
            switch (kind)
            {
                case BUTTON -> route.apply(code, down);
                case AXIS -> route.applyAxis(code, x);
                case MOVE -> route.applyMove(code,
                                             conversion.toLogicalX(x),
                                             conversion.toLogicalY(y),
                                             conversion.contains(x, y));
                case TYPED -> route.applyTyped(code);
                case ERASED -> route.applyErased(code);
                case REPEATED -> route.applyRepeated(code);
                case EDITED -> route.applyEdited(code);
                default ->
                {
                    // The changes alone.
                }
            }
            pending = false;
        }
    }
}
