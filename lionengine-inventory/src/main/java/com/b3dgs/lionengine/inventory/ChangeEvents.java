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
package com.b3dgs.lionengine.inventory;

import java.util.Arrays;

/**
 * The listeners of an inventory or an equipment and the queue of the events a change call reports once it is complete
 * (ADR-0170 decision 12, ADR-0175, ADR-0176).
 *
 * <p>
 * The listeners are an array replaced at each registration, so that a dispatch walks the array it started with. The
 * events of one call form one dispatch, the last one marked; nothing is recorded while no listener is registered. The
 * queue grows to the largest call and is then reused: a change allocates nothing for its events in steady state. An
 * event is a kind, an item and two numbers, which the subclass turns into the call of a listener method.
 * </p>
 *
 * @param <L> The type of the listeners.
 * @param <S> The type of the source of the events, given to each listener call.
 */
abstract class ChangeEvents<L, S>
{
    /** No number, shared by the empty queues. */
    private static final int[] NO_NUMBERS = new int[0];
    /** No item, shared by the empty queues. */
    private static final Item[] NO_ITEMS = new Item[0];
    /** No flag, shared by the empty queues. */
    private static final boolean[] NO_FLAGS = new boolean[0];
    /** Initial capacity of the queue. */
    private static final int CAPACITY = 16;

    /** Name of a listener in the messages. */
    private final String name;
    /** Listeners, in registration order. */
    private L[] listeners;
    /** Kind of each queued event. */
    private int[] kinds = NO_NUMBERS;
    /** Item of each queued event. */
    private Item[] items = NO_ITEMS;
    /** First value of each queued event. */
    private int[] firsts = NO_NUMBERS;
    /** Second value of each queued event. */
    private int[] seconds = NO_NUMBERS;
    /** Tells, for each queued event, whether it ends its dispatch. */
    private boolean[] ends = NO_FLAGS;
    /** Number of queued events. */
    private int size;
    /** Index of the next event to deliver. */
    private int next;
    /** Tells whether events are being delivered. */
    private boolean dispatching;

    /**
     * Creates the listeners and the queue, empty.
     *
     * @param none An empty array of listeners, giving the type of the array.
     * @param name The name of a listener in the messages.
     */
    ChangeEvents(L[] none, String name)
    {
        super();

        listeners = none;
        this.name = name;
    }

    /**
     * Registers a listener, called after those registered before it.
     *
     * @param listener The listener, not registered yet.
     * @throws IllegalArgumentException If the listener is {@code null} or already registered.
     */
    final void addListener(L listener)
    {
        if (listener == null || indexOf(listener) >= 0)
        {
            throw new IllegalArgumentException(name + " is null or already registered");
        }
        final L[] grown = Arrays.copyOf(listeners, listeners.length + 1);
        grown[listeners.length] = listener;
        listeners = grown;
    }

    /**
     * Unregisters a listener.
     *
     * @param listener A registered listener.
     * @throws IllegalArgumentException If the listener is not registered, {@code null} included.
     */
    final void removeListener(L listener)
    {
        final int index = indexOf(listener);
        if (index < 0)
        {
            throw new IllegalArgumentException(name + " not registered");
        }
        final L[] shrunk = Arrays.copyOf(listeners, listeners.length - 1);
        System.arraycopy(listeners, index + 1, shrunk, index, shrunk.length - index);
        listeners = shrunk;
    }

    /**
     * Ends the events of a change call and delivers the queued events, unless a dispatch is already running: its loop
     * then delivers them after its own.
     *
     * @param source The source that changed.
     */
    final void flush(S source)
    {
        if (size > 0)
        {
            ends[size - 1] = true;
        }
        if (!dispatching && next < size)
        {
            dispatching = true;
            try
            {
                deliverAll(source);
            }
            finally
            {
                Arrays.fill(items, 0, size, null);
                size = 0;
                next = 0;
                dispatching = false;
            }
        }
    }

    /**
     * Queues an event, if a listener is registered.
     *
     * @param kind The kind.
     * @param item The item.
     * @param first The first value.
     * @param second The second value.
     */
    final void queue(int kind, Item item, int first, int second)
    {
        if (listeners.length > 0)
        {
            if (size == kinds.length)
            {
                grow();
            }
            kinds[size] = kind;
            items[size] = item;
            firsts[size] = first;
            seconds[size] = second;
            ends[size] = false;
            size++;
        }
    }

    /**
     * Delivers one event to one listener.
     *
     * @param listener The listener.
     * @param source The source that changed.
     * @param kind The kind of the event.
     * @param item The item of the event.
     * @param first The first value of the event.
     * @param second The second value of the event.
     */
    abstract void deliver(L listener, S source, int kind, Item item, int first, int second);

    /**
     * Returns the index of a listener.
     *
     * @param listener The listener looked for.
     * @return Its index, {@code -1} if absent.
     */
    private int indexOf(L listener)
    {
        int index = listeners.length - 1;
        while (index >= 0 && listeners[index] != listener)
        {
            index--;
        }
        return index;
    }

    /**
     * Doubles the capacity of the queue.
     */
    private void grow()
    {
        final int capacity = Math.max(CAPACITY, kinds.length * 2);
        kinds = Arrays.copyOf(kinds, capacity);
        items = Arrays.copyOf(items, capacity);
        firsts = Arrays.copyOf(firsts, capacity);
        seconds = Arrays.copyOf(seconds, capacity);
        ends = Arrays.copyOf(ends, capacity);
    }

    /**
     * Delivers the queued events, those queued meanwhile by the listeners included; each dispatch goes to the
     * listeners registered when it starts.
     *
     * @param source The source that changed.
     */
    private void deliverAll(S source)
    {
        L[] current = listeners;
        while (next < size)
        {
            final int index = next;
            next++;
            for (final L listener : current)
            {
                deliver(listener, source, kinds[index], items[index], firsts[index], seconds[index]);
            }
            if (ends[index])
            {
                current = listeners;
            }
        }
    }
}
