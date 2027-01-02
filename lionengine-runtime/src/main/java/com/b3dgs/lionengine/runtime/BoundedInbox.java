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
package com.b3dgs.lionengine.runtime;

import java.util.Arrays;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.InboxEvent;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;

/**
 * Bounded first-in first-out inbox of the game loop (ADR-0018, ADR-0031, ADR-0040, REQ-RT-002, REQ-RT-009).
 *
 * <p>
 * A ring buffer guarded by a private lock held only to add, count or take events, never while an event runs.
 * {@link #deliverAll()} takes the events accepted so far, then runs them outside the lock: an event posted during the
 * delivery waits for the next one. Rejected events are counted and reported once, as a warning, at the next delivery.
 * Allocates nothing.
 * </p>
 *
 * <p>
 * The {@link GameLoop} closes it when it stops or fails. {@link #close()} discards the events that wait outside the
 * lock too; a running delivery discards those it has left itself, so that each event has one end.
 * </p>
 */
final class BoundedInbox implements Inbox
{
    /** Warning of rejected events, followed by their number. */
    static final String WARNING_DROPPED = "Inbox full, events dropped:";
    /** Error of an event whose discard failed. */
    static final String ERROR_DISCARD = "Inbox closed, the discard of an event failed";
    /** No event. */
    private static final InboxEvent[] NO_EVENT = {};

    /** Guards the queue and the counters. */
    private final Object lock = new Object();
    /** Accepted events, from {@link #head}, in arrival order. */
    private final InboxEvent[] queue;
    /** Events of the current delivery. */
    private final InboxEvent[] delivering;
    /** Log of the drop reports. */
    private final Log log;
    /** Index of the oldest accepted event. */
    private int head;
    /** Number of accepted events not delivered. */
    private int count;
    /** Number of events rejected since creation. */
    private long dropped;
    /** Number of events rejected since the last report. */
    private long unreported;
    /** Whether the inbox is closed, written under the lock. */
    private volatile boolean closed;
    /** Whether a delivery is running, written under the lock: a nested one is rejected, and it ends a close. */
    private boolean deliveryRunning;

    /**
     * Creates an empty inbox.
     *
     * @param capacity The number of events it holds, positive.
     * @param log The log of the drop reports.
     */
    BoundedInbox(int capacity, Log log)
    {
        queue = new InboxEvent[capacity];
        delivering = new InboxEvent[capacity];
        this.log = log;
    }

    /**
     * Discards an event; its failure is logged, so that the next events are discarded too. A log that fails then is
     * ignored: it must neither keep an event from its discard nor hide the exception that stopped a delivery.
     *
     * @param event The event.
     */
    private void discard(InboxEvent event)
    {
        try
        {
            event.discard();
        }
        // CHECKSTYLE IGNORE LINE: IllegalCatch
        catch (final RuntimeException exception)
        {
            logDiscardFailure(exception);
        }
    }

    /**
     * Logs the failure of a discard, without any exception of the log.
     *
     * @param failure The exception of the discard.
     */
    private void logDiscardFailure(RuntimeException failure)
    {
        try
        {
            log.log(LogLevel.ERROR, ERROR_DISCARD, failure);
        }
        // CHECKSTYLE IGNORE LINE: IllegalCatch
        catch (final RuntimeException exception)
        {
            // A sink may throw the failure it was given, which cannot suppress itself.
            if (exception != failure)
            {
                failure.addSuppressed(exception);
            }
        }
    }

    /**
     * Discards events in order.
     *
     * @param events The events.
     */
    private void discardAll(InboxEvent[] events)
    {
        for (final InboxEvent event : events)
        {
            discard(event);
        }
    }

    /**
     * Takes the events that wait, in arrival order. Called under the lock.
     *
     * @return The events, none left in the queue.
     */
    private InboxEvent[] takeWaiting()
    {
        final InboxEvent[] waiting = new InboxEvent[count];
        for (int i = 0; i < waiting.length; i++)
        {
            final int index = (head + i) % queue.length;
            waiting[i] = queue[index];
            queue[index] = null;
        }
        count = 0;
        return waiting;
    }

    /**
     * Ends the running delivery.
     *
     * @return The events posted during the delivery when the inbox was closed meanwhile, to discard after those of the
     *         delivery; none otherwise.
     */
    private InboxEvent[] endDelivery()
    {
        synchronized (lock)
        {
            deliveryRunning = false;
            return closed ? takeWaiting() : NO_EVENT;
        }
    }

    @Override
    public boolean post(InboxEvent event)
    {
        Checks.notNull(event, "Event");
        final boolean accepted;
        synchronized (lock)
        {
            accepted = !closed && count < queue.length;
            if (accepted)
            {
                queue[(head + count) % queue.length] = event;
                count++;
            }
            else if (!closed)
            {
                dropped++;
                unreported++;
            }
        }
        return accepted;
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * An exception thrown by an event, or by the log of the dropped events, stops the delivery: the remaining events of
     * this delivery are discarded and the exception reaches the loop. Once the inbox is closed, by an event or by
     * another thread, the remaining events are discarded too, then those posted during the delivery.
     * </p>
     *
     * @throws IllegalStateException If called from an event of the running delivery.
     */
    @Override
    public void deliverAll()
    {
        if (deliveryRunning)
        {
            throw new IllegalStateException("Delivery already running");
        }
        final int total;
        final long drops;
        synchronized (lock)
        {
            deliveryRunning = true;
            total = count;
            for (int i = 0; i < total; i++)
            {
                final int index = (head + i) % queue.length;
                delivering[i] = queue[index];
                queue[index] = null;
            }
            head = 0;
            count = 0;
            drops = unreported;
            unreported = 0L;
        }
        int next = 0;
        try
        {
            if (drops > 0L)
            {
                log.log(LogLevel.WARNING, WARNING_DROPPED, drops);
            }
            while (next < total && !closed)
            {
                final InboxEvent event = delivering[next];
                next++;
                event.deliver();
            }
        }
        finally
        {
            for (int i = next; i < total; i++)
            {
                discard(delivering[i]);
            }
            Arrays.fill(delivering, 0, total, null);
            discardAll(endDelivery());
        }
    }

    @Override
    public long getDroppedCount()
    {
        synchronized (lock)
        {
            return dropped;
        }
    }

    @Override
    public void close()
    {
        final InboxEvent[] waiting;
        synchronized (lock)
        {
            closed = true;
            waiting = deliveryRunning ? NO_EVENT : takeWaiting();
        }
        discardAll(waiting);
    }

    @Override
    public boolean isClosed()
    {
        return closed;
    }
}
