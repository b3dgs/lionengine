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
 * Reads the ground around a cart: how far one of the computer may drive on each side, where the ground is higher, and
 * whether it stands in a pit, in a hollow or at a wall.
 */
final class Scout
{
    /** No place. */
    static final double NOWHERE = Double.NaN;
    /** Columns under a cart that stands between two sides of tiles. */
    private static final int CART_COLUMNS = 5;

    /** The field. */
    private final Field field;
    /** The highest place a drive goes through. */
    private double bestX;
    /** The height of this place, in meters. */
    private double bestLevel;

    /**
     * Creates the scout.
     *
     * @param field The field.
     */
    Scout(Field field)
    {
        super();

        this.field = field;
    }

    /**
     * Finds the highest place a cart may drive to with its fuel, higher than its own.
     *
     * @param cart The cart.
     * @return The horizontal place, in meters, {@link #NOWHERE} without a higher one.
     */
    double findHigher(Cart cart)
    {
        bestX = NOWHERE;
        bestLevel = cart.getFeet() + Tuning.CLIMB_LEAST;
        drive(cart, -1, cart.getFuel());
        drive(cart, 1, cart.getFuel());
        return bestX;
    }

    /**
     * Finds the nearest supply crate on the ground a cart may drive to with its fuel.
     *
     * @param cart The cart.
     * @return The horizontal place, in meters, {@link #NOWHERE} without any.
     */
    double findCrate(Cart cart)
    {
        final Crates crates = field.getCrates();
        double found = NOWHERE;
        double nearest = cart.getFuel();
        for (int i = 0; i < crates.getCount(); i++)
        {
            final Crate crate = crates.get(i);
            final double side = crate.getX() - cart.getX();
            final double distance = Math.abs(side);
            if (distance <= nearest && !crate.isFalling())
            {
                final double level = drive(cart, side < 0.0 ? -1 : 1, distance);
                if (Math.abs(level + Tuning.CRATE_SIDE / 2.0 - crate.getY()) < Tuning.CRATE_SIDE)
                {
                    found = crate.getX();
                    nearest = distance;
                }
            }
        }
        return found;
    }

    /**
     * Tells whether a cart stands in a pit: the ground is much higher on both sides, within the drive of a turn.
     *
     * @param cart The cart.
     * @return {@code true} in a pit.
     */
    boolean isPit(Cart cart)
    {
        return isWall(cart, -1, Tuning.FUEL, Tuning.PIT_DEPTH) && isWall(cart, 1, Tuning.FUEL, Tuning.PIT_DEPTH);
    }

    /**
     * Tells whether a cart is easy to wall in: it stands in a hollow, lower than the ground near it on both sides, or
     * at a wall on one side.
     *
     * @param cart The cart.
     * @return {@code true} if a heap of soil shuts it in.
     */
    boolean isLow(Cart cart)
    {
        final boolean hollow = isWall(cart, -1, Tuning.HOLLOW_REACH, Tuning.HOLLOW_DEPTH)
                               && isWall(cart, 1, Tuning.HOLLOW_REACH, Tuning.HOLLOW_DEPTH);
        return hollow
               || isWall(cart, -1, Tuning.CART_WIDTH, Tuning.PIT_DEPTH)
               || isWall(cart, 1, Tuning.CART_WIDTH, Tuning.PIT_DEPTH);
    }

    /**
     * Tells whether the ground is much higher on a side of a cart.
     *
     * @param cart The cart.
     * @param side {@code -1} for the left, {@code 1} for the right.
     * @param reach How far it is looked for from the middle of the cart, in meters.
     * @param height The height over the cart, in meters.
     * @return {@code true} with a higher column within the reach.
     */
    private boolean isWall(Cart cart, int side, double reach, double height)
    {
        boolean wall = false;
        for (double distance = 0.0; distance <= reach && !wall; distance += Tuning.TILE)
        {
            final double floor = field.getSite().ground().getFloor(cart.getX() + side * distance, Tuning.HEIGHT);
            wall = floor >= cart.getFeet() + height;
        }
        return wall;
    }

    /**
     * Follows the drive of a cart up to a wall, a deep edge, the water or another cart, and keeps the highest place it
     * goes through.
     *
     * @param cart The cart.
     * @param side {@code -1} to the left, {@code 1} to the right.
     * @param distance The longest drive, in meters.
     * @return The height of the ground at the end of the whole drive, in meters, {@link #NOWHERE} if it stops before.
     */
    private double drive(Cart cart, int side, double distance)
    {
        double level = cart.getFeet();
        double done = 0.0;
        while (done < distance && !Double.isNaN(level))
        {
            done = Math.min(distance, done + Tuning.TILE);
            final double x = Wheels.confine(cart.getX() + side * done);
            level = advance(cart, x, level);
            if (level > bestLevel)
            {
                bestLevel = level;
                bestX = x;
            }
        }
        return level;
    }

    /**
     * Returns the height of a cart after a small move.
     *
     * @param cart The cart.
     * @param x Where it goes, horizontal center, in meters.
     * @param level The height before, in meters.
     * @return The height after, in meters, {@link #NOWHERE} if it may not or should not go there.
     */
    private double advance(Cart cart, double x, double level)
    {
        final double step = Tuning.STEP_TILES * Tuning.TILE;
        double floor = 0.0;
        for (int i = 0; i < CART_COLUMNS; i++)
        {
            final double part = (double) i / (CART_COLUMNS - 1) - 1.0 / 2.0;
            final double side = part * (Tuning.CART_WIDTH - Tuning.TILE / 2.0);
            floor = Math.max(floor, field.getSite().ground().getFloor(x + side, level + step));
        }
        final boolean stopped = floor > level + step || floor < level - Tuning.DROP_MOST;
        final boolean wet = floor <= field.getSite().water().getTarget();
        return stopped || wet || isTaken(cart, x, floor) ? NOWHERE : floor;
    }

    /**
     * Tells whether another cart is at a place.
     *
     * @param cart The cart that goes there.
     * @param x The horizontal place, in meters.
     * @param level The height of the ground, in meters.
     * @return {@code true} if it is stopped by the other one.
     */
    private boolean isTaken(Cart cart, double x, double level)
    {
        boolean taken = false;
        for (final Cart other : field.getCarts().getAll())
        {
            taken |= other != cart
                     && other.isAlive()
                     && Math.abs(other.getX() - x) < Tuning.CART_WIDTH
                     && Math.abs(other.getFeet() - level) < Tuning.CART_HEIGHT;
        }
        return taken;
    }
}
