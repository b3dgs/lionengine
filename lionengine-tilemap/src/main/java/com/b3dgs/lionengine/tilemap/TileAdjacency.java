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
package com.b3dgs.lionengine.tilemap;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * The pairs of neighbor values learnt from maps of one tileset, and their counts (REQ-MAP-024, ADR-0434).
 *
 * <p>
 * Learning a map ({@link #learn(TileMap)}) counts every value its cells hold, and every pair of neighbors: in a row,
 * the left value then the right value ({@link #HORIZONTAL}); in a column, the lower value then the upper value
 * ({@link #VERTICAL}). The values are those of {@link TileClasses} (a tile with its orientation, or
 * {@link TileClasses#EMPTY_VALUE}); a neighbor outside the map counts nothing. Learning is additive: a second map adds
 * its counts. The pairs are read back by direction in the order they were first seen ({@link #getPairs(int)},
 * {@link #getPairFirst(int, int)}, {@link #getPairSecond(int, int)}, {@link #getPairCount(int, int)}), for the
 * assistant of an editor, and by value ({@link #getCount(int, int, int)}). A count stops at
 * {@link Integer#MAX_VALUE}.
 * </p>
 *
 * <p>
 * An editor object: learning allocates. Owns nothing to close. Runtime thread, like the maps it reads; not
 * thread-safe.
 * </p>
 *
 * @since 11.0.0
 */
public final class TileAdjacency
{
    /** The direction of the pairs of a row: the left value, then the right value. */
    public static final int HORIZONTAL = 0;
    /** The direction of the pairs of a column: the lower value, then the upper value. */
    public static final int VERTICAL = 1;

    /** The initial capacity of the pairs of a direction. */
    private static final int CAPACITY = 16;
    /** The bits of the second value in a key. */
    private static final int SHIFT = Integer.SIZE;
    /** The mask of the second value in a key. */
    private static final long LOW = 0xFFFF_FFFFL;

    /**
     * Returns the key of a pair.
     *
     * @param first The first value, {@link TileClasses#EMPTY_VALUE} included.
     * @param second The second value, {@link TileClasses#EMPTY_VALUE} included.
     * @return The key.
     */
    private static long key(int first, int second)
    {
        return (long) (first + 1) << SHIFT | (second + 1) & LOW;
    }

    /** The classes of the tileset. */
    private final TileClasses classes;
    /** The number of cells holding each value, indexed by value plus {@code 1}. */
    private final int[] seen;
    /** The pairs of each direction. */
    private final Pairs[] pairs =
    {
        new Pairs(), new Pairs()
    };

    /**
     * Creates an adjacency without any pair, over the classes of a tileset.
     *
     * @param classes The classes of the tileset (never {@code null}).
     * @throws IllegalArgumentException If the classes are {@code null}.
     * @since 11.0.0
     */
    public TileAdjacency(TileClasses classes)
    {
        super();

        if (classes == null)
        {
            throw new IllegalArgumentException("Classes are null");
        }
        this.classes = classes;
        seen = new int[classes.getValueCount() + 1];
    }

    /**
     * Returns the classes of the tileset of the adjacency.
     *
     * @return The classes.
     * @since 11.0.0
     */
    public TileClasses getClasses()
    {
        return classes;
    }

    /**
     * Learns a map: counts the value of each of its cells and each pair of neighbors in its rows and its columns. The
     * map is read, never changed.
     *
     * @param map The map, of the tileset of the classes (the same id and number of tiles; never {@code null}).
     * @throws IllegalArgumentException If the map is {@code null} or of another tileset; nothing is counted.
     * @throws IllegalStateException If the map is closed; nothing is counted.
     * @since 11.0.0
     */
    public void learn(TileMap map)
    {
        classes.checkMap(map);
        final int width = map.getWidth();
        final int height = map.getHeight();
        final int[] cells = map.getCells();
        for (int ty = 0; ty < height; ty++)
        {
            for (int tx = 0; tx < width; tx++)
            {
                final int value = valueOf(cells[ty * width + tx]);
                seen[value + 1] = increment(seen[value + 1]);
                if (tx + 1 < width)
                {
                    pairs[HORIZONTAL].add(value, valueOf(cells[ty * width + tx + 1]));
                }
                if (ty + 1 < height)
                {
                    pairs[VERTICAL].add(value, valueOf(cells[(ty + 1) * width + tx]));
                }
            }
        }
    }

    /**
     * Returns the number of cells holding a value in the maps learnt.
     *
     * @param value The value, {@link TileClasses#EMPTY_VALUE} included.
     * @return The number of cells, {@code 0} if never seen.
     * @throws IllegalArgumentException If the value is not a value of the tileset.
     * @since 11.0.0
     */
    public int getSeen(int value)
    {
        return seen[checkValue(value) + 1];
    }

    /**
     * Returns the count of a pair of values.
     *
     * @param direction {@link #HORIZONTAL} (the left value, then the right value) or {@link #VERTICAL} (the lower
     *            value, then the upper value).
     * @param first The left or lower value, {@link TileClasses#EMPTY_VALUE} included.
     * @param second The right or upper value, {@link TileClasses#EMPTY_VALUE} included.
     * @return The number of times the pair was seen, {@code 0} if never.
     * @throws IllegalArgumentException If the direction is not one of the two, or a value is not a value of the
     *             tileset.
     * @since 11.0.0
     */
    public int getCount(int direction, int first, int second)
    {
        checkDirection(direction);
        checkValue(first);
        checkValue(second);
        return pairs[direction].getCount(key(first, second));
    }

    /**
     * Returns the number of different pairs seen in a direction.
     *
     * @param direction {@link #HORIZONTAL} or {@link #VERTICAL}.
     * @return The number of pairs.
     * @throws IllegalArgumentException If the direction is not one of the two.
     * @since 11.0.0
     */
    public int getPairs(int direction)
    {
        return pairs[checkDirection(direction)].size;
    }

    /**
     * Returns the first value of a pair, in the order the pairs were first seen.
     *
     * @param direction {@link #HORIZONTAL} or {@link #VERTICAL}.
     * @param index The index of the pair, in {@code [0, getPairs(direction))}.
     * @return The left or lower value.
     * @throws IllegalArgumentException If the direction is not one of the two.
     * @throws IndexOutOfBoundsException If the index is outside the pairs.
     * @since 11.0.0
     */
    public int getPairFirst(int direction, int index)
    {
        final int pair = checkPair(direction, index);
        return pairs[direction].firsts[pair];
    }

    /**
     * Returns the second value of a pair, in the order the pairs were first seen.
     *
     * @param direction {@link #HORIZONTAL} or {@link #VERTICAL}.
     * @param index The index of the pair, in {@code [0, getPairs(direction))}.
     * @return The right or upper value.
     * @throws IllegalArgumentException If the direction is not one of the two.
     * @throws IndexOutOfBoundsException If the index is outside the pairs.
     * @since 11.0.0
     */
    public int getPairSecond(int direction, int index)
    {
        final int pair = checkPair(direction, index);
        return pairs[direction].seconds[pair];
    }

    /**
     * Returns the count of a pair, in the order the pairs were first seen.
     *
     * @param direction {@link #HORIZONTAL} or {@link #VERTICAL}.
     * @param index The index of the pair, in {@code [0, getPairs(direction))}.
     * @return The number of times the pair was seen, at least {@code 1}.
     * @throws IllegalArgumentException If the direction is not one of the two.
     * @throws IndexOutOfBoundsException If the index is outside the pairs.
     * @since 11.0.0
     */
    public int getPairCount(int direction, int index)
    {
        final int pair = checkPair(direction, index);
        return pairs[direction].counts[pair];
    }

    /**
     * Checks a direction.
     *
     * @param direction The direction.
     * @return The direction.
     * @throws IllegalArgumentException If the direction is neither {@link #HORIZONTAL} nor {@link #VERTICAL}.
     */
    private static int checkDirection(int direction)
    {
        if (direction != HORIZONTAL && direction != VERTICAL)
        {
            throw new IllegalArgumentException("Direction neither horizontal nor vertical: " + direction);
        }
        return direction;
    }

    /**
     * Checks the index of a pair.
     *
     * @param direction The direction.
     * @param index The index.
     * @return The index.
     * @throws IllegalArgumentException If the direction is not one of the two.
     * @throws IndexOutOfBoundsException If the index is outside the pairs of the direction.
     */
    private int checkPair(int direction, int index)
    {
        checkDirection(direction);
        final int size = pairs[direction].size;
        if (index < 0 || index >= size)
        {
            throw new IndexOutOfBoundsException("Pair outside the pairs: " + index + " (pairs: " + size + ")");
        }
        return index;
    }

    /**
     * Checks a value.
     *
     * @param value The value.
     * @return The value.
     * @throws IllegalArgumentException If the value is not a value of the tileset.
     */
    private int checkValue(int value)
    {
        classes.classOf(value);
        return value;
    }

    /**
     * Returns the value of a cell of a map.
     *
     * @param cell The cell, as the map holds it.
     * @return The value.
     */
    static int valueOf(int cell)
    {
        final int value;
        if (cell == TileMap.EMPTY)
        {
            value = TileClasses.EMPTY_VALUE;
        }
        else
        {
            value = TileCells.tileOf(cell) * TileOrientation.COUNT + TileCells.orientationOf(cell);
        }
        return value;
    }

    /**
     * Adds one to a count, stopping at {@link Integer#MAX_VALUE}.
     *
     * @param count The count.
     * @return The count plus one, or {@link Integer#MAX_VALUE}.
     */
    static int increment(int count)
    {
        return count == Integer.MAX_VALUE ? count : count + 1;
    }

    /**
     * The pairs of one direction, in the order they were first seen.
     */
    private static final class Pairs
    {
        /** The index of each pair, by key. */
        private final Map<Long, Integer> indexes = new HashMap<>();
        /** The first value of each pair. */
        private int[] firsts = new int[CAPACITY];
        /** The second value of each pair. */
        private int[] seconds = new int[CAPACITY];
        /** The count of each pair. */
        private int[] counts = new int[CAPACITY];
        /** The number of pairs. */
        private int size;

        /**
         * Creates no pair.
         */
        Pairs()
        {
            super();
        }

        /**
         * Returns the count of a pair.
         *
         * @param key The key of the pair.
         * @return The count, {@code 0} if never seen.
         */
        int getCount(long key)
        {
            final Integer index = indexes.get(Long.valueOf(key));
            return index == null ? 0 : counts[index.intValue()];
        }

        /**
         * Counts a pair.
         *
         * @param first The first value.
         * @param second The second value.
         */
        void add(int first, int second)
        {
            final Long key = Long.valueOf(key(first, second));
            final Integer index = indexes.get(key);
            if (index == null)
            {
                if (size == firsts.length)
                {
                    firsts = Arrays.copyOf(firsts, size * 2);
                    seconds = Arrays.copyOf(seconds, size * 2);
                    counts = Arrays.copyOf(counts, size * 2);
                }
                firsts[size] = first;
                seconds[size] = second;
                counts[size] = 1;
                indexes.put(key, Integer.valueOf(size));
                size++;
            }
            else
            {
                final int i = index.intValue();
                counts[i] = increment(counts[i]);
            }
        }
    }
}
