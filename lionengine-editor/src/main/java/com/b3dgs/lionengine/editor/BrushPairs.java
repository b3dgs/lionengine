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
package com.b3dgs.lionengine.editor;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.TileLayer;
import com.b3dgs.lionengine.tilemap.TileAdjacency;
import com.b3dgs.lionengine.tilemap.TileClasses;

/**
 * The pairs of the assistant of the brush (ADR-0447): the values seen next to the neighbours of a cell of a tile layer,
 * the pairs of a layer never seen, and the levels of two cells that teach a pair. Stateless.
 */
final class BrushPairs
{
    /** The column offsets of the neighbours: left, right, below, above. */
    private static final int[] DX =
    {
        -1, 1, 0, 0
    };
    /** The row offsets of the neighbours: left, right, below, above. */
    private static final int[] DY =
    {
        0, 0, -1, 1
    };
    /** The number of neighbours of a cell. */
    private static final int NEIGHBOURS = DX.length;
    /** The index of the first vertical neighbour. */
    private static final int BELOW = 2;
    /** The name of the layer of a level of a pair. */
    private static final String PAIR = "pair";

    /**
     * Returns the value of a cell of a tile layer.
     *
     * @param tiles The layer.
     * @param tx The column.
     * @param ty The row.
     * @return The value, {@link TileClasses#EMPTY_VALUE} for an empty cell.
     */
    static int valueAt(TileLayer tiles, int tx, int ty)
    {
        return TileClasses.valueOf(tiles.getTile(tx, ty), tiles.getOrientation(tx, ty));
    }

    /**
     * Returns the values seen next to every neighbour of a cell inside its layer, best first.
     *
     * @param adjacency The pairs learnt, {@code null} for none.
     * @param tiles The layer.
     * @param tx The column, inside the layer.
     * @param ty The row, inside the layer.
     * @return The choices, the empty value excluded.
     */
    static List<LevelBrush.TileChoice> suggest(TileAdjacency adjacency, TileLayer tiles, int tx, int ty)
    {
        final List<LevelBrush.TileChoice> choices = new ArrayList<>();
        if (adjacency != null)
        {
            final int count = adjacency.getClasses().getValueCount();
            for (int value = 0; value < count; value++)
            {
                final LevelBrush.TileChoice choice = choose(adjacency, tiles, tx, ty, value);
                if (choice != null)
                {
                    choices.add(choice);
                }
            }
            choices.sort(BrushPairs::compare);
        }
        return choices;
    }

    /**
     * Tells whether every pair a value makes with the neighbours of a cell inside its layer was seen.
     *
     * @param adjacency The pairs learnt, {@code null} for none.
     * @param tiles The layer.
     * @param tx The column, inside the layer.
     * @param ty The row, inside the layer.
     * @param value The value, {@link TileClasses#EMPTY_VALUE} included.
     * @return {@code true} if every pair was seen; {@code false} if one was never seen or nothing was learnt.
     * @throws IllegalArgumentException If the value is not a value of the tileset of the pairs.
     */
    static boolean isSeen(TileAdjacency adjacency, TileLayer tiles, int tx, int ty, int value)
    {
        boolean seen = adjacency != null;
        if (seen)
        {
            adjacency.getClasses().classOf(value);
        }
        for (int i = 0; seen && i < NEIGHBOURS; i++)
        {
            final int nx = tx + DX[i];
            final int ny = ty + DY[i];
            seen = !isInside(tiles, nx, ny) || count(adjacency, i, valueAt(tiles, nx, ny), value) > 0;
        }
        return seen;
    }

    /**
     * Returns the pairs of neighbour cells of a layer never seen: each cell with its right neighbour, then with its
     * upper neighbour, rows from the bottom, each from the left.
     *
     * @param adjacency The pairs learnt, {@code null} for none (every pair unseen).
     * @param tiles The layer.
     * @return The pairs never seen.
     */
    static List<LevelBrush.UnseenPair> unseen(TileAdjacency adjacency, TileLayer tiles)
    {
        final List<LevelBrush.UnseenPair> pairs = new ArrayList<>();
        for (int ty = 0; ty < tiles.height(); ty++)
        {
            for (int tx = 0; tx < tiles.width(); tx++)
            {
                final int value = valueAt(tiles, tx, ty);
                if (tx + 1 < tiles.width() && !isPair(adjacency, TileAdjacency.HORIZONTAL, value, tiles, tx + 1, ty))
                {
                    pairs.add(new LevelBrush.UnseenPair(tx, ty, TileAdjacency.HORIZONTAL));
                }
                if (ty + 1 < tiles.height() && !isPair(adjacency, TileAdjacency.VERTICAL, value, tiles, tx, ty + 1))
                {
                    pairs.add(new LevelBrush.UnseenPair(tx, ty, TileAdjacency.VERTICAL));
                }
            }
        }
        return pairs;
    }

    /**
     * Returns the levels of two cells that teach the pairs a value makes with the neighbours of a cell inside its
     * layer.
     *
     * @param tiles The layer.
     * @param tx The column, inside the layer.
     * @param ty The row, inside the layer.
     * @param value The value.
     * @return One level per neighbour inside the layer, its one tile layer over the tileset of the layer.
     */
    static List<Level> teach(TileLayer tiles, int tx, int ty, int value)
    {
        final List<Level> levels = new ArrayList<>(NEIGHBOURS);
        for (int i = 0; i < NEIGHBOURS; i++)
        {
            final int nx = tx + DX[i];
            final int ny = ty + DY[i];
            if (isInside(tiles, nx, ny))
            {
                final int neighbour = valueAt(tiles, nx, ny);
                final boolean before = i % 2 == 0;
                levels.add(pair(tiles, i < BELOW, before ? neighbour : value, before ? value : neighbour));
            }
        }
        return levels;
    }

    /**
     * Compares two choices: the larger smallest count first, then the larger total, then the lower value.
     *
     * @param a The first choice.
     * @param b The second choice.
     * @return The order.
     */
    private static int compare(LevelBrush.TileChoice a, LevelBrush.TileChoice b)
    {
        int result = Integer.compare(b.count(), a.count());
        if (result == 0)
        {
            result = Integer.compare(b.total(), a.total());
        }
        if (result == 0)
        {
            result = Integer.compare(a.value(), b.value());
        }
        return result;
    }

    /**
     * Returns the choice of a value at a cell.
     *
     * @param adjacency The pairs learnt.
     * @param tiles The layer.
     * @param tx The column.
     * @param ty The row.
     * @param value The value.
     * @return The choice, {@code null} if a pair with a neighbour was never seen, or the value never seen without
     *         neighbour.
     */
    private static LevelBrush.TileChoice choose(TileAdjacency adjacency, TileLayer tiles, int tx, int ty, int value)
    {
        int smallest = Integer.MAX_VALUE;
        long total = 0L;
        boolean neighbour = false;
        for (int i = 0; smallest > 0 && i < NEIGHBOURS; i++)
        {
            final int nx = tx + DX[i];
            final int ny = ty + DY[i];
            if (isInside(tiles, nx, ny))
            {
                final int seen = count(adjacency, i, valueAt(tiles, nx, ny), value);
                smallest = Math.min(smallest, seen);
                total += seen;
                neighbour = true;
            }
        }
        if (!neighbour)
        {
            smallest = adjacency.getSeen(value);
            total = smallest;
        }
        return smallest > 0 ? new LevelBrush.TileChoice(value, smallest, (int) Math.min(total, Integer.MAX_VALUE))
                            : null;
    }

    /**
     * Returns the count of the pair of a value with a neighbour.
     *
     * @param adjacency The pairs learnt.
     * @param neighbour The index of the neighbour: left, right, below, above.
     * @param other The value of the neighbour.
     * @param value The value of the cell.
     * @return The count.
     */
    private static int count(TileAdjacency adjacency, int neighbour, int other, int value)
    {
        final int direction = neighbour < BELOW ? TileAdjacency.HORIZONTAL : TileAdjacency.VERTICAL;
        final boolean before = neighbour % 2 == 0;
        return adjacency.getCount(direction, before ? other : value, before ? value : other);
    }

    /**
     * Tells whether the pair of a value with the cell after it was seen.
     *
     * @param adjacency The pairs learnt, {@code null} for none.
     * @param direction The direction.
     * @param value The value of the left or lower cell.
     * @param tiles The layer.
     * @param tx The column of the right or upper cell.
     * @param ty The row of the right or upper cell.
     * @return {@code true} if seen.
     */
    private static boolean isPair(TileAdjacency adjacency, int direction, int value, TileLayer tiles, int tx, int ty)
    {
        return adjacency != null && adjacency.getCount(direction, value, valueAt(tiles, tx, ty)) > 0;
    }

    /**
     * Returns a level of two cells.
     *
     * @param tiles The layer whose tileset the level names.
     * @param horizontal {@code true} for two cells in a row, {@code false} in a column.
     * @param first The left or lower value.
     * @param second The right or upper value.
     * @return The level.
     */
    private static Level pair(TileLayer tiles, boolean horizontal, int first, int second)
    {
        final int width = horizontal ? 2 : 1;
        final int height = horizontal ? 1 : 2;
        final int[] cells =
        {
            TileClasses.tileOf(first), TileClasses.tileOf(second)
        };
        final int[] orientations =
        {
            TileClasses.orientationOf(first), TileClasses.orientationOf(second)
        };
        final TileLayer layer = new TileLayer(PAIR, tiles.tileset(), width, height, cells, orientations);
        return new Level(width, height, 1.0, List.of(layer), null, null);
    }

    /**
     * Tells whether a cell is inside a layer.
     *
     * @param tiles The layer.
     * @param tx The column.
     * @param ty The row.
     * @return {@code true} if inside.
     */
    private static boolean isInside(TileLayer tiles, int tx, int ty)
    {
        return tx >= 0 && ty >= 0 && tx < tiles.width() && ty < tiles.height();
    }

    /**
     * Private constructor.
     */
    private BrushPairs()
    {
        throw new UnsupportedOperationException();
    }
}
