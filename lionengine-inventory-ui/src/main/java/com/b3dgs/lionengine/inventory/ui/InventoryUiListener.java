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
package com.b3dgs.lionengine.inventory.ui;

import com.b3dgs.lionengine.inventory.Item;

/**
 * Receives what the player asks of an {@link InventoryUi} that only the game can do: a button pressed, an item used,
 * an item offered outside the panels (REQ-INV-013, ADR-0171 decision 9, ADR-0178).
 *
 * <p>
 * Given to the screen when it is created; called synchronously during {@link InventoryUi#update(double, double,
 * boolean, boolean, boolean, boolean)}, on the runtime thread, once per press at most. A method may change the model
 * (sort an inventory, remove the item used), show or hide panels, or add and remove them: the screen reads the model
 * and its panels again after the call. What a button or a used item does is the game's code. Each method does nothing
 * by default, so that a game overrides only those it needs.
 * </p>
 *
 * @since 11.0.0
 */
public interface InventoryUiListener
{
    /**
     * A primary press with nothing held on a button area of a visible panel: the game sorts an inventory, closes the
     * panel, or does what the button means.
     *
     * @param panel The panel of the button.
     * @param button The id of the button area.
     */
    default void onButtonPressed(InventoryPanel panel, String button)
    {
        // Nothing by default
    }

    /**
     * A secondary press with nothing held on an item of a grid area or of a slot area: the game drinks the potion,
     * equips the sword, or opens the panel of the pocket. The item stays where it is unless the game moves it.
     *
     * @param panel The panel of the item.
     * @param item The item pressed, in an inventory bound to the panel or in a slot of its equipment.
     */
    default void onItemUsed(InventoryPanel panel, Item item)
    {
        // Nothing by default
    }

    /**
     * A primary press with an item held, the pointer inside the frame and over no visible panel: the game may take the
     * item, to throw it on the ground or destroy it.
     *
     * @param item The item held, in no inventory and no slot.
     * @return {@code true} if the game took the item, which the screen then no longer holds; {@code false} to leave
     *         it held, the answer by default.
     */
    default boolean onItemOffered(Item item)
    {
        return false;
    }
}
