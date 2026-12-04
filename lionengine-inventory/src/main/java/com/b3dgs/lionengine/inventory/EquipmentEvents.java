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
 * The listeners of an equipment and the queue of the events a change call reports once it is complete (ADR-0170
 * decision 12, ADR-0176): an item equipped in a slot, an item taken out of a slot.
 */
final class EquipmentEvents extends ChangeEvents<EquipmentListener, Equipment>
{
    /** No listener. */
    private static final EquipmentListener[] NO_LISTENERS = new EquipmentListener[0];
    /** Event of an item added to a slot. */
    private static final int ADDED = 0;
    /** Event of an item removed from a slot. */
    private static final int REMOVED = 1;

    /**
     * Creates the listeners and the queue, empty.
     */
    EquipmentEvents()
    {
        super(NO_LISTENERS, "Equipment listener");
    }

    /**
     * Queues an item added to a slot.
     *
     * @param slot The index of the slot.
     * @param item The item.
     */
    void added(int slot, Item item)
    {
        queue(ADDED, item, slot, 0);
    }

    /**
     * Queues an item removed from a slot.
     *
     * @param slot The index of the slot.
     * @param item The item.
     */
    void removed(int slot, Item item)
    {
        queue(REMOVED, item, slot, 0);
    }

    @Override
    void deliver(EquipmentListener listener, Equipment equipment, int kind, Item item, int first, int second)
    {
        final String slot = equipment.getSlots().get(first);
        switch (kind)
        {
            case ADDED:
                listener.onItemAdded(equipment, slot, item);
                break;
            case REMOVED:
                listener.onItemRemoved(equipment, slot, item);
                break;
            default:
                throw new IllegalStateException("Unknown equipment event: " + kind);
        }
    }
}
