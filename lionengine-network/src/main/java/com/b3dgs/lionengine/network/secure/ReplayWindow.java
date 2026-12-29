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
package com.b3dgs.lionengine.network.secure;

/**
 * Remembers the numbers of the datagrams received, so that a copy sent again by someone who listens is refused. A
 * datagram late by {@value #SIZE} numbers or more is refused too.
 */
final class ReplayWindow
{
    /** Numbers remembered. */
    static final int SIZE = 1024;

    /**
     * Returns the word of a number.
     *
     * @param number The number.
     * @return The index of the word.
     */
    private static int word(long number)
    {
        return (int) (number % SIZE) / Long.SIZE;
    }

    /**
     * Returns the bit of a number in its word.
     *
     * @param number The number.
     * @return The bit.
     */
    private static long bit(long number)
    {
        return 1L << (number % Long.SIZE);
    }

    /** One bit per number, by its remainder. */
    private final long[] seen = new long[SIZE / Long.SIZE];
    /** The highest number received. */
    private long highest = -1L;

    /**
     * Creates a window where nothing was received.
     */
    ReplayWindow()
    {
        super();
    }

    /**
     * Checks a number, before its datagram is decrypted.
     *
     * @param number The number.
     * @return {@code true} if never accepted, and not too old to tell.
     */
    boolean isNew(long number)
    {
        final boolean fresh;
        if (number < 0L || number <= highest - SIZE)
        {
            fresh = false;
        }
        else
        {
            fresh = number > highest || (seen[word(number)] & bit(number)) == 0L;
        }
        return fresh;
    }

    /**
     * Remembers a number, once its datagram is known to be authentic.
     *
     * @param number The number, {@link #isNew(long) new}.
     */
    void accept(long number)
    {
        if (number > highest)
        {
            final long first = Math.max(highest + 1L, number - SIZE + 1L);
            for (long skipped = first; skipped < number; skipped++)
            {
                seen[word(skipped)] &= ~bit(skipped);
            }
            highest = number;
        }
        seen[word(number)] |= bit(number);
    }
}
