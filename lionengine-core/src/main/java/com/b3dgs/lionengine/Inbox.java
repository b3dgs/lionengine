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
package com.b3dgs.lionengine;

/**
 * Bounded first-in first-out queue of {@link InboxEvent}s, the only way for another thread to reach the runtime thread
 * (ADR-0018, ADR-0031, ADR-0040, REQ-RT-001, REQ-RT-002).
 *
 * <p>
 * The game loop owns the inbox (its capacity comes from the loop configuration, 1,024 by default) and delivers it at
 * the start of each iteration, before the update steps. Pause, resume, stop and time-scale requests are not inbox
 * entries: they go through {@link LoopControl}.
 * </p>
 *
 * <p>
 * The inbox ends with its loop: the loop closes it when it stops or fails, so that a result nobody will deliver is
 * freed. A closed inbox refuses every event and discards those that wait ({@link InboxEvent#discard()}); it is never
 * opened again.
 * </p>
 *
 * <p>
 * Threads: {@link #post(InboxEvent)} and {@link #isClosed()} may be called from any thread; {@link #deliverAll()} and
 * {@link #getDroppedCount()} only from the runtime thread; {@link #close()} from the runtime thread, or from the thread
 * that closes the game once the runtime thread has ended.
 * </p>
 *
 * @since 11.0.0
 */
public interface Inbox
{
    /**
     * Posts an event for delivery on the runtime thread.
     *
     * <p>
     * Never blocks beyond a short lock and allocates nothing. When the inbox is full the event is rejected and counted,
     * and the drop is logged once at the next delivery. A closed inbox rejects the event without counting it.
     * </p>
     *
     * @param event The event to deliver (never {@code null}).
     * @return {@code true} if the event was accepted, {@code false} if it was rejected because the inbox is full or
     *         closed ({@link #isClosed()}).
     * @throws IllegalArgumentException If {@code event} is {@code null}.
     */
    boolean post(InboxEvent event);

    /**
     * Delivers every accepted event, in arrival order, by calling {@link InboxEvent#deliver()}.
     *
     * <p>
     * Runtime thread only. An event posted during the delivery is delivered at the next one; a listener registered
     * during a delivery takes effect after it.
     * </p>
     */
    void deliverAll();

    /**
     * Returns the number of events a full inbox rejected since it was created.
     *
     * @return The number of rejected events (zero or more).
     */
    long getDroppedCount();

    /**
     * Closes the inbox: it rejects the events posted after, and calls {@link InboxEvent#discard()} once, on the calling
     * thread and in arrival order, on each accepted event not delivered yet. Called during a delivery, these discards
     * run when the delivery ends, right after the event being delivered: first the events left of that delivery, then
     * those posted during it. A discard that throws is logged and does not keep the next ones from running, even when
     * the log throws too. Does nothing when the inbox is already closed.
     *
     * <p>
     * Called by the owner of the inbox, the game loop at its end and the wiring of the game at its close, never by a
     * game. The default implementation does nothing, for an inbox that never closes.
     * </p>
     */
    default void close()
    {
        // An inbox that never closes.
    }

    /**
     * Tells whether the inbox is closed, so that a producer whose event was rejected knows that no later post will be
     * accepted. Any thread.
     *
     * @return {@code true} once closed; always {@code false} by default, for an inbox that never closes.
     */
    default boolean isClosed()
    {
        return false;
    }
}
