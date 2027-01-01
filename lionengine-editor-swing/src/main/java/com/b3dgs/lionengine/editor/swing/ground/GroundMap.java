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
package com.b3dgs.lionengine.editor.swing.ground;

import java.util.Arrays;

import com.b3dgs.lionengine.level.TileLayer;

/**
 * The cells and the marks of the ground of a map. A cell outside holds the nearest one.
 */
final class GroundMap
{
    /** The width, cells. */
    private final int width;
    /** The height, cells. */
    private final int height;
    /** The values, the bottom row first. */
    private final int[] cells;
    /** The marks. */
    private final int[] marks;

    /**
     * Create the map.
     * 
     * @param layer The ground.
     * @param none The value of an empty cell.
     */
    GroundMap(TileLayer layer, int none)
    {
        super();
        width = layer.width();
        height = layer.height();
        cells = new int[width * height];
        marks = new int[width * height];
        for (int y = 0; y < height; y++)
        {
            for (int x = 0; x < width; x++)
            {
                final int tile = layer.getTile(x, y);
                cells[y * width + x] = tile < 0 || tile >= none ? none : tile;
                marks[y * width + x] = layer.hasMarks() ? layer.getMarks(x, y) : 0;
            }
        }
    }

    /**
     * Create a map of one value.
     * 
     * @param width The width, cells.
     * @param height The height, cells.
     * @param value The value.
     */
    GroundMap(int width, int height, int value)
    {
        super();
        this.width = width;
        this.height = height;
        cells = new int[width * height];
        marks = new int[width * height];
        Arrays.fill(cells, value);
    }

    /**
     * Create a copy.
     * 
     * @param map The map copied.
     */
    private GroundMap(GroundMap map)
    {
        super();
        width = map.width;
        height = map.height;
        cells = map.cells.clone();
        marks = map.marks.clone();
    }

    /**
     * Get a copy.
     * 
     * @return The copy.
     */
    GroundMap copy()
    {
        return new GroundMap(this);
    }

    /**
     * Get the width.
     * 
     * @return The width, cells.
     */
    int getWidth()
    {
        return width;
    }

    /**
     * Get the height.
     * 
     * @return The height, cells.
     */
    int getHeight()
    {
        return height;
    }

    /**
     * Tell whether a cell is in the map.
     * 
     * @param x The column.
     * @param y The row, from the bottom.
     * @return {@code true} if it is.
     */
    boolean isIn(int x, int y)
    {
        return x >= 0 && x < width && y >= 0 && y < height;
    }

    /**
     * Get a value.
     * 
     * @param x The column.
     * @param y The row, from the bottom.
     * @return The value.
     */
    int get(int x, int y)
    {
        return cells[Math.clamp(y, 0, height - 1) * width + Math.clamp(x, 0, width - 1)];
    }

    /**
     * Get the marks of a cell.
     * 
     * @param x The column.
     * @param y The row, from the bottom.
     * @return The marks.
     */
    int getMarks(int x, int y)
    {
        return marks[Math.clamp(y, 0, height - 1) * width + Math.clamp(x, 0, width - 1)];
    }

    /**
     * Change a cell, if it is in the map.
     * 
     * @param x The column.
     * @param y The row, from the bottom.
     * @param value The value.
     * @param mark The marks.
     */
    void set(int x, int y, int value, int mark)
    {
        if (isIn(x, y))
        {
            cells[y * width + x] = value;
            marks[y * width + x] = mark;
        }
    }
}
