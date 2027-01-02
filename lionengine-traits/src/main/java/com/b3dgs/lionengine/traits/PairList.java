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

package com.b3dgs.lionengine.traits;

import java.util.Arrays;

/**
 * A growable list of object ID pairs, sorted in place, for {@link CollisionSystem} (ADR-0082).
 *
 * <p>
 * Each pair is {@code (a, b)} with {@code a < b}, both zero or positive. {@link #sort(PairList)} orders the pairs by
 * {@code a}, then by {@code b}: a few of them by heapsort in place, {@code O(n log n)}, {@value #CROWD} or more by a
 * stable radix sort through the arrays of another list, {@code O(n)}, which reads only the bits that differ between the
 * IDs. Both give the same order, on every platform. The arrays double when an addition needs more, never shrink, and a
 * sort allocates only while the arrays of the other list are shorter.
 * </p>
 */
final class PairList
{
    /** Number of pairs from which the radix sort is used. */
    static final int CROWD = 512;
    /** Bits of a digit of the radix sort: one pass holds the indices of 2,048 objects. */
    private static final int DIGIT_BITS = 11;
    /** Values of a digit. */
    private static final int DIGITS = 1 << DIGIT_BITS;
    /** Mask of a digit. */
    private static final int DIGIT_MASK = DIGITS - 1;
    /** No position. */
    private static final int[] NO_STARTS = {};

    /** First IDs, per pair. */
    private long[] first;
    /** Second IDs, per pair. */
    private long[] second;
    /** Number of pairs. */
    private int count;
    /** Position of the next pair of each digit, of the list a radix sort goes through; empty until the first one. */
    private int[] starts = NO_STARTS;

    /**
     * Creates an empty list.
     *
     * @param capacity The pairs held without growing, positive.
     */
    PairList(int capacity)
    {
        first = new long[capacity];
        second = new long[capacity];
    }

    /**
     * Removes every pair, keeping the capacity.
     */
    void clear()
    {
        count = 0;
    }

    /**
     * Adds a pair at the end.
     *
     * @param a The lower ID.
     * @param b The higher ID.
     */
    void add(long a, long b)
    {
        if (count == first.length)
        {
            first = Arrays.copyOf(first, count * 2);
            second = Arrays.copyOf(second, count * 2);
        }
        first[count] = a;
        second[count] = b;
        count++;
    }

    /**
     * Returns the number of pairs.
     *
     * @return The pairs.
     */
    int getCount()
    {
        return count;
    }

    /**
     * Returns the lower ID of a pair.
     *
     * @param pair The pair, in [0, {@link #getCount()}).
     * @return The lower ID.
     */
    long getFirst(int pair)
    {
        return first[pair];
    }

    /**
     * Returns the higher ID of a pair.
     *
     * @param pair The pair, in [0, {@link #getCount()}).
     * @return The higher ID.
     */
    long getSecond(int pair)
    {
        return second[pair];
    }

    /**
     * Compares a pair of this list with a pair of another list.
     *
     * @param pair The pair of this list.
     * @param other The other list.
     * @param otherPair The pair of the other list.
     * @return A negative number, zero or a positive number when the pair is before, equal to or after the other one.
     */
    int compare(int pair, PairList other, int otherPair)
    {
        final int result = Long.compare(first[pair], other.first[otherPair]);
        if (result != 0)
        {
            return result;
        }
        return Long.compare(second[pair], other.second[otherPair]);
    }

    /**
     * Sorts the pairs by their lower ID, then by their higher ID.
     *
     * @param spare Another list, whose arrays may be exchanged with those of this one; its pairs are lost.
     */
    void sort(PairList spare)
    {
        if (count < CROWD)
        {
            sortHeap();
        }
        else
        {
            spare.reserve(first.length);
            sortDigits(spare, false);
            sortDigits(spare, true);
        }
    }

    /**
     * Prepares the arrays for a radix sort that goes through this list.
     *
     * @param capacity The pairs to hold.
     */
    private void reserve(int capacity)
    {
        count = 0;
        if (first.length < capacity)
        {
            first = new long[capacity];
            second = new long[capacity];
        }
        if (starts.length == 0)
        {
            starts = new int[DIGITS];
        }
    }

    /**
     * Sorts the pairs by one of their IDs, keeping the order of those where it is the same: one pass per digit that
     * differs, from the lowest.
     *
     * @param spare The list to go through, reserved.
     * @param lower {@code true} to sort by the lower ID, {@code false} by the higher one.
     */
    private void sortDigits(PairList spare, boolean lower)
    {
        final long[] keys = lower ? first : second;
        final long reference = keys[0];
        long different = 0L;
        for (int i = 1; i < count; i++)
        {
            different |= keys[i] ^ reference;
        }
        while (different != 0L)
        {
            final int shift = Long.numberOfTrailingZeros(different);
            sortDigit(spare, lower, shift);
            different = different >>> shift >>> DIGIT_BITS << DIGIT_BITS << shift;
        }
    }

    /**
     * Sorts the pairs by one digit of one of their IDs, keeping the order of those where it is the same, into the
     * arrays of another list, then takes these arrays in exchange.
     *
     * @param spare The list to go through, reserved.
     * @param lower {@code true} for a digit of the lower ID, {@code false} of the higher one.
     * @param shift The lowest bit of the digit.
     */
    private void sortDigit(PairList spare, boolean lower, int shift)
    {
        final long[] fromFirst = first;
        final long[] fromSecond = second;
        final long[] toFirst = spare.first;
        final long[] toSecond = spare.second;
        final long[] keys = lower ? fromFirst : fromSecond;
        final int[] next = spare.starts;
        final int length = count;
        Arrays.fill(next, 0);
        for (int i = 0; i < length; i++)
        {
            next[(int) (keys[i] >>> shift) & DIGIT_MASK]++;
        }
        int start = 0;
        for (int digit = 0; digit < DIGITS; digit++)
        {
            final int size = next[digit];
            next[digit] = start;
            start += size;
        }
        for (int i = 0; i < length; i++)
        {
            final int digit = (int) (keys[i] >>> shift) & DIGIT_MASK;
            final int position = next[digit];
            next[digit] = position + 1;
            toFirst[position] = fromFirst[i];
            toSecond[position] = fromSecond[i];
        }
        first = toFirst;
        second = toSecond;
        spare.first = fromFirst;
        spare.second = fromSecond;
    }

    /**
     * Sorts the pairs by heapsort, in place.
     */
    private void sortHeap()
    {
        for (int root = count / 2 - 1; root >= 0; root--)
        {
            sift(root, count);
        }
        for (int end = count - 1; end > 0; end--)
        {
            swap(0, end);
            sift(0, end);
        }
    }

    /**
     * Moves a pair down the heap to its place.
     *
     * @param root The pair moved.
     * @param end The size of the heap.
     */
    private void sift(int root, int end)
    {
        int parent = root;
        int child = 2 * parent + 1;
        while (child < end)
        {
            if (child + 1 < end && compare(child, this, child + 1) < 0)
            {
                child++;
            }
            if (compare(parent, this, child) >= 0)
            {
                break;
            }
            swap(parent, child);
            parent = child;
            child = 2 * parent + 1;
        }
    }

    /**
     * Swaps two pairs.
     *
     * @param i The first pair.
     * @param j The second pair.
     */
    private void swap(int i, int j)
    {
        final long a = first[i];
        final long b = second[i];
        first[i] = first[j];
        second[i] = second[j];
        first[j] = a;
        second[j] = b;
    }
}
