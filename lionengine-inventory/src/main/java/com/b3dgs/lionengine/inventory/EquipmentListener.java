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
 * Receives the changes of an {@link Equipment}: an item equipped in a slot, an item taken out of a slot (REQ-INV-007,
 * REQ-INV-008, ADR-0170 decision 12, ADR-0176).
 *
 * <p>
 * The same rules as {@link InventoryListener}: registered with {@link Equipment#addListener(EquipmentListener)}, which
 * several observers may call (the game logic and an interface); called synchronously on the thread of the change, in
 * the order of registration, once the change call is complete, so that the equipment read in a method holds the
 * result of the whole call. {@link Equipment#equip(String, Item)} that replaces an item reports the replaced item
 * removed, then the new one added. A call that changes nothing reports nothing. The events of one call are one
 * dispatch: a listener added during a dispatch is first called at the next one, and a listener removed during a
 * dispatch still receives the rest of it. A change made by a listener is applied at once and reported after the
 * current dispatch reached every listener. An exception thrown by a listener propagates out of the change call, the
 * change staying applied and the events not yet delivered being dropped. Each method does nothing by default, so that a
 * game overrides only those it needs.
 * </p>
 *
 * @since 11.0.0
 */
public interface EquipmentListener
{
    /**
     * An item was put in a slot, by {@link Equipment#equip(String, Item)}.
     *
     * @param equipment The equipment.
     * @param slot The name of the slot.
     * @param item The item, in the slot.
     */
    default void onItemAdded(Equipment equipment, String slot, Item item)
    {
        // Nothing by default
    }

    /**
     * An item left a slot: taken out by {@link Equipment#unequip(String)}, or replaced by
     * {@link Equipment#equip(String, Item)}.
     *
     * @param equipment The equipment.
     * @param slot The name of the slot it was in.
     * @param item The item, nowhere.
     */
    default void onItemRemoved(Equipment equipment, String slot, Item item)
    {
        // Nothing by default
    }
}
