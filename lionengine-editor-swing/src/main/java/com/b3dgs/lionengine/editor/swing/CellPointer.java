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
package com.b3dgs.lionengine.editor.swing;

import com.b3dgs.lionengine.editor.view.level.TileCell;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelCells;
import com.b3dgs.lionengine.tilemap.HexagonalLayout;
import com.b3dgs.lionengine.tilemap.IsometricLayout;
import com.b3dgs.lionengine.tilemap.TileLayout;
import com.b3dgs.lionengine.tilemap.TileStagger;

/**
 * The cell the pointer is over in a level, inside or outside it (level-format.md, "Level tab", REQ-MAP-028): a gesture
 * goes on outside the level, over the cells the grid would have there. Around a hexagonal level, that cell is the one
 * whose box from its row or its column on holds the pointer.
 */
final class CellPointer
{
    /**
     * Returns the cell at a position.
     *
     * @param level The level.
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @return The cell, kept within one level size around the level.
     */
    static TileCell find(Level level, double x, double y)
    {
        final LevelCells cells = new LevelCells(level);
        final TileLayout layout = cells.getLayout();
        final int cell = layout == null ? LevelCells.NONE : cells.getCellAt(x, y);
        final TileCell found;
        if (cell != LevelCells.NONE)
        {
            found = new TileCell(cells.getColumn(cell), cells.getRow(cell));
        }
        else if (layout == null)
        {
            found = clamp(level, x / level.tileSize(), y / level.tileSize());
        }
        else
        {
            final double scale = layout.getCellWidth() / level.tileSize();
            found = findOutside(level, layout, x * scale, y * scale);
        }
        return found;
    }

    /**
     * Returns the cell a grid that is not square would have outside a level.
     *
     * @param level The level.
     * @param layout The layout of its cells.
     * @param px The horizontal position, in pixels of the layout.
     * @param py The vertical position, in pixels of the layout.
     * @return The cell.
     */
    private static TileCell findOutside(Level level, TileLayout layout, double px, double py)
    {
        final double tx;
        final double ty;
        if (layout instanceof final IsometricLayout isometric)
        {
            tx = isometric.toGridX(px, py);
            ty = isometric.toGridY(px, py);
        }
        else
        {
            final HexagonalLayout hexagonal = (HexagonalLayout) layout;
            final TileStagger stagger = hexagonal.getStagger();
            final double width = layout.getCellWidth();
            final double height = layout.getCellHeight();
            if (stagger.isRows())
            {
                ty = Math.floor(py * 2.0 / (height + hexagonal.getSideLength()));
                tx = (stagger.isShifted((int) ty) ? px - width / 2.0 : px) / width;
            }
            else
            {
                tx = Math.floor(px * 2.0 / (width + hexagonal.getSideLength()));
                ty = (stagger.isShifted((int) tx) ? py - height / 2.0 : py) / height;
            }
        }
        return clamp(level, tx, ty);
    }

    /**
     * Returns the cell of coordinates in cells.
     *
     * @param level The level.
     * @param tx The horizontal coordinate, in cells.
     * @param ty The vertical coordinate, in cells.
     * @return The cell, kept within one level size around the level.
     */
    private static TileCell clamp(Level level, double tx, double ty)
    {
        return new TileCell(clamp(tx, level.width()), clamp(ty, level.height()));
    }

    /**
     * Returns the index of a coordinate in cells.
     *
     * @param value The coordinate.
     * @param size The size of the level on its axis, in cells.
     * @return The index, kept within one level size around the level.
     */
    private static int clamp(double value, int size)
    {
        return (int) Math.clamp(Math.floor(value), -size, 2.0 * size);
    }

    /**
     * Private constructor.
     */
    private CellPointer()
    {
        throw new UnsupportedOperationException();
    }
}
