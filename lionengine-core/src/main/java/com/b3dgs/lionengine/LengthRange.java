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
package com.b3dgs.lionengine;

/**
 * Immutable length bounds of a text, in characters (Unicode code points), held by a parameter declaration.
 */
final class LengthRange
{
    /** The range without bound. */
    static final LengthRange ANY = new LengthRange(0, Integer.MAX_VALUE);

    /** The minimum length. */
    private final int min;
    /** The maximum length, {@link Integer#MAX_VALUE} if none. */
    private final int max;

    /**
     * Creates the range.
     *
     * @param min The minimum length.
     * @param max The maximum length.
     */
    LengthRange(int min, int max)
    {
        this.min = min;
        this.max = max;
    }

    /**
     * Gets the minimum length.
     *
     * @return The minimum length.
     */
    int getMin()
    {
        return min;
    }

    /**
     * Gets the maximum length.
     *
     * @return The maximum length, {@link Integer#MAX_VALUE} if none.
     */
    int getMax()
    {
        return max;
    }

    /**
     * Gets this range with another minimum.
     *
     * @param length The new minimum length.
     * @return The new range.
     */
    LengthRange withMin(int length)
    {
        return new LengthRange(length, max);
    }

    /**
     * Gets this range with another maximum.
     *
     * @param length The new maximum length.
     * @return The new range.
     */
    LengthRange withMax(int length)
    {
        return new LengthRange(min, length);
    }
}
