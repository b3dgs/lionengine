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

import com.b3dgs.lionengine.RandomSource;

/**
 * The problem of a {@link TileFill}: the cells to fill, their neighbors, their candidates and the pairs seen, over the
 * values seen in the learning, numbered from {@code 0} in increasing order of value (ADR-0434).
 *
 * <p>
 * A set of values is a bit set of {@link #getWords()} {@code long} words, the value {@code i} the bit
 * {@code i % 64} of the word {@code i / 64}. The cells are numbered in the order of the visit: rows from the bottom,
 * each from the left. The directions are {@link #LEFT}, {@link #RIGHT}, {@link #DOWN} and {@link #UP}; a neighbor is
 * another cell to fill, {@link #OUTSIDE} the map (it constrains nothing), or {@link #FIXED}, a cell not filled whose
 * value constrains the cell ({@link #getFixed(int, int)}).
 * </p>
 */
final class TileFillProblem
{
    /** The left neighbor. */
    static final int LEFT = 0;
    /** The right neighbor. */
    static final int RIGHT = 1;
    /** The lower neighbor. */
    static final int DOWN = 2;
    /** The upper neighbor. */
    static final int UP = 3;
    /** The number of directions. */
    static final int DIRECTIONS = 4;
    /** A neighbor outside the map. */
    static final int OUTSIDE = -1;
    /** A neighbor not filled, of a fixed value. */
    static final int FIXED = -2;
    /** The value of a fixed neighbor never seen in the learning. */
    static final int UNSEEN = -1;

    /** The opposite of each direction. */
    private static final int[] OPPOSITE =
    {
        RIGHT, LEFT, UP, DOWN
    };
    /** The bits of the index of a value in its word. */
    private static final int WORD_SHIFT = 6;
    /** The mask of the index of a value in its word. */
    private static final int WORD_MASK = Long.SIZE - 1;

    /**
     * Returns the opposite of a direction.
     *
     * @param direction The direction.
     * @return The opposite direction.
     */
    static int opposite(int direction)
    {
        return OPPOSITE[direction];
    }

    /**
     * Returns the word of a value in a set.
     *
     * @param value The value.
     * @return The index of its word.
     */
    static int word(int value)
    {
        return value >>> WORD_SHIFT;
    }

    /**
     * Returns the bit of a value in its word.
     *
     * @param value The value.
     * @return The bit.
     */
    static long bit(int value)
    {
        return 1L << (value & WORD_MASK);
    }

    /** The number of cells to fill. */
    private final int count;
    /** The number of values seen. */
    private final int size;
    /** The number of words of a set of values. */
    private final int words;
    /** The neighbor of each cell in each direction, by {@code cell * DIRECTIONS + direction}. */
    private final int[] neighbors;
    /** The value of each fixed neighbor, by {@code cell * DIRECTIONS + direction}. */
    private final int[] fixedValues;
    /** The candidates of the class of each cell, by {@code cell * words}. */
    private final long[] classes;
    /** The values allowed beside each value in each direction, by {@code value * words} in each direction. */
    private final long[][] allowed;
    /** The number of cells holding each value in the learning. */
    private final long[] weights;
    /** The seeded random source of the draws. */
    private final RandomSource random;

    /**
     * Creates a problem without neighbors, candidates nor pairs.
     *
     * @param count The number of cells to fill.
     * @param weights The number of cells holding each value seen, in the learning, owned by the problem.
     * @param seed The seed of the draws.
     */
    TileFillProblem(int count, long[] weights, long seed)
    {
        super();

        this.count = count;
        this.weights = weights;
        size = weights.length;
        words = Math.max(1, (size + WORD_MASK) >>> WORD_SHIFT);
        neighbors = new int[count * DIRECTIONS];
        fixedValues = new int[count * DIRECTIONS];
        classes = new long[count * words];
        allowed = new long[DIRECTIONS][size * words];
        random = new RandomSource(seed);
    }

    /**
     * Returns the number of cells to fill.
     *
     * @return The number of cells.
     */
    int getCount()
    {
        return count;
    }

    /**
     * Returns the number of words of a set of values.
     *
     * @return The number of words.
     */
    int getWords()
    {
        return words;
    }

    /**
     * Sets the neighbor of a cell in a direction.
     *
     * @param cell The cell.
     * @param direction The direction.
     * @param neighbor The neighbor cell, {@link #OUTSIDE} or {@link #FIXED}.
     * @param value The value of a fixed neighbor, {@link #UNSEEN} if never seen; ignored otherwise.
     */
    void setNeighbor(int cell, int direction, int neighbor, int value)
    {
        neighbors[cell * DIRECTIONS + direction] = neighbor;
        fixedValues[cell * DIRECTIONS + direction] = value;
    }

    /**
     * Returns the neighbor of a cell in a direction.
     *
     * @param cell The cell.
     * @param direction The direction.
     * @return The neighbor cell, {@link #OUTSIDE} or {@link #FIXED}.
     */
    int getNeighbor(int cell, int direction)
    {
        return neighbors[cell * DIRECTIONS + direction];
    }

    /**
     * Returns the value of the fixed neighbor of a cell in a direction.
     *
     * @param cell The cell.
     * @param direction The direction, of a {@link #FIXED} neighbor.
     * @return The value, {@link #UNSEEN} if never seen.
     */
    int getFixed(int cell, int direction)
    {
        return fixedValues[cell * DIRECTIONS + direction];
    }

    /**
     * Adds a candidate of the class of a cell.
     *
     * @param cell The cell.
     * @param value The value.
     */
    void addCandidate(int cell, int value)
    {
        classes[cell * words + word(value)] |= bit(value);
    }

    /**
     * Records a pair seen: {@code second} beside {@code first} in a direction, so {@code first} beside {@code second}
     * in the opposite direction.
     *
     * @param direction The direction from the first value to the second.
     * @param first The first value.
     * @param second The second value.
     */
    void addPair(int direction, int first, int second)
    {
        allowed[direction][first * words + word(second)] |= bit(second);
        allowed[opposite(direction)][second * words + word(first)] |= bit(first);
    }

    /**
     * Tells whether a pair was seen.
     *
     * @param direction The direction from the first value to the second.
     * @param first The first value.
     * @param second The second value, {@link #UNSEEN} for a value never seen.
     * @return {@code true} if the second value was seen beside the first in the direction.
     */
    boolean isSeen(int direction, int first, int second)
    {
        return second != UNSEEN && (allowed[direction][first * words + word(second)] & bit(second)) != 0L;
    }

    /**
     * Writes the candidates of a cell before any choice: the values of its class seen beside each fixed neighbor.
     *
     * @param cell The cell.
     * @param set The sets, receiving the candidates.
     * @param offset The index of the first word of the cell in the sets.
     */
    void writeInitial(int cell, long[] set, int offset)
    {
        writeClass(cell, set, offset);
        for (int direction = 0; direction < DIRECTIONS; direction++)
        {
            if (getNeighbor(cell, direction) == FIXED)
            {
                final int value = getFixed(cell, direction);
                if (value == UNSEEN)
                {
                    clear(set, offset);
                }
                else
                {
                    and(set, offset, opposite(direction), value);
                }
            }
        }
    }

    /**
     * Writes the values of the class of a cell seen in the learning.
     *
     * @param cell The cell.
     * @param set The sets, receiving the values.
     * @param offset The index of the first word of the set.
     */
    void writeClass(int cell, long[] set, int offset)
    {
        System.arraycopy(classes, cell * words, set, offset, words);
    }

    /**
     * Keeps in a set the values allowed beside a value in a direction.
     *
     * @param set The sets.
     * @param offset The index of the first word of the set.
     * @param direction The direction from the value to the set.
     * @param value The value.
     */
    void and(long[] set, int offset, int direction, int value)
    {
        final long[] beside = allowed[direction];
        final int start = value * words;
        for (int i = 0; i < words; i++)
        {
            set[offset + i] &= beside[start + i];
        }
    }

    /**
     * Adds to a set the values allowed beside a value in a direction.
     *
     * @param set The set, of {@link #getWords()} words from {@code 0}.
     * @param direction The direction from the value to the set.
     * @param value The value.
     */
    void or(long[] set, int direction, int value)
    {
        final long[] beside = allowed[direction];
        final int start = value * words;
        for (int i = 0; i < words; i++)
        {
            set[i] |= beside[start + i];
        }
    }

    /**
     * Empties a set.
     *
     * @param set The sets.
     * @param offset The index of the first word of the set.
     */
    void clear(long[] set, int offset)
    {
        for (int i = 0; i < words; i++)
        {
            set[offset + i] = 0L;
        }
    }

    /**
     * Returns the number of values of a set.
     *
     * @param set The sets.
     * @param offset The index of the first word of the set.
     * @return The number of values.
     */
    int count(long[] set, int offset)
    {
        int total = 0;
        for (int i = 0; i < words; i++)
        {
            total += Long.bitCount(set[offset + i]);
        }
        return total;
    }

    /**
     * Returns the next value of a set from a value.
     *
     * @param set The sets.
     * @param offset The index of the first word of the set.
     * @param from The first value looked at.
     * @return The first value of the set at or after {@code from}, {@code -1} if none.
     */
    int next(long[] set, int offset, int from)
    {
        int result = -1;
        int i = word(from);
        long rest = i < words ? set[offset + i] & -bit(from) : 0L;
        while (result < 0 && i < words)
        {
            if (rest == 0L)
            {
                i++;
                rest = i < words ? set[offset + i] : 0L;
            }
            else
            {
                result = (i << WORD_SHIFT) + Long.numberOfTrailingZeros(rest);
            }
        }
        return result;
    }

    /**
     * Draws a value of a set that is not empty, each with a weight of its count in the learning, by the seeded random
     * source.
     *
     * @param set The sets.
     * @param offset The index of the first word of the set.
     * @return The value drawn.
     */
    int draw(long[] set, int offset)
    {
        long total = 0L;
        for (int value = next(set, offset, 0); value >= 0; value = next(set, offset, value + 1))
        {
            total += weights[value];
        }
        long pick = Math.floorMod(random.nextLong(), total);
        int value = next(set, offset, 0);
        while (value >= 0 && pick >= weights[value])
        {
            pick -= weights[value];
            value = next(set, offset, value + 1);
        }
        return value;
    }

    /**
     * Returns the weight of a value, its count in the learning.
     *
     * @param value The value.
     * @return The weight, at least {@code 1}.
     */
    long getWeight(int value)
    {
        return weights[value];
    }

    /**
     * Draws an index in {@code [0, bound)} by the seeded random source.
     *
     * @param bound The bound, positive.
     * @return The index.
     */
    int nextInt(int bound)
    {
        return random.nextInt(bound);
    }
}
