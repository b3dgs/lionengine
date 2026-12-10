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
package com.b3dgs.lionengine.examples.tutorial.platformer;

import java.util.List;

import com.b3dgs.lionengine.tilemap.TiledObject;

/**
 * The coins of the level and the counter of those taken.
 *
 * <p>
 * Each coin is an object of type {@value #TYPE} of the object layer of the Tiled level, a rectangle of one tile. A
 * coin is taken once, when the box of the fox overlaps it ({@link #collect(double, double, double, double)}): it then
 * disappears and the counter grows. The coins are no objects of the world: a fixed list and one flag per coin are all
 * the game needs, and they keep the rules testable without a world.
 * </p>
 *
 * @since 11.0.0
 */
public final class Coins
{
    /** The type of the coin objects in the Tiled level. */
    public static final String TYPE = "coin";

    /** The area of each coin. */
    private final Area[] areas;
    /** {@code true} for each coin taken. */
    private final boolean[] taken;
    /** The coins taken. */
    private int count;

    /**
     * Creates the coins from the objects of the level.
     *
     * @param objects The coin objects of the level, in their order.
     */
    public Coins(List<TiledObject> objects)
    {
        super();

        areas = new Area[objects.size()];
        for (int i = 0; i < areas.length; i++)
        {
            areas[i] = Area.of(objects.get(i));
        }
        taken = new boolean[areas.length];
    }

    // #region coins-collect
    /**
     * Takes the coins that a box overlaps, each one once, and counts them.
     *
     * @param left The left edge of the box, in meters.
     * @param bottom The bottom edge of the box, in meters, Y up.
     * @param width The width of the box, in meters.
     * @param height The height of the box, in meters.
     * @return The coins taken by this call, {@code 0} if none.
     */
    public int collect(double left, double bottom, double width, double height)
    {
        int collected = 0;
        for (int i = 0; i < areas.length; i++)
        {
            if (!taken[i] && areas[i].overlaps(left, bottom, width, height))
            {
                taken[i] = true;
                collected++;
            }
        }
        count += collected;
        return collected;
    }
    // #endregion coins-collect

    /**
     * Returns the number of coins of the level.
     *
     * @return The number of coins, taken or not.
     */
    public int size()
    {
        return areas.length;
    }

    /**
     * Returns the area of a coin.
     *
     * @param index The coin, from {@code 0} to {@link #size()} excluded.
     * @return The area of the coin.
     */
    public Area get(int index)
    {
        return areas[index];
    }

    /**
     * Tells whether a coin is taken.
     *
     * @param index The coin, from {@code 0} to {@link #size()} excluded.
     * @return {@code true} once taken.
     */
    public boolean isTaken(int index)
    {
        return taken[index];
    }

    /**
     * Returns the number of coins taken.
     *
     * @return The coins taken since the start.
     */
    public int getCount()
    {
        return count;
    }
}
