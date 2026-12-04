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
 * The listeners of an inventory and the queue of the events a change call reports once it is complete (ADR-0170
 * decision 12, ADR-0175).
 *
 * <p>
 * The listeners are an array replaced at each registration, so that a dispatch walks the array it started with. The
 * events of one call form one dispatch, the last one marked; nothing is recorded while no listener is registered. The
 * queue grows to the largest call and is then reused: a change allocates nothing for its events in steady state.
 * </p>
 */
final class InventoryEvents
{
    /** No listener. */
    private static final InventoryListener[] NO_LISTENERS = new InventoryListener[0];
    /** No number, shared by the empty queues. */
    private static final int[] NO_NUMBERS = new int[0];
    /** No item, shared by the empty queues. */
    private static final Item[] NO_ITEMS = new Item[0];
    /** No flag, shared by the empty queues. */
    private static final boolean[] NO_FLAGS = new boolean[0];
    /** Initial capacity of the queue. */
    private static final int CAPACITY = 16;
    /** Event of an item added. */
    private static final int ADDED = 0;
    /** Event of an item removed. */
    private static final int REMOVED = 1;
    /** Event of an item moved. */
    private static final int MOVED = 2;
    /** Event of a count changed. */
    private static final int COUNT = 3;

    /**
     * Returns the index of a listener.
     *
     * @param listeners The listeners.
     * @param listener The listener looked for.
     * @return Its index, {@code -1} if absent.
     */
    private static int indexOf(InventoryListener[] listeners, InventoryListener listener)
    {
        int index = listeners.length - 1;
        while (index >= 0 && listeners[index] != listener)
        {
            index--;
        }
        return index;
    }

    /** Listeners, in registration order. */
    private InventoryListener[] listeners = NO_LISTENERS;
    /** Kind of each queued event. */
    private int[] kinds = NO_NUMBERS;
    /** Item of each queued event. */
    private Item[] items = NO_ITEMS;
    /** First value of each queued event: a column or a count. */
    private int[] firsts = NO_NUMBERS;
    /** Second value of each queued event: a row. */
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
     */
    InventoryEvents()
    {
        super();
    }

    /**
     * Registers a listener, called after those registered before it.
     *
     * @param listener The listener, not registered yet.
     * @throws IllegalArgumentException If the listener is {@code null} or already registered.
     */
    void addListener(InventoryListener listener)
    {
        if (listener == null || indexOf(listeners, listener) >= 0)
        {
            throw new IllegalArgumentException("Inventory listener is null or already registered");
        }
        final InventoryListener[] grown = Arrays.copyOf(listeners, listeners.length + 1);
        grown[listeners.length] = listener;
        listeners = grown;
    }

    /**
     * Unregisters a listener.
     *
     * @param listener A registered listener.
     * @throws IllegalArgumentException If the listener is not registered, {@code null} included.
     */
    void removeListener(InventoryListener listener)
    {
        final int index = indexOf(listeners, listener);
        if (index < 0)
        {
            throw new IllegalArgumentException("Inventory listener not registered");
        }
        final InventoryListener[] shrunk = new InventoryListener[listeners.length - 1];
        System.arraycopy(listeners, 0, shrunk, 0, index);
        System.arraycopy(listeners, index + 1, shrunk, index, shrunk.length - index);
        listeners = shrunk;
    }

    /**
     * Queues an item added.
     *
     * @param item The item.
     */
    void added(Item item)
    {
        queue(ADDED, item, 0, 0);
    }

    /**
     * Queues an item removed.
     *
     * @param item The item.
     * @param column The column of the top-left cell it covered.
     * @param row The row of the top-left cell it covered.
     */
    void removed(Item item, int column, int row)
    {
        queue(REMOVED, item, column, row);
    }

    /**
     * Queues an item moved.
     *
     * @param item The item.
     * @param column The column of the top-left cell it covered before.
     * @param row The row of the top-left cell it covered before.
     */
    void moved(Item item, int column, int row)
    {
        queue(MOVED, item, column, row);
    }

    /**
     * Queues a count changed.
     *
     * @param item The stack.
     * @param previous The count before the change.
     */
    void countChanged(Item item, int previous)
    {
        queue(COUNT, item, previous, 0);
    }

    /**
     * Ends the events of a change call and delivers the queued events, unless a dispatch is already running: its loop
     * then delivers them after its own.
     *
     * @param inventory The inventory that changed.
     */
    void flush(Inventory inventory)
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
                deliverAll(inventory);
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
    private void queue(int kind, Item item, int first, int second)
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
     * @param inventory The inventory that changed.
     */
    private void deliverAll(Inventory inventory)
    {
        InventoryListener[] current = listeners;
        while (next < size)
        {
            final int index = next;
            next++;
            for (final InventoryListener listener : current)
            {
                deliver(listener, inventory, index);
            }
            if (ends[index])
            {
                current = listeners;
            }
        }
    }

    /**
     * Delivers one queued event to one listener.
     *
     * @param listener The listener.
     * @param inventory The inventory that changed.
     * @param index The index of the event.
     */
    private void deliver(InventoryListener listener, Inventory inventory, int index)
    {
        final Item item = items[index];
        switch (kinds[index])
        {
            case ADDED:
                listener.onItemAdded(inventory, item);
                break;
            case REMOVED:
                listener.onItemRemoved(inventory, item, firsts[index], seconds[index]);
                break;
            case MOVED:
                listener.onItemMoved(inventory, item, firsts[index], seconds[index]);
                break;
            case COUNT:
                listener.onCountChanged(inventory, item, firsts[index]);
                break;
            default:
                throw new IllegalStateException("Unknown inventory event: " + kinds[index]);
        }
    }
}
