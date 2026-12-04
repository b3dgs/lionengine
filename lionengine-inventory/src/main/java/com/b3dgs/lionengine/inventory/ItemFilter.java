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
 * A predicate on an item definition: the items an inventory accepts (REQ-INV-002, ADR-0170).
 *
 * <p>
 * Given to an {@link Inventory} at its creation and checked by {@link Inventory#canPlace(Item, int, int)},
 * {@link Inventory#place(Item, int, int)} and {@link Inventory#add(Item)}: a refused definition is never placed. The
 * answer for a definition must not change while the inventory lives, as the items already placed are not checked
 * again. Called on the thread that calls the inventory; it must not change the inventory.
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface ItemFilter
{
    /**
     * Tells whether the items of a definition are accepted.
     *
     * @param definition The definition of the item (never {@code null}).
     * @return {@code true} if its items may be placed, {@code false} to refuse them.
     */
    boolean accepts(ItemDefinition definition);
}
