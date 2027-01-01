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
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;

/**
 * Finds the grounds the maps cut in the open: a side drawn up to its end with nothing beside it, where the drawing
 * goes on nearly everywhere else. It is a place a player never sees, where the map was left unfinished, or one cut by
 * hand: it does not tell how a ground ends.
 */
final class GroundCuts
{
    /** The part of a side that is drawn when nothing ends there. */
    private static final double DRAWN = 0.9;
    /** How many times more a side goes on than it is cut, for the cut to be odd. */
    private static final int ODD = 4;
    /** The most lines of the maps an odd cut is made along. */
    private static final int LINES = 3;

    /** The tiles. */
    private final GroundTiles tiles;
    /** The value around the grounds. */
    private final int outside;
    /** The places where a side meets the outside. */
    private final Map<Side, Set<Place>> ends = new HashMap<>();
    /** The places where it meets something else. */
    private final Map<Side, Set<Place>> joints = new HashMap<>();
    /** The sides that are the top of a ground. */
    private final Set<Side> floors = new HashSet<>();

    /**
     * Look at the maps.
     * 
     * @param tiles The tiles.
     * @param outside The value around the grounds.
     * @param maps The maps.
     */
    GroundCuts(GroundTiles tiles, int outside, List<GroundMap> maps)
    {
        super();
        this.tiles = tiles;
        this.outside = outside;
        for (final GroundMap map : maps)
        {
            final int width = map.getWidth();
            for (int i = 0; i < width * map.getHeight(); i++)
            {
                look(map, i % width, i / width);
            }
        }
    }

    /**
     * Look at the four sides of a cell.
     * 
     * @param map The map.
     * @param x The column.
     * @param y The row.
     */
    private void look(GroundMap map, int x, int y)
    {
        final int value = map.get(x, y);
        if (value != outside)
        {
            final Place place = new Place(x, y);
            for (final Way way : Way.values())
            {
                if (map.isIn(x + way.x, y + way.y))
                {
                    (map.get(x + way.x, y + way.y) == outside ? ends : joints)
                                                                              .computeIfAbsent(new Side(value, way),
                                                                                               key -> new HashSet<>())
                                                                              .add(place);
                }
            }
            if (tiles.getSurface(value, map.getMarks(x, y)) != null)
            {
                floors.add(new Side(value, Way.UP));
            }
        }
    }

    /**
     * Get the sides the maps cut in the open.
     * 
     * @return The sides, none of them is how a ground ends.
     */
    List<Side> getSides()
    {
        return ends.keySet().stream().filter(this::isCut).toList();
    }

    /**
     * Tell whether a side that meets the outside is cut there: seen at one place of all the maps, as the variants of a
     * map have the same ones, or cut along a few lines and going on nearly everywhere else, but for the top of a
     * ground.
     * 
     * @param side The side.
     * @return {@code true} if it is.
     */
    private boolean isCut(Side side)
    {
        final int cut = ends.get(side).size();
        final int joined = joints.getOrDefault(side, Set.of()).size();
        final boolean odd = joined >= cut * ODD && countLines(side) <= LINES && !floors.contains(side);
        return (cut == 1 || odd) && isDrawn(side);
    }

    /**
     * Count the lines of the maps a side ends on: a map is cut along a few of them, a ground ends anywhere.
     * 
     * @param side The side.
     * @return The number of columns for the left and the right, of rows for the others.
     */
    private long countLines(Side side)
    {
        return ends.get(side).stream().mapToInt(place -> side.way.x == 0 ? place.y : place.x).distinct().count();
    }

    /**
     * Tell whether a side is drawn up to its end.
     * 
     * @param side The side.
     * @return {@code true} if it is.
     */
    private boolean isDrawn(Side side)
    {
        final int size = tiles.getTileset().getGrid().cellWidth();
        final Way way = side.way;
        return IntStream.range(0, size)
                        .filter(i -> !tiles.isLike(side.value,
                                                   outside,
                                                   way.getColumn(i, size - 1),
                                                   way.getRow(i, size - 1)))
                        .count() >= size * DRAWN;
    }

    /**
     * The ways out of a cell.
     */
    enum Way
    {
        /** To the left. */
        LEFT(-1, 0),
        /** To the right. */
        RIGHT(1, 0),
        /** Down. */
        DOWN(0, -1),
        /** Up. */
        UP(0, 1);

        /** The columns to the next cell. */
        private final int x;
        /** The rows to it. */
        private final int y;

        /**
         * Create a way.
         * 
         * @param x The columns to the next cell.
         * @param y The rows to it.
         */
        Way(int x, int y)
        {
            this.x = x;
            this.y = y;
        }

        /**
         * Get the column of a pixel of the side that way.
         * 
         * @param index The index of the pixel.
         * @param last The last column of a tile.
         * @return The column.
         */
        private int getColumn(int index, int last)
        {
            return x == 0 ? index : Math.max(0, x) * last;
        }

        /**
         * Get the row of a pixel of the side that way.
         * 
         * @param index The index of the pixel.
         * @param last The last row of a tile.
         * @return The row, from the top.
         */
        private int getRow(int index, int last)
        {
            return y == 0 ? index : Math.max(0, -y) * last;
        }
    }

    /**
     * A side of a value.
     * 
     * @param value The value.
     * @param way The way out of it.
     */
    record Side(int value, Way way)
    {
        // Nothing more
    }

    /**
     * A cell of the maps.
     * 
     * @param x The column.
     * @param y The row.
     */
    private record Place(int x, int y)
    {
        // Nothing more
    }
}
