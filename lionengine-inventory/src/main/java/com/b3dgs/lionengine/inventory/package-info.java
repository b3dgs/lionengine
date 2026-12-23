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

/**
 * Headless grid inventory (ADR-0170): immutable item definitions ({@link
 * com.b3dgs.lionengine.inventory.ItemDefinition}, built in code with an {@link
 * com.b3dgs.lionengine.inventory.ItemDefinitionBuilder}, each with its {@link
 * com.b3dgs.lionengine.inventory.ItemIcon}), items with a count ({@link com.b3dgs.lionengine.inventory.Item}), and the
 * grid of cells that holds them ({@link com.b3dgs.lionengine.inventory.Inventory}): placement, automatic add, stacks
 * and sort, with an optional filter ({@link com.b3dgs.lionengine.inventory.ItemFilter}) and listeners of its changes
 * ({@link com.b3dgs.lionengine.inventory.InventoryListener}). A container item, a pocket, owns an inventory of its own,
 * and an {@link com.b3dgs.lionengine.inventory.Equipment} holds one item per named slot, with its listeners ({@link
 * com.b3dgs.lionengine.inventory.EquipmentListener}). A catalog ({@link com.b3dgs.lionengine.inventory.ItemCatalog},
 * read from a {@code lionengine.items} file by an {@link com.b3dgs.lionengine.inventory.ItemCatalogLoader}) holds the
 * definitions with the qualities and attributes they name, and an {@link com.b3dgs.lionengine.inventory.ItemDescriber}
 * turns an item into colored description lines. An {@link com.b3dgs.lionengine.inventory.InventoryWriter} writes the
 * content of an inventory or of an equipment in the save of the game, and an {@link
 * com.b3dgs.lionengine.inventory.InventoryReader} reads it back (ADR-0477). Plain data owned by the game, usable on a
 * server and in a test: no window, renderer or input device; one thread at a time, and the queries allocate nothing.
 */
package com.b3dgs.lionengine.inventory;
