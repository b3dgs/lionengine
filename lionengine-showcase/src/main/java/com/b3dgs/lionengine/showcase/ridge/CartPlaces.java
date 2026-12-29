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
package com.b3dgs.lionengine.showcase.ridge;

import com.b3dgs.lionengine.RandomSource;

/**
 * Chooses where the carts start: one place in each part of the map, near a point drawn from the seed, on dry and nearly
 * flat ground, away from the shores and far enough from the others.
 */
final class CartPlaces
{
    /** Largest change of a place from the middle of its part, in meters. */
    private static final double SHIFT = 1.0;
    /** Columns under a cart. */
    private static final int CART_COLUMNS = 4;
    /** Least distance from a cart to a shore, in columns. */
    private static final int SHORE_COLUMNS = 8;

    /**
     * Finds the places of the carts, from the left to the right.
     *
     * @param ground The ground.
     * @param random The random source.
     * @param places The horizontal center of each cart, in meters, filled: a side of a tile, so that the cart stands on
     *            four columns.
     */
    static void find(Ground ground, RandomSource random, double[] places)
    {
        for (int i = 0; i < places.length; i++)
        {
            final double middle = Tuning.WIDTH * (i * 2 + 1) / (places.length * 2);
            final int wanted = (int) Math.round((middle + random.nextDouble(-SHIFT, SHIFT)) / Tuning.TILE);
            places[i] = search(ground, wanted, places, i) * Tuning.TILE;
        }
    }

    /**
     * Returns the height of the ground under a cart.
     *
     * @param ground The ground.
     * @param x The horizontal center of the cart, in meters, on a side of a tile.
     * @return The height of its highest column, in meters.
     */
    static double getFeet(Ground ground, double x)
    {
        final int first = (int) Math.round(x / Tuning.TILE) - CART_COLUMNS / 2;
        double feet = 0.0;
        for (int i = 0; i < CART_COLUMNS; i++)
        {
            feet = Math.max(feet, ground.getSurface(first + i));
        }
        return feet;
    }

    /**
     * Searches the nearest good place around a column.
     *
     * @param ground The ground.
     * @param wanted The column wanted.
     * @param places The places found so far.
     * @param count Their number.
     * @return The column on whose left side the cart stands, the one wanted when no place is good.
     */
    private static int search(Ground ground, int wanted, double[] places, int count)
    {
        int offset = 0;
        int found = -1;
        while (found < 0 && offset < Tuning.COLUMNS)
        {
            if (isGood(ground, wanted + offset, places, count))
            {
                found = wanted + offset;
            }
            else if (isGood(ground, wanted - offset, places, count))
            {
                found = wanted - offset;
            }
            offset++;
        }
        return found < 0 ? wanted : found;
    }

    /**
     * Tells whether a cart may start at a column.
     *
     * @param ground The ground.
     * @param column The column on whose left side the cart stands.
     * @param places The places found so far.
     * @param count Their number.
     * @return {@code true} in the map, on dry and nearly flat ground, away from the shores and the other places.
     */
    private static boolean isGood(Ground ground, int column, double[] places, int count)
    {
        boolean good = column >= CART_COLUMNS && column <= Tuning.COLUMNS - CART_COLUMNS;
        for (int i = 0; i < count && good; i++)
        {
            good = Math.abs(places[i] - column * Tuning.TILE) >= Tuning.CART_GAP;
        }
        return good && isFlat(ground, column) && isInland(ground, column);
    }

    /**
     * Tells whether a column is away from the shores.
     *
     * @param ground The ground.
     * @param column The column on whose left side the cart stands.
     * @return {@code true} when every column of the map around it is dry.
     */
    private static boolean isInland(Ground ground, int column)
    {
        final int first = Math.max(0, column - SHORE_COLUMNS);
        final int last = Math.min(Tuning.COLUMNS, column + SHORE_COLUMNS);
        boolean inland = true;
        for (int i = first; i < last && inland; i++)
        {
            inland = ground.getSurface(i) >= Tuning.WATER_REST + Tuning.DRY_HEIGHT;
        }
        return inland;
    }

    /**
     * Tells whether the ground under a cart is dry and nearly flat.
     *
     * @param ground The ground.
     * @param column The column on whose left side the cart stands.
     * @return {@code true} when every column under it is dry and none is higher than another by more than a step.
     */
    private static boolean isFlat(Ground ground, int column)
    {
        double lowest = Tuning.HEIGHT;
        double highest = 0.0;
        for (int i = 0; i < CART_COLUMNS; i++)
        {
            final double surface = ground.getSurface(column - CART_COLUMNS / 2 + i);
            lowest = Math.min(lowest, surface);
            highest = Math.max(highest, surface);
        }
        return lowest >= Tuning.WATER_REST + Tuning.DRY_HEIGHT
               && highest - lowest <= Tuning.STEP_TILES * Tuning.TILE;
    }

    /**
     * Private constructor.
     */
    private CartPlaces()
    {
        throw new UnsupportedOperationException();
    }
}
