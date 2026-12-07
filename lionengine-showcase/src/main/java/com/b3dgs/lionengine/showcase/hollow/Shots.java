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
 * The arrows and the bolts in flight: a fixed pool, the oldest replaced when it is full, so a shot allocates nothing.
 * Each flies straight on the ground plane until it meets something or its range ends; the fight moves them.
 */
final class Shots
{
    /** Size of the pool. */
    static final int COUNT = 16;

    /** Horizontal position of each shot, in meters. */
    private final double[] xs = new double[COUNT];
    /** Vertical position of each shot, in meters. */
    private final double[] ys = new double[COUNT];
    /** Horizontal part of the direction of each shot, of length one. */
    private final double[] dxs = new double[COUNT];
    /** Vertical part of the direction of each shot, of length one. */
    private final double[] dys = new double[COUNT];
    /** Distance each shot can still fly, in meters. */
    private final double[] ranges = new double[COUNT];
    /** Damage of each shot. */
    private final int[] damages = new int[COUNT];
    /** {@code true} for each bolt, {@code false} for an arrow. */
    private final boolean[] bolts = new boolean[COUNT];
    /** {@code true} for each shot in flight. */
    private final boolean[] active = new boolean[COUNT];
    /** Next shot replaced. */
    private int next;

    /**
     * Creates an empty pool.
     */
    Shots()
    {
        super();
    }

    /**
     * Removes every shot.
     */
    void clear()
    {
        for (int i = 0; i < COUNT; i++)
        {
            active[i] = false;
        }
        next = 0;
    }

    /**
     * Lets a shot fly.
     *
     * @param x The horizontal position it leaves from, in meters.
     * @param y The vertical position it leaves from, in meters.
     * @param dx The horizontal part of its direction, of length one.
     * @param dy The vertical part of its direction, of length one.
     * @param damage Its damage.
     * @param bolt {@code true} for a bolt, {@code false} for an arrow.
     */
    void add(double x, double y, double dx, double dy, int damage, boolean bolt)
    {
        xs[next] = x;
        ys[next] = y;
        dxs[next] = dx;
        dys[next] = dy;
        ranges[next] = Tuning.SHOT_RANGE;
        damages[next] = damage;
        bolts[next] = bolt;
        active[next] = true;
        next = (next + 1) % COUNT;
    }

    /**
     * Moves a shot along its direction.
     *
     * @param index The shot.
     * @param distance The distance, in meters.
     */
    void advance(int index, double distance)
    {
        xs[index] += dxs[index] * distance;
        ys[index] += dys[index] * distance;
        ranges[index] -= distance;
        if (ranges[index] <= 0.0)
        {
            active[index] = false;
        }
    }

    /**
     * Ends a shot.
     *
     * @param index The shot.
     */
    void stop(int index)
    {
        active[index] = false;
    }

    /**
     * Tells whether a shot is in flight.
     *
     * @param index The shot.
     * @return {@code true} if it flies.
     */
    boolean isActive(int index)
    {
        return active[index];
    }

    /**
     * Returns the horizontal position of a shot.
     *
     * @param index The shot.
     * @return The position, in meters.
     */
    double getX(int index)
    {
        return xs[index];
    }

    /**
     * Returns the vertical position of a shot.
     *
     * @param index The shot.
     * @return The position, in meters.
     */
    double getY(int index)
    {
        return ys[index];
    }

    /**
     * Returns the horizontal part of the direction of a shot.
     *
     * @param index The shot.
     * @return The part, the direction being of length one.
     */
    double getDirectionX(int index)
    {
        return dxs[index];
    }

    /**
     * Returns the vertical part of the direction of a shot.
     *
     * @param index The shot.
     * @return The part, the direction being of length one.
     */
    double getDirectionY(int index)
    {
        return dys[index];
    }

    /**
     * Returns the distance a shot can still fly.
     *
     * @param index The shot.
     * @return The distance, in meters.
     */
    double getRange(int index)
    {
        return ranges[index];
    }

    /**
     * Returns the damage of a shot.
     *
     * @param index The shot.
     * @return The damage.
     */
    int getDamage(int index)
    {
        return damages[index];
    }

    /**
     * Tells whether a shot is a bolt.
     *
     * @param index The shot.
     * @return {@code true} for a bolt, {@code false} for an arrow.
     */
    boolean isBolt(int index)
    {
        return bolts[index];
    }
}
