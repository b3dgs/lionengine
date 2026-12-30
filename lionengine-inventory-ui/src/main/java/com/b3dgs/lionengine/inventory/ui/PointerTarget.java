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

import java.util.List;

import com.b3dgs.lionengine.inventory.Equipment;
import com.b3dgs.lionengine.inventory.Inventory;
import com.b3dgs.lionengine.inventory.Item;
import com.b3dgs.lionengine.inventory.ItemDefinition;

/**
 * What lies under the pointer of an {@link InventoryUi}: the topmost visible panel, the area of that panel, the item
 * there, and, while an item is held, the aimed rectangle and what a primary press would do there (REQ-INV-013,
 * ADR-0171 decisions 5 and 6, ADR-0178).
 *
 * <p>
 * The areas of a panel are searched in this order, the first one under the pointer taking it: the slot areas, when an
 * equipment is bound; the grid areas, over the cells of the inventory bound to them; the button areas; each list in
 * the order of the layout. The aimed rectangle of a grid has the size in cells of the item held, centered on the
 * pointer and snapped to the nearest cells; the aimed rectangle of a slot is the slot area. Locating allocates
 * nothing and changes nothing.
 * </p>
 */
final class PointerTarget
{
    /** No area: outside every visible panel, or over a panel and none of its areas. */
    static final int NONE = 0;
    /** A grid area. */
    static final int GRID = 1;
    /** A slot area. */
    static final int SLOT = 2;
    /** A button area. */
    static final int BUTTON = 3;

    /** A primary press does nothing. */
    static final int REFUSE = 0;
    /** A primary press places the item held at the aimed cells. */
    static final int PLACE = 1;
    /** A primary press pours the stack held into the aimed stack. */
    static final int POUR = 2;
    /** A primary press exchanges the item held with the aimed item. */
    static final int EXCHANGE = 3;
    /** A primary press equips the item held in the aimed slot. */
    static final int EQUIP = 4;

    /** Half of a cell, to snap the aimed rectangle to the nearest cells. */
    private static final double HALF = 0.5;

    /**
     * Tells whether a point is in a rectangle.
     *
     * @param x The horizontal coordinate of the point.
     * @param y The vertical coordinate of the point.
     * @param width The width of the rectangle, whose left edge is at {@code 0}.
     * @param height The height of the rectangle, whose top edge is at {@code 0}.
     * @return {@code true} if {@code 0 <= x < width} and {@code 0 <= y < height}.
     */
    private static boolean contains(double x, double y, double width, double height)
    {
        final boolean horizontal = x >= 0.0 && x < width;
        return horizontal && y >= 0.0 && y < height;
    }

    /**
     * Returns the cell of a coordinate, kept in the grid.
     *
     * @param offset The coordinate from the first cell, in pixels, in {@code [0, cells * size)}.
     * @param size The size of a cell, in pixels.
     * @param cells The number of cells.
     * @return The cell, in {@code [0, cells)}.
     */
    private static int cell(double offset, int size, int cells)
    {
        return Math.min((int) Math.floor(offset / size), cells - 1);
    }

    /**
     * Returns the first cell of a rectangle of cells centered on a coordinate, snapped to the nearest cells.
     *
     * @param offset The coordinate from the first cell of the grid, in pixels.
     * @param size The size of a cell, in pixels.
     * @param length The length of the rectangle, in cells.
     * @return The first cell, possibly outside the grid.
     */
    private static int aim(double offset, int size, int length)
    {
        return (int) Math.floor(offset / size - (length - 1) * HALF);
    }

    /**
     * Tells whether two items stack: the same stackable definition.
     *
     * @param held The item held.
     * @param other The other item.
     * @return {@code true} if they stack.
     */
    private static boolean stacks(Item held, Item other)
    {
        return held.getDefinition() == other.getDefinition() && held.getDefinition().isStackable();
    }

    /** The topmost visible panel under the pointer, {@code null} for none. */
    private InventoryPanel panel;
    /** The kind of the area under the pointer. */
    private int kind;
    /** The index of the area in its list of the layout. */
    private int index;
    /** The id of the area, {@code null} for none. */
    private String id;
    /** The inventory of the grid area, {@code null} if not a grid area. */
    private Inventory inventory;
    /** The equipment of the slot area, {@code null} if not a slot area. */
    private Equipment equipment;
    /** The item under the pointer: in the cell or the slot, {@code null} for none. */
    private Item item;
    /** {@code true} while an item is held over a grid or slot area: the aimed rectangle exists. */
    private boolean aimed;
    /** What a primary press would do with the item held. */
    private int action;
    /** The first column of the aimed cells. */
    private int column;
    /** The first row of the aimed cells. */
    private int row;
    /** The item in the aimed cells, {@code null} for none or several. */
    private Item aimedItem;
    /** {@code true} if several items are in the aimed cells. */
    private boolean several;
    /** The left edge of the aimed rectangle, in pixels of the frame. */
    private int left;
    /** The top edge of the aimed rectangle, in pixels of the frame. */
    private int top;
    /** The width of the aimed rectangle, in pixels. */
    private int width;
    /** The height of the aimed rectangle, in pixels. */
    private int height;

    /**
     * Creates the target, over nothing.
     */
    PointerTarget()
    {
        super();
    }

    /**
     * Locates the pointer: the topmost visible panel under it, the area, the item there and, while an item is held,
     * the aimed rectangle and its action. Allocates nothing.
     *
     * @param panels The panels, in drawing order.
     * @param x The horizontal position of the pointer, in pixels of the frame.
     * @param y The vertical position of the pointer, in pixels of the frame.
     * @param inside {@code true} if the pointer is inside the frame; outside, it is over nothing.
     * @param held The item held, {@code null} for none.
     */
    void locate(List<InventoryPanel> panels, double x, double y, boolean inside, Item held)
    {
        clear();
        if (inside)
        {
            for (int i = panels.size() - 1; i >= 0 && panel == null; i--)
            {
                final InventoryPanel candidate = panels.get(i);
                final PanelLayout layout = candidate.getLayout();
                if (candidate.isVisible()
                    && contains(x - candidate.getShownX(), y - candidate.getY(), layout.width(), layout.height()))
                {
                    panel = candidate;
                }
            }
        }
        if (panel != null)
        {
            final double px = x - panel.getShownX();
            final double py = y - panel.getY();
            locateSlot(px, py);
            if (kind == NONE)
            {
                locateGrid(px, py);
            }
            if (kind == NONE)
            {
                locateButton(px, py);
            }
            if (held != null)
            {
                aim(held, px, py);
            }
        }
    }

    /**
     * Forgets the panel if it is the one under the pointer.
     *
     * @param removed The panel removed from the screen.
     */
    void forget(InventoryPanel removed)
    {
        if (panel == removed)
        {
            clear();
        }
    }

    /**
     * Returns the topmost visible panel under the pointer.
     *
     * @return The panel, {@code null} for none.
     */
    InventoryPanel getPanel()
    {
        return panel;
    }

    /**
     * Returns the kind of the area under the pointer.
     *
     * @return {@link #NONE}, {@link #GRID}, {@link #SLOT} or {@link #BUTTON}.
     */
    int getKind()
    {
        return kind;
    }

    /**
     * Returns the id of the area under the pointer.
     *
     * @return The id, {@code null} for none.
     */
    String getId()
    {
        return id;
    }

    /**
     * Returns the inventory of the grid area under the pointer.
     *
     * @return The inventory, {@code null} if not over a grid area.
     */
    Inventory getInventory()
    {
        return inventory;
    }

    /**
     * Returns the equipment of the slot area under the pointer.
     *
     * @return The equipment, {@code null} if not over a slot area.
     */
    Equipment getEquipment()
    {
        return equipment;
    }

    /**
     * Returns the item under the pointer.
     *
     * @return The item of the cell or of the slot, {@code null} for none.
     */
    Item getItem()
    {
        return item;
    }

    /**
     * Tells whether the aimed rectangle exists: an item held over a grid area or a slot area.
     *
     * @return {@code true} if it exists.
     */
    boolean isAimed()
    {
        return aimed;
    }

    /**
     * Returns what a primary press would do with the item held.
     *
     * @return {@link #REFUSE}, {@link #PLACE}, {@link #POUR}, {@link #EXCHANGE} or {@link #EQUIP}.
     */
    int getAction()
    {
        return action;
    }

    /**
     * Returns the first column of the aimed cells.
     *
     * @return The column.
     */
    int getColumn()
    {
        return column;
    }

    /**
     * Returns the first row of the aimed cells.
     *
     * @return The row.
     */
    int getRow()
    {
        return row;
    }

    /**
     * Returns the one item in the aimed cells.
     *
     * @return The item, {@code null} for none or several.
     */
    Item getAimedItem()
    {
        return aimedItem;
    }

    /**
     * Returns the left edge of the aimed rectangle.
     *
     * @return The left edge, in pixels of the frame.
     */
    int getLeft()
    {
        return left;
    }

    /**
     * Returns the top edge of the aimed rectangle.
     *
     * @return The top edge, in pixels of the frame.
     */
    int getTop()
    {
        return top;
    }

    /**
     * Returns the width of the aimed rectangle.
     *
     * @return The width, in pixels.
     */
    int getWidth()
    {
        return width;
    }

    /**
     * Returns the height of the aimed rectangle.
     *
     * @return The height, in pixels.
     */
    int getHeight()
    {
        return height;
    }

    /**
     * Over nothing.
     */
    private void clear()
    {
        panel = null;
        kind = NONE;
        id = null;
        inventory = null;
        equipment = null;
        item = null;
        aimed = false;
        action = REFUSE;
        aimedItem = null;
        several = false;
    }

    /**
     * Locates a slot area of the panel under the pointer, if an equipment is bound.
     *
     * @param px The horizontal position of the pointer from the panel, in pixels.
     * @param py The vertical position of the pointer from the panel, in pixels.
     */
    private void locateSlot(double px, double py)
    {
        final Equipment bound = panel.getEquipment();
        if (bound != null)
        {
            final List<PanelArea> slots = panel.getLayout().slots();
            final int count = slots.size();
            for (int i = 0; i < count && kind == NONE; i++)
            {
                final PanelArea slot = slots.get(i);
                if (contains(px - slot.x(), py - slot.y(), slot.width(), slot.height()))
                {
                    kind = SLOT;
                    index = i;
                    id = slot.id();
                    equipment = bound;
                    item = bound.getItem(id);
                }
            }
        }
    }

    /**
     * Locates a grid area of the panel under the pointer, over the cells of the inventory bound to it.
     *
     * @param px The horizontal position of the pointer from the panel, in pixels.
     * @param py The vertical position of the pointer from the panel, in pixels.
     */
    private void locateGrid(double px, double py)
    {
        final List<GridArea> grids = panel.getLayout().grids();
        final int count = grids.size();
        for (int i = 0; i < count && kind == NONE; i++)
        {
            final GridArea grid = grids.get(i);
            final Inventory bound = panel.getInventory(i);
            final double gx = px - grid.x();
            final double gy = py - grid.y();
            if (bound != null
                && contains(gx,
                            gy,
                            (double) bound.getColumns() * grid.cellWidth(),
                            (double) bound.getRows() * grid.cellHeight()))
            {
                kind = GRID;
                index = i;
                id = grid.id();
                inventory = bound;
                item = bound.getItemAt(cell(gx, grid.cellWidth(), bound.getColumns()),
                                       cell(gy, grid.cellHeight(), bound.getRows()));
            }
        }
    }

    /**
     * Locates a button area of the panel under the pointer.
     *
     * @param px The horizontal position of the pointer from the panel, in pixels.
     * @param py The vertical position of the pointer from the panel, in pixels.
     */
    private void locateButton(double px, double py)
    {
        final List<PanelArea> buttons = panel.getLayout().buttons();
        final int count = buttons.size();
        for (int i = 0; i < count && kind == NONE; i++)
        {
            final PanelArea button = buttons.get(i);
            if (contains(px - button.x(), py - button.y(), button.width(), button.height()))
            {
                kind = BUTTON;
                index = i;
                id = button.id();
            }
        }
    }

    /**
     * Computes the aimed rectangle of the item held and what a primary press would do there.
     *
     * @param held The item held.
     * @param px The horizontal position of the pointer from the panel, in pixels.
     * @param py The vertical position of the pointer from the panel, in pixels.
     */
    private void aim(Item held, double px, double py)
    {
        if (kind == GRID)
        {
            final GridArea grid = panel.getLayout().grids().get(index);
            final ItemDefinition definition = held.getDefinition();
            column = aim(px - grid.x(), grid.cellWidth(), definition.getWidth());
            row = aim(py - grid.y(), grid.cellHeight(), definition.getHeight());
            left = panel.getShownX() + grid.x() + column * grid.cellWidth();
            top = panel.getY() + grid.y() + row * grid.cellHeight();
            width = definition.getWidth() * grid.cellWidth();
            height = definition.getHeight() * grid.cellHeight();
            action = actionInGrid(held);
            aimed = true;
        }
        else if (kind == SLOT)
        {
            final PanelArea slot = panel.getLayout().slots().get(index);
            left = panel.getShownX() + slot.x();
            top = panel.getY() + slot.y();
            width = slot.width();
            height = slot.height();
            if (equipment.canEquip(id, held))
            {
                action = EQUIP;
            }
            aimed = true;
        }
    }

    /**
     * Returns what a primary press would do with the item held at the aimed cells.
     *
     * @param held The item held.
     * @return The action.
     */
    private int actionInGrid(Item held)
    {
        int result = REFUSE;
        if (isInGrid(held.getDefinition()))
        {
            findAimedItems(held.getDefinition());
            result = actionOnCells(held);
        }
        return result;
    }

    /**
     * Returns what a primary press would do with the item held on the aimed cells, inside the grid.
     *
     * @param held The item held.
     * @return The action.
     */
    private int actionOnCells(Item held)
    {
        final int result;
        if (several)
        {
            result = REFUSE;
        }
        else if (aimedItem != null)
        {
            result = actionOnItem(held);
        }
        else if (inventory.canPlace(held, column, row))
        {
            result = PLACE;
        }
        else
        {
            result = REFUSE;
        }
        return result;
    }

    /**
     * Returns what a primary press would do with the item held on the one item of the aimed cells.
     *
     * @param held The item held.
     * @return {@link #POUR} on a stack of the same definition that is not full, {@link #REFUSE} on a full one,
     *         {@link #EXCHANGE} on another item when the filter of the inventory accepts the held definition,
     *         {@link #REFUSE} otherwise.
     */
    private int actionOnItem(Item held)
    {
        final int result;
        if (stacks(held, aimedItem))
        {
            if (aimedItem.getCount() < aimedItem.getDefinition().getMaxStack())
            {
                result = POUR;
            }
            else
            {
                result = REFUSE;
            }
        }
        else if (inventory.accepts(held.getDefinition()))
        {
            result = EXCHANGE;
        }
        else
        {
            result = REFUSE;
        }
        return result;
    }

    /**
     * Tells whether the aimed cells are in the grid of the inventory.
     *
     * @param definition The definition of the item held.
     * @return {@code true} if every aimed cell is in the grid.
     */
    private boolean isInGrid(ItemDefinition definition)
    {
        final boolean horizontal = column >= 0 && column <= inventory.getColumns() - definition.getWidth();
        return horizontal && row >= 0 && row <= inventory.getRows() - definition.getHeight();
    }

    /**
     * Finds the items of the aimed cells: {@link #aimedItem} for one, {@link #several} for more.
     *
     * @param definition The definition of the item held.
     */
    private void findAimedItems(ItemDefinition definition)
    {
        final int columns = definition.getWidth();
        final int rows = definition.getHeight();
        for (int y = 0; y < rows && !several; y++)
        {
            for (int x = 0; x < columns && !several; x++)
            {
                final Item occupant = inventory.getItemAt(column + x, row + y);
                if (occupant != null && occupant != aimedItem)
                {
                    several = aimedItem != null;
                    aimedItem = occupant;
                }
            }
        }
        if (several)
        {
            aimedItem = null;
        }
    }
}
