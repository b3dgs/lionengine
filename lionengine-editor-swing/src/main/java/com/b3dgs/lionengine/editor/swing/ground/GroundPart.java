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

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.editor.swing.ground.GroundThing.Cell;

/**
 * A whole ground of a map, from one end to the other, with what stands on it and what hangs from it: it moves as one.
 */
final class GroundPart
{
    /** The steps to the cells beside one, across. */
    private static final int[] ACROSS =
    {
        1, -1, 0, 0
    };
    /** The same steps, up. */
    private static final int[] UP =
    {
        0, 0, 1, -1
    };

    /** The pairs seen. */
    private final GroundPairs pairs;
    /** The map that holds it. */
    private final GroundMap map;
    /** The map without it. */
    private final GroundMap rest;
    /** Its cells by place. */
    private final Map<Long, Cell> cells = new HashMap<>();

    /**
     * Create the part.
     * 
     * @param pairs The pairs seen.
     * @param map The map that holds it.
     * @param cells Its cells.
     */
    GroundPart(GroundPairs pairs, GroundMap map, List<Cell> cells)
    {
        super();
        this.pairs = pairs;
        this.map = map;
        rest = map.copy();
        for (final Cell cell : cells)
        {
            this.cells.put(key(cell.x(), cell.y()), cell);
            rest.set(cell.x(), cell.y(), pairs.getOutside(), 0);
        }
    }

    /**
     * Get the key of a place.
     * 
     * @param x The column.
     * @param y The row.
     * @return The key.
     */
    private static Long key(int x, int y)
    {
        return Long.valueOf(((long) x << Integer.SIZE) + y);
    }

    /**
     * Get the cells.
     * 
     * @return The cells, at their places.
     */
    List<Cell> getCells()
    {
        return List.copyOf(cells.values());
    }

    /**
     * Get the map without the part.
     * 
     * @return The map.
     */
    GroundMap getRest()
    {
        return rest;
    }

    /**
     * Tell whether the part may leave its place: no other ground is joined to it. What only
     * touches it, without a join the maps show, does not hold it.
     * 
     * @return {@code true} if it may.
     */
    boolean isApart()
    {
        return cells.values().stream().allMatch(cell ->
        {
            boolean apart = true;
            for (int i = 0; i < ACROSS.length && apart; i++)
            {
                final int x = cell.x() + ACROSS[i];
                final int y = cell.y() + UP[i];
                apart = !map.isIn(x, y) || cells.containsKey(key(x, y))
                        || isFitting(pairs.getOutside(), rest.get(x, y), i)
                        || !isFitting(cell.value(), rest.get(x, y), i);
            }
            return apart;
        });
    }

    /**
     * Get the part at another place, whether it fits there or not.
     * 
     * @param right The columns it moves, to the right.
     * @param up The rows it moves, up.
     * @return Its cells in the map, longer when it stands on the bottom of the map and goes up.
     */
    Map<Long, Cell> move(int right, int up)
    {
        final Map<Long, Cell> moved = new HashMap<>();
        for (final Cell cell : cells.values())
        {
            final Cell one = new Cell(cell.x() + right, cell.y() + up, cell.value(), cell.mark());
            if (one.y() >= 0)
            {
                moved.put(key(one.x(), one.y()), one);
            }
        }
        for (int y = up - 1; y >= 0; y--)
        {
            for (int x = 0; x < map.getWidth(); x++)
            {
                if (cells.containsKey(key(x - right, 0)))
                {
                    moved.put(key(x, y), new Cell(x, y, findUnder(moved, x, y), 0));
                }
            }
        }
        return moved;
    }

    /**
     * Find the value that continues the part down.
     * 
     * @param moved The cells over it and at its left.
     * @param x The column.
     * @param y The row.
     * @return The value.
     */
    private int findUnder(Map<Long, Cell> moved, int x, int y)
    {
        final int over = moved.get(key(x, y + 1)).value();
        int best = over;
        if (!pairs.isInside(over))
        {
            final Cell left = moved.get(key(x - 1, y));
            final int beside = left == null ? pairs.getOutside() : left.value();
            final boolean last = !moved.containsKey(key(x + 1, y + 1));
            double lowest = Double.POSITIVE_INFINITY;
            for (int value = 0; value < pairs.getTiles().getNone(); value++)
            {
                final double cost = pairs.getOver(value, over) + pairs.getBeside(beside, value)
                                    + (last ? pairs.getBeside(value, pairs.getOutside()) : 0.0);
                if (value != pairs.getOutside() && cost < lowest)
                {
                    lowest = cost;
                    best = value;
                }
            }
        }
        return best;
    }

    /**
     * Put the part at another place.
     * 
     * @param right The columns it moves, to the right.
     * @param up The rows it moves, up.
     * @return The map with the part there, {@code null} if it does not fit.
     */
    GroundMap put(int right, int up)
    {
        final Map<Long, Cell> moved = move(right, up);
        final boolean free = moved.values()
                                  .stream()
                                  .allMatch(cell -> map.isIn(cell.x(), cell.y())
                                                    && rest.get(cell.x(), cell.y()) == pairs.getOutside());
        final boolean standing = moved.size() >= cells.size() || !moved.isEmpty() && up < 0 && isOnBottom();
        GroundMap placed = null;
        if (free && standing && moved.values().stream().allMatch(cell -> isFitting(moved, cell, right, up)))
        {
            placed = rest.copy();
            for (final Cell cell : moved.values())
            {
                placed.set(cell.x(), cell.y(), cell.value(), cell.mark());
            }
        }
        return placed;
    }

    /**
     * Tell whether the part goes down to the bottom of the map.
     * 
     * @return {@code true} if it does.
     */
    private boolean isOnBottom()
    {
        return cells.values().stream().anyMatch(cell -> cell.y() == 0);
    }

    /**
     * Tell whether a cell of the part fits what is beside it: a pair seen, or the one it already had.
     * 
     * @param moved The part at its place.
     * @param cell The cell.
     * @param right The columns it moved.
     * @param up The rows it moved.
     * @return {@code true} if it does.
     */
    private boolean isFitting(Map<Long, Cell> moved, Cell cell, int right, int up)
    {
        boolean fitting = true;
        for (int i = 0; i < ACROSS.length && fitting; i++)
        {
            final int x = cell.x() + ACROSS[i];
            final int y = cell.y() + UP[i];
            final boolean own = !map.isIn(x, y) || moved.containsKey(key(x, y));
            fitting = own
                      || map.isIn(x - right, y - up) && map.get(x - right, y - up) == rest.get(x, y)
                      || isFitting(cell.value(), rest.get(x, y), i);
        }
        return fitting;
    }

    /**
     * Tell whether two values fit.
     * 
     * @param value The value of a cell.
     * @param other The one beside it.
     * @param side The step from the cell to the other one.
     * @return {@code true} if they do.
     */
    private boolean isFitting(int value, int other, int side)
    {
        final boolean after = ACROSS[side] + UP[side] > 0;
        return pairs.isFitting(after ? value : other, after ? other : value, UP[side] != 0);
    }
}
