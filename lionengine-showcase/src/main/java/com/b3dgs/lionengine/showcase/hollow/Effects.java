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
 * The short animated effects of a fight, in a fixed pool so that the game allocates nothing: the trail of a swing and
 * the flames on who burns. The oldest effect is replaced when the pool is full. The blood of a blow, the bone shards
 * and the splinters of a barrel are particles ({@link Splashes}).
 *
 * @since 11.0.0
 */
public final class Effects
{
    /** The trail of a swing, turned toward its aim. */
    public static final int SLASH = 0;
    /** Flames on who burns. */
    public static final int BURN = 1;
    /** Size of the pool. */
    public static final int COUNT = 24;

    /** Duration of each type, in seconds: the length of its animation. */
    private static final double[] DURATIONS =
    {
        0.18, 0.28
    };

    /** Type of each effect. */
    private final int[] types = new int[COUNT];
    /** Horizontal position of each effect, in meters. */
    private final double[] xs = new double[COUNT];
    /** Vertical position of each effect, in meters. */
    private final double[] ys = new double[COUNT];
    /** Angle of each effect, in degrees counter-clockwise from the right. */
    private final double[] angles = new double[COUNT];
    /** Age of each effect, in seconds. */
    private final double[] ages = new double[COUNT];
    /** {@code true} for each effect shown. */
    private final boolean[] active = new boolean[COUNT];
    /** Next effect replaced. */
    private int next;

    /**
     * Creates the pool, empty.
     */
    public Effects()
    {
        super();
    }

    /**
     * Removes every effect.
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
     * Shows an effect.
     *
     * @param type Its type.
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @param angle Its angle, in degrees counter-clockwise from the right.
     */
    void add(int type, double x, double y, double angle)
    {
        types[next] = type;
        xs[next] = x;
        ys[next] = y;
        angles[next] = angle;
        ages[next] = 0.0;
        active[next] = true;
        next = (next + 1) % COUNT;
    }

    /**
     * Advances the effects.
     *
     * @param seconds The step, in seconds.
     */
    void update(double seconds)
    {
        for (int i = 0; i < COUNT; i++)
        {
            if (active[i])
            {
                ages[i] += seconds;
                active[i] = ages[i] < DURATIONS[types[i]];
            }
        }
    }

    /**
     * Tells whether an effect is shown.
     *
     * @param index The index in the pool.
     * @return {@code true} if shown.
     */
    public boolean isActive(int index)
    {
        return active[index];
    }

    /**
     * Returns the type of an effect.
     *
     * @param index The index in the pool.
     * @return The type.
     */
    public int getType(int index)
    {
        return types[index];
    }

    /**
     * Returns the horizontal position of an effect.
     *
     * @param index The index in the pool.
     * @return The position, in meters.
     */
    public double getX(int index)
    {
        return xs[index];
    }

    /**
     * Returns the vertical position of an effect.
     *
     * @param index The index in the pool.
     * @return The position, in meters.
     */
    public double getY(int index)
    {
        return ys[index];
    }

    /**
     * Returns the angle of an effect.
     *
     * @param index The index in the pool.
     * @return The angle, in degrees counter-clockwise from the right.
     */
    public double getAngle(int index)
    {
        return angles[index];
    }

    /**
     * Returns the age of an effect.
     *
     * @param index The index in the pool.
     * @return The age, in seconds.
     */
    public double getAge(int index)
    {
        return ages[index];
    }
}
