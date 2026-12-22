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
package com.b3dgs.lionengine.debug.drawing;

/**
 * The families of a {@link WorldDrawing}: which are drawn, and the color of each (ADR-0477). The families are the
 * lowest bits, in the order of their default colors.
 */
final class Families
{
    /** The bits of every family. */
    private final int all;
    /** The color of each family, by the rank of its bit, packed {@code 0xAARRGGBB}. */
    private final int[] colors;
    /** The bits of the families drawn. */
    private int mask;

    /**
     * Creates the families, all drawn.
     *
     * @param defaults The default color of each family, from the lowest bit, packed {@code 0xAARRGGBB}.
     */
    Families(int... defaults)
    {
        super();

        colors = defaults.clone();
        all = (1 << defaults.length) - 1;
        mask = all;
    }

    /**
     * Sets the families drawn.
     *
     * @param families The bits of the families.
     * @throws IllegalArgumentException If the mask has another bit.
     */
    void set(int families)
    {
        if ((families & ~all) != 0)
        {
            throw new IllegalArgumentException("Families are not a mask of the families of the drawing: " + families);
        }
        mask = families;
    }

    /**
     * Returns the families drawn.
     *
     * @return The bits of the families.
     */
    int get()
    {
        return mask;
    }

    /**
     * Tells whether a family is drawn.
     *
     * @param family The bit of the family.
     * @return {@code true} if it is.
     */
    boolean has(int family)
    {
        return (mask & family) != 0;
    }

    /**
     * Sets the color of a family.
     *
     * @param family The bit of the family.
     * @param argb The color, packed {@code 0xAARRGGBB}.
     * @throws IllegalArgumentException If it is not the bit of one family.
     */
    void setColor(int family, int argb)
    {
        colors[indexOf(family)] = argb;
    }

    /**
     * Returns the color of a family.
     *
     * @param family The bit of the family.
     * @return The color, packed {@code 0xAARRGGBB}.
     * @throws IllegalArgumentException If it is not the bit of one family.
     */
    int getColor(int family)
    {
        return colors[indexOf(family)];
    }

    /**
     * Returns the rank of a family.
     *
     * @param family The bit of the family.
     * @return The rank of the bit.
     * @throws IllegalArgumentException If it is not the bit of one family.
     */
    private int indexOf(int family)
    {
        if (Integer.bitCount(family) != 1 || (family & all) == 0)
        {
            throw new IllegalArgumentException("Not the bit of one family of the drawing: " + family);
        }
        return Integer.numberOfTrailingZeros(family);
    }
}
