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
 * Inventory interface (ADR-0171): panels that show the inventories and the equipment of the {@code inventory} module as
 * render commands. A {@link com.b3dgs.lionengine.inventory.ui.PanelLayout} gives the size of a panel, its optional
 * background and its named areas ({@link com.b3dgs.lionengine.inventory.ui.GridArea} for a grid of cells, {@link
 * com.b3dgs.lionengine.inventory.ui.PanelArea} for an equipment slot or a button), built in code or read from a {@code
 * lionengine.panel} file by a {@link com.b3dgs.lionengine.inventory.ui.PanelLayoutLoader}. An {@link
 * com.b3dgs.lionengine.inventory.ui.InventoryPanel} places a layout on the frame, binds an inventory to each grid area
 * and an equipment to the slot areas, and draws them with the colors and the font of a {@link
 * com.b3dgs.lionengine.inventory.ui.InventoryStyle}, over the {@link com.b3dgs.lionengine.ui.UiTheme} of the menus
 * (ADR-0477). An {@link com.b3dgs.lionengine.inventory.ui.InventoryUi} holds the panels of a screen in drawing order
 * and the item held by the pointer: it picks, places, pours, exchanges and equips items from the pointer and the
 * presses of the {@link com.b3dgs.lionengine.ui.UiInput} the game hands it each update, shows the description of the
 * item under the pointer (or, in its inspect mode, of the item pressed) in a tooltip, and reports buttons, used items
 * and items offered outside to an {@link com.b3dgs.lionengine.inventory.ui.InventoryUiListener}. Positions and sizes
 * are pixels of the logical frame, origin at the top-left, Y downward. Runtime thread only; drawing a frame allocates
 * nothing. No input device: the game hands the pointer to the interface.
 */
package com.b3dgs.lionengine.inventory.ui;
