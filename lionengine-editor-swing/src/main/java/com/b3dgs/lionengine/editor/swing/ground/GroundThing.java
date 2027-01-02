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

import java.util.List;

/**
 * Something that stands on a ground without being part of it, as a tree, a plant or a spike: its cells, and the columns
 * of ground under it. A cell at the surface of a foot is a tile of the ground that holds a part of the thing. Its
 * places count from its leftmost column and from the row of the lowest surface under it.
 * 
 * @param cells The cells, those of a ground only where it holds a part of the thing ({@link GroundRoots}).
 * @param feet The columns of ground it stands on, from the left.
 */
record GroundThing(List<Cell> cells, List<Foot> feet)
{
    /**
     * Get the number of columns.
     * 
     * @return The columns.
     */
    int width()
    {
        return 1 + cells.stream().mapToInt(Cell::x).max().orElse(0);
    }

    /**
     * Get the row under its lowest cell, or under its lowest foot.
     * 
     * @return The row, below 0 for under the lowest surface.
     */
    int low()
    {
        return cells.stream().mapToInt(Cell::y).min().orElse(0);
    }

    /**
     * Get the row of its highest cell.
     * 
     * @return The row.
     */
    int high()
    {
        return cells.stream().mapToInt(Cell::y).max().orElse(0);
    }

    /**
     * Get the cells at another place.
     * 
     * @param x The columns to add.
     * @param y The rows to add.
     * @return The cells.
     */
    List<Cell> move(int x, int y)
    {
        return cells.stream().map(cell -> cell.move(x, y)).toList();
    }

    /**
     * Tell whether a cell is directly over the ground, or lower.
     * 
     * @param cell The cell.
     * @return {@code true} if it is.
     */
    boolean isLow(Cell cell)
    {
        return feet.stream().anyMatch(foot -> foot.x() == cell.x() && cell.y() <= foot.y() + 1);
    }

    /**
     * Get the name of the ground it stands on.
     * 
     * @return The name, to tell it.
     */
    String describeGround()
    {
        final int slope = feet.stream().mapToInt(foot -> foot.right() - foot.left()).filter(one -> one != 0).sum();
        final String name;
        if (slope == 0)
        {
            name = "a floor";
        }
        else
        {
            name = slope > 0 ? "a slope up to the right" : "a slope down to the right";
        }
        return name;
    }

    /**
     * Get the cell of the thing directly over the surface of a foot.
     * 
     * @param foot The foot.
     * @return Its value, -1 for none.
     */
    int getSole(Foot foot)
    {
        return cells.stream()
                    .filter(cell -> cell.x() == foot.x() && cell.y() == foot.y() + 1)
                    .mapToInt(Cell::value)
                    .findFirst()
                    .orElse(-1);
    }

    /**
     * A cell.
     * 
     * @param x The column.
     * @param y The row.
     * @param value The value.
     * @param mark The marks.
     */
    record Cell(int x, int y, int value, int mark)
    {
        /**
         * Get the cell at another place.
         * 
         * @param right The columns to add.
         * @param up The rows to add.
         * @return The cell.
         */
        Cell move(int right, int up)
        {
            return new Cell(x + right, y + up, value, mark);
        }

        /**
         * Tell whether another cell has the same place.
         * 
         * @param other The other one.
         * @return {@code true} if it has.
         */
        boolean isAt(Cell other)
        {
            return x == other.x && y == other.y;
        }
    }

    /**
     * A column of ground under the thing.
     * 
     * @param x The column.
     * @param y The row that holds the surface.
     * @param left The height of the surface at the left, half tiles.
     * @param right The height at the right.
     */
    record Foot(int x, int y, int left, int right)
    {
        /**
         * Get the foot at another place.
         * 
         * @param across The columns to add.
         * @param up The rows to add.
         * @return The foot.
         */
        Foot move(int across, int up)
        {
            return new Foot(x + across, y + up, left + 2 * up, right + 2 * up);
        }
    }
}
