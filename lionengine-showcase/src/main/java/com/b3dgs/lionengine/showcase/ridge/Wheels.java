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

/**
 * How a cart rolls on the ground: it climbs and goes down the steps of {@value Tuning#STEP_TILES} tiles at most, stops
 * at a higher one, at the sides of the map and at another cart, and falls off a deeper edge.
 */
final class Wheels
{
    /** The ground stops the cart. */
    private static final double WALL = Double.POSITIVE_INFINITY;
    /** Nothing holds the cart. */
    private static final double EDGE = Double.NEGATIVE_INFINITY;

    /** The ground. */
    private final Ground ground;
    /** The carts. */
    private final Cart[] carts;

    /**
     * Creates the rules.
     *
     * @param ground The ground.
     * @param carts The carts; the array is shared with the caller.
     */
    Wheels(Ground ground, Cart[] carts)
    {
        super();

        this.ground = ground;
        this.carts = carts;
    }

    /**
     * Rolls a cart that stands on the ground.
     *
     * @param cart The cart.
     * @param direction {@code -1} to the left, {@code 1} to the right.
     * @param distance The distance, in meters, less than a tile.
     * @param stepSeconds The step, in seconds.
     * @return {@code true} if it rolls or falls off an edge, {@code false} if it is stopped.
     */
    boolean roll(Cart cart, int direction, double distance, double stepSeconds)
    {
        final double x = confine(cart.getX() + direction * distance);
        final double feet = cart.getFeet();
        final boolean stopped = Double.compare(x, cart.getX()) == 0 || isBlocked(cart, x);
        final double level = stopped ? WALL : findLevel(cart.getX(), x, feet);
        final boolean moved = level < WALL;
        if (!moved)
        {
            cart.slide(0.0);
        }
        else if (level > EDGE)
        {
            cart.roll(x, level);
        }
        else
        {
            cart.slide((x - cart.getX()) / stepSeconds);
        }
        return moved;
    }

    /**
     * Keeps the move of a cart in the map.
     *
     * @param x The horizontal center it goes to, in meters.
     * @return The nearest center that leaves its box in the map, in meters.
     */
    static double confine(double x)
    {
        return Math.clamp(x, Tuning.CART_WIDTH / 2.0, Tuning.WIDTH - Tuning.CART_WIDTH / 2.0);
    }

    /**
     * Returns a cart whose box overlaps the one of a cart.
     *
     * @param cart The cart.
     * @return The first one, {@code null} for none.
     */
    Cart findOverlap(Cart cart)
    {
        Cart found = null;
        for (int i = 0; i < carts.length && found == null; i++)
        {
            if (carts[i] != cart && isOver(cart, cart.getX(), carts[i]))
            {
                found = carts[i];
            }
        }
        return found;
    }

    /**
     * Tells whether another cart stops a cart: one it would enter.
     *
     * @param cart The cart.
     * @param x The horizontal center it goes to, in meters.
     * @return {@code true} if it may not go there.
     */
    private boolean isBlocked(Cart cart, double x)
    {
        boolean blocked = false;
        for (int i = 0; i < carts.length && !blocked; i++)
        {
            blocked = carts[i] != cart && isOver(cart, x, carts[i]) && !isOver(cart, cart.getX(), carts[i]);
        }
        return blocked;
    }

    /**
     * Tells whether the box of a cart, moved sideways, overlaps the one of another cart.
     *
     * @param cart The cart.
     * @param x Its horizontal center, in meters.
     * @param other The other cart.
     * @return {@code true} if the other one is on the field and overlapped.
     */
    private static boolean isOver(Cart cart, double x, Cart other)
    {
        return other.isAlive()
               && Math.abs(other.getX() - x) < Tuning.CART_WIDTH
               && Math.abs(other.getY() - cart.getY()) < Tuning.CART_HEIGHT;
    }

    /**
     * Finds the height of the wheels at the next place.
     *
     * @param fromX The horizontal center, in meters.
     * @param x The next horizontal center, in meters.
     * @param feet The height of the wheels, in meters.
     * @return The height, in meters, {@link #WALL} if the ground stops the cart, {@link #EDGE} if nothing holds it.
     */
    private double findLevel(double fromX, double x, double feet)
    {
        final double level;
        if (isFree(x, feet))
        {
            level = goDown(x, feet);
        }
        else
        {
            level = climb(fromX, x, feet);
        }
        return level;
    }

    /**
     * Finds the ground under the next place.
     *
     * @param x The next horizontal center, in meters.
     * @param feet The height of the wheels, in meters.
     * @return The height of the ground, in meters, {@link #EDGE} if it is deeper than a step.
     */
    private double goDown(double x, double feet)
    {
        int step = 0;
        while (step <= Tuning.STEP_TILES && isFree(x, feet - (step + 1) * Tuning.TILE))
        {
            step++;
        }
        return step > Tuning.STEP_TILES ? EDGE : feet - step * Tuning.TILE;
    }

    /**
     * Finds the top of the step before the next place.
     *
     * @param fromX The horizontal center, in meters.
     * @param x The next horizontal center, in meters.
     * @param feet The height of the wheels, in meters.
     * @return The height of the top, in meters, {@link #WALL} if it is higher than a step or without room over it.
     */
    private double climb(double fromX, double x, double feet)
    {
        double level = WALL;
        for (int step = 1; step <= Tuning.STEP_TILES && level >= WALL; step++)
        {
            final double top = feet + step * Tuning.TILE;
            if (isFree(x, top) && isFree(fromX, top))
            {
                level = top;
            }
        }
        return level;
    }

    /**
     * Tells whether a cart has room at a place.
     *
     * @param x The horizontal center, in meters.
     * @param feet The height of the wheels, in meters.
     * @return {@code true} without ground in its box.
     */
    private boolean isFree(double x, double feet)
    {
        return ground.isFree(x, feet, Tuning.CART_WIDTH, Tuning.CART_HEIGHT);
    }
}
