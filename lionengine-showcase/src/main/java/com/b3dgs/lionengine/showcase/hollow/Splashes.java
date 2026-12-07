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
package com.b3dgs.lionengine.showcase.hollow;

/**
 * The places where something was struck during the last step, told by the rules to the drawing: blood where a blow
 * lands, bone shards where it strikes a skeleton and splinters where a barrel breaks. The rules stay free of any
 * image; {@link Gore} throws the particles of each splash. A fixed list, emptied at the start of each step, so that
 * nothing is allocated.
 */
final class Splashes
{
    /** Blood. */
    static final int BLOOD = 0;
    /** Bone shards. */
    static final int BONES = 1;
    /** Splinters of a broken barrel. */
    static final int WOOD = 2;
    /** Kinds of splashes. */
    static final int KINDS = 3;
    /** Most splashes told in one step: the ones above are dropped. */
    static final int COUNT = 16;

    /** Kind of each splash. */
    private final int[] types = new int[COUNT];
    /** Horizontal place of each splash, in meters. */
    private final double[] xs = new double[COUNT];
    /** Vertical place of each splash, in meters. */
    private final double[] ys = new double[COUNT];
    /** Splashes of the step. */
    private int count;

    /**
     * Creates the list, empty.
     */
    Splashes()
    {
        super();
    }

    /**
     * Removes every splash.
     */
    void clear()
    {
        count = 0;
    }

    /**
     * Tells a splash.
     *
     * @param type Its kind: {@link #BLOOD}, {@link #BONES} or {@link #WOOD}.
     * @param x The horizontal place, in meters.
     * @param y The vertical place, in meters.
     */
    void add(int type, double x, double y)
    {
        if (count < COUNT)
        {
            types[count] = type;
            xs[count] = x;
            ys[count] = y;
            count++;
        }
    }

    /**
     * Returns the number of splashes of the step.
     *
     * @return The count, at most {@value #COUNT}.
     */
    int getCount()
    {
        return count;
    }

    /**
     * Returns the kind of a splash.
     *
     * @param index The splash.
     * @return The kind.
     */
    int getType(int index)
    {
        return types[index];
    }

    /**
     * Returns the horizontal place of a splash.
     *
     * @param index The splash.
     * @return The place, in meters.
     */
    double getX(int index)
    {
        return xs[index];
    }

    /**
     * Returns the vertical place of a splash.
     *
     * @param index The splash.
     * @return The place, in meters.
     */
    double getY(int index)
    {
        return ys[index];
    }
}
