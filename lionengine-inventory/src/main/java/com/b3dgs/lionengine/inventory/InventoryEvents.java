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

/**
 * The listeners of an inventory and the queue of the events a change call reports once it is complete (ADR-0170
 * decision 12, ADR-0175): an item added, removed or moved, a count changed.
 */
final class InventoryEvents extends ChangeEvents<InventoryListener, Inventory>
{
    /** No listener. */
    private static final InventoryListener[] NO_LISTENERS = new InventoryListener[0];
    /** Event of an item added. */
    private static final int ADDED = 0;
    /** Event of an item removed. */
    private static final int REMOVED = 1;
    /** Event of an item moved. */
    private static final int MOVED = 2;
    /** Event of a count changed. */
    private static final int COUNT = 3;

    /**
     * Creates the listeners and the queue, empty.
     */
    InventoryEvents()
    {
        super(NO_LISTENERS, "Inventory listener");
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

    @Override
    void deliver(InventoryListener listener, Inventory inventory, int kind, Item item, int first, int second)
    {
        switch (kind)
        {
            case ADDED:
                listener.onItemAdded(inventory, item);
                break;
            case REMOVED:
                listener.onItemRemoved(inventory, item, first, second);
                break;
            case MOVED:
                listener.onItemMoved(inventory, item, first, second);
                break;
            case COUNT:
                listener.onCountChanged(inventory, item, first);
                break;
            default:
                throw new IllegalStateException("Unknown inventory event: " + kind);
        }
    }
}
