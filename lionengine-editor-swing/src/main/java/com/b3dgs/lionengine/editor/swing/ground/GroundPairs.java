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
import java.util.BitSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntPredicate;
import java.util.stream.IntStream;

/**
 * What the maps of a tileset put side by side: a pair of tiles seen in a map costs nothing, another one costs more the
 * more the pixels that touch differ. The squares of four cells seen give the context of a pair.
 */
final class GroundPairs
{
    /** What an unseen pair costs at least. */
    private static final double UNSEEN = 0.3;
    /** What the distance of its pixels adds. */
    private static final double PIXELS = 6.0;
    /** The distance of two sides that are nearly the same picture. */
    private static final double LIKE = 0.1;
    /** The distance from which a side beside nothing is drawn up to its end. */
    private static final double ODD = 0.9;
    /** What a side with no border costs more. */
    private static final double CUT = 1.5;
    /** What an unseen square costs at least. */
    private static final double SQUARE = 0.2;
    /** What the distance of its pixels adds. */
    private static final double SQUARE_PIXELS = 3.0;
    /** The number of bits that remember the squares, a power of two. */
    private static final int BITS = 1 << 26;
    /** Spreads the squares over the bits. */
    private static final long SPREAD = 0x9E37_79B9_7F4A_7C15L;
    /** The shift of a hash to its best bits. */
    private static final int SHIFT = 38;

    /** The tiles. */
    private final GroundTiles tiles;
    /** The value around the grounds: the sky, or the inside of a cave. */
    private final int outside;
    /** The plain value that fills the grounds. */
    private final int inside;
    /** The number of values. */
    private final int count;
    /** The cost of each pair side by side, 0 for a seen one. */
    private final double[][] beside;
    /** The cost of each pair one over the other, 0 for a seen one. */
    private final double[][] over;
    /** The values that show the outside. */
    private final boolean[] shown;
    /** The squares seen. */
    private final BitSet squares = new BitSet(BITS);

    /**
     * Learn the pairs.
     * 
     * @param tiles The tiles.
     * @param maps The maps.
     */
    GroundPairs(GroundTiles tiles, List<GroundMap> maps)
    {
        super();
        this.tiles = tiles;
        count = tiles.getNone() + 1;
        beside = new double[count][count];
        over = new double[count][count];
        shown = new boolean[count];
        for (int i = 0; i < count; i++)
        {
            for (int j = 0; j < count; j++)
            {
                beside[i][j] = UNSEEN + PIXELS * tiles.getBeside(i, j);
                over[i][j] = UNSEEN + PIXELS * tiles.getOver(i, j);
            }
        }
        final int[] uses = new int[count];
        for (final GroundMap map : maps)
        {
            learn(map, uses);
        }
        outside = findMost(uses, i -> true);
        forget(maps);
        inside = findMost(uses, i -> isInside(i) && beside[i][i] <= 0.0 && over[i][i] <= 0.0);
        for (int i = 0; i < count; i++)
        {
            open(beside, i);
            open(over, i);
        }
        final int size = tiles.getTileset().getGrid().cellWidth();
        for (int i = 0; i < count; i++)
        {
            final int value = i;
            shown[i] = IntStream.range(0, size * size).anyMatch(j -> isOutside(value, j % size, j / size));
        }
        beside[outside][outside] = 0.0;
        over[outside][outside] = 0.0;
    }

    /**
     * Forget the odd places of the maps: a side drawn up to its end with nothing beside it, at one place of all of
     * them. It is where a ground was cut by hand, or goes on behind the edge of the screen, not how one ends.
     * 
     * @param maps The maps.
     */
    private void forget(List<GroundMap> maps)
    {
        final Map<Join, Set<List<Integer>>> places = new HashMap<>();
        for (final GroundMap map : maps)
        {
            final int width = map.getWidth();
            for (int i = 0; i < width * map.getHeight(); i++)
            {
                add(places, map, i % width, i / width, false);
                add(places, map, i % width, i / width, true);
            }
        }
        for (final Map.Entry<Join, Set<List<Integer>>> entry : places.entrySet())
        {
            final Join join = entry.getKey();
            final double distance = join.above()
                                                 ? tiles.getOver(join.first(), join.second())
                                                 : tiles.getBeside(join.first(), join.second());
            if (entry.getValue().size() == 1 && distance >= ODD)
            {
                (join.above() ? over : beside)[join.first()][join.second()] = UNSEEN + PIXELS * distance;
            }
        }
    }

    /**
     * Add the place of a pair that is half outside.
     * 
     * @param places The places of each pair, added to.
     * @param map The map.
     * @param x The column of a cell.
     * @param y Its row.
     * @param above {@code true} for the one over it, {@code false} for the one at its right.
     */
    private void add(Map<Join, Set<List<Integer>>> places, GroundMap map, int x, int y, boolean above)
    {
        final int right = above ? x : x + 1;
        final int up = above ? y + 1 : y;
        final Join join = new Join(map.get(x, y), map.get(right, up), above);
        if (map.isIn(right, up)
            && join.first() != join.second()
            && (join.first() == outside || join.second() == outside))
        {
            places.computeIfAbsent(join, key -> new HashSet<>()).add(List.of(Integer.valueOf(x), Integer.valueOf(y)));
        }
    }

    /**
     * Make a value cut in the open cost more: its side has no border, whatever its colors.
     * 
     * @param costs The costs of the pairs.
     * @param value The value.
     */
    private void open(double[][] costs, int value)
    {
        costs[value][outside] += costs[value][outside] > 0.0 ? CUT : 0.0;
        costs[outside][value] += costs[outside][value] > 0.0 ? CUT : 0.0;
    }

    /**
     * Find the value used the most.
     * 
     * @param uses The number of cells of each value.
     * @param concerned Tells whether a value counts.
     * @return The value, -1 if none counts.
     */
    private static int findMost(int[] uses, IntPredicate concerned)
    {
        int most = -1;
        for (int i = 0; i < uses.length; i++)
        {
            most = concerned.test(i) && (most < 0 || uses[i] > uses[most]) ? i : most;
        }
        return most;
    }

    /**
     * Learn the pairs of a map.
     * 
     * @param map The map.
     * @param uses The number of cells of each value, increased.
     */
    private void learn(GroundMap map, int[] uses)
    {
        for (int y = 0; y < map.getHeight(); y++)
        {
            for (int x = 0; x < map.getWidth(); x++)
            {
                final int value = map.get(x, y);
                final int right = map.get(x + 1, y);
                final int up = map.get(x, y + 1);
                uses[value]++;
                if (map.isIn(x + 1, y))
                {
                    beside[value][right] = 0.0;
                }
                if (map.isIn(x, y + 1))
                {
                    over[value][up] = 0.0;
                }
                if (map.isIn(x + 1, y + 1))
                {
                    squares.set(hash(value, right, up, map.get(x + 1, y + 1)));
                }
            }
        }
    }

    /**
     * Get the bit of a square.
     * 
     * @param value The value at the bottom left.
     * @param right The one on its right.
     * @param up The one over it.
     * @param corner The last one.
     * @return The bit.
     */
    private int hash(int value, int right, int up, int corner)
    {
        final long key = ((value * (long) count + right) * count + up) * count + corner;
        return (int) (key * SPREAD >>> SHIFT);
    }

    /**
     * Get the tiles.
     * 
     * @return The tiles.
     */
    GroundTiles getTiles()
    {
        return tiles;
    }

    /**
     * Tell whether a value shows the outside in some pixels.
     * 
     * @param value The value.
     * @return {@code true} if it does.
     */
    boolean isOpen(int value)
    {
        return shown[value];
    }

    /**
     * Tell whether a pixel of a value is what is around the grounds: empty, or as the one of the plain value there.
     * 
     * @param value The value.
     * @param x The horizontal place in the tile.
     * @param y The vertical place in the tile, from its top.
     * @return {@code true} if it is.
     */
    boolean isOutside(int value, int x, int y)
    {
        return value == outside || tiles.isLike(value, outside, x, y);
    }

    /**
     * Get the value around the grounds.
     * 
     * @return The value.
     */
    int getOutside()
    {
        return outside;
    }

    /**
     * Get the plain value that fills the grounds.
     * 
     * @return The value, below 0 if the maps have none.
     */
    int getInside()
    {
        return inside;
    }

    /**
     * Tell whether a value is the plain inside of a ground.
     * 
     * @param value The value.
     * @return {@code true} if it is, never for the one around the grounds.
     */
    boolean isInside(int value)
    {
        return value != outside && tiles.isPlain(value);
    }

    /**
     * Tell whether a value is part of the body of a ground.
     * 
     * @param value The value.
     * @return {@code true} if it is neither the outside nor a plain inside.
     */
    boolean isBody(int value)
    {
        return value != outside && !isInside(value);
    }

    /**
     * Get the cost of a pair side by side.
     * 
     * @param left The left value.
     * @param right The right one.
     * @return The cost, 0 for a pair seen.
     */
    double getBeside(int left, int right)
    {
        return beside[left][right];
    }

    /**
     * Tell whether two values fit: the maps show them together, or their sides are nearly the same picture.
     * 
     * @param first The left one, or the lower one.
     * @param second The other one.
     * @param above {@code true} for the second one over the first one, {@code false} for the second one at its right.
     * @return {@code true} if they do.
     */
    boolean isFitting(int first, int second, boolean above)
    {
        final double cost = above ? over[first][second] : beside[first][second];
        return cost <= 0.0 || (above ? tiles.getOver(first, second) : tiles.getBeside(first, second)) <= LIKE;
    }

    /**
     * Get the cost of a pair one over the other.
     * 
     * @param low The lower value.
     * @param high The upper one.
     * @return The cost, 0 for a pair seen.
     */
    double getOver(int low, int high)
    {
        return over[low][high];
    }

    /**
     * Get the cost of a square of four cells never seen.
     * 
     * @param value The value at the bottom left.
     * @param right The one on its right.
     * @param up The one over it.
     * @param corner The last one.
     * @return The cost, 0 for a square seen.
     */
    double getSquare(int value, int right, int up, int corner)
    {
        double cost = 0.0;
        if (!squares.get(hash(value, right, up, corner)))
        {
            cost = SQUARE + SQUARE_PIXELS * tiles.getBeside(value, right) + SQUARE_PIXELS * tiles.getBeside(up, corner);
        }
        return cost;
    }

    /**
     * Get the values of a column of the outside.
     * 
     * @return The values.
     */
    int[] createColumn()
    {
        final int[] column = new int[GroundColumn.ROWS];
        Arrays.fill(column, outside);
        return column;
    }

    /**
     * Count the seams of some cells that do not fit: with what is beside them and over them, as what is under them is
     * their ground.
     * 
     * @param cells The cells.
     * @param map The map that holds them.
     * @return The seams that do not fit, 0 if the cells are right.
     */
    int countSeams(List<GroundThing.Cell> cells, GroundMap map)
    {
        int bad = 0;
        for (final GroundThing.Cell cell : cells)
        {
            final int x = cell.x();
            final int y = cell.y();
            bad += isFitting(map.get(x - 1, y), cell.value(), false) ? 0 : 1;
            bad += isFitting(cell.value(), map.get(x + 1, y), false) ? 0 : 1;
            bad += isFitting(cell.value(), map.get(x, y + 1), true) ? 0 : 1;
        }
        return bad;
    }

    /**
     * Two values that touch.
     * 
     * @param first The first one.
     * @param second The one at its right or over it.
     * @param above {@code true} if it is over it.
     */
    private record Join(int first, int second, boolean above)
    {
        // Nothing more
    }
}
