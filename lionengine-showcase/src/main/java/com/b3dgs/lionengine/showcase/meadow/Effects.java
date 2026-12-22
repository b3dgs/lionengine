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
package com.b3dgs.lionengine.showcase.meadow;

import java.util.Arrays;

/**
 * The short effects of the stage, drawn only: a coin rising out of a block, the points of a stomp, the mark of a hit
 * and the splash on the water. A fixed pool, so the game allocates nothing while it plays; the oldest effect is
 * replaced when the pool is full.
 *
 * @since 11.0.0
 */
public final class Effects
{
    /** A coin rising out of a block. */
    public static final int COIN = 0;
    /** Points rising over a stomp. */
    public static final int POINTS = 1;
    /** The mark of a hit. */
    static final int MARK = 2;
    /** A splash where something enters the water. */
    public static final int SPLASH = 3;
    /** Size of the pool. */
    public static final int COUNT = 16;
    /** Duration of each type. */
    private static final double[] DURATIONS =
    {
        Tuning.POP_TIME, Tuning.POINTS_TIME, Tuning.MARK_TIME, Tuning.SPLASH_TIME
    };

    /** Type of each effect. */
    private final int[] types = new int[COUNT];
    /** Horizontal position of each effect, in meters. */
    private final double[] xs = new double[COUNT];
    /** Vertical position of each effect, in meters. */
    private final double[] ys = new double[COUNT];
    /** Time left of each effect, in seconds, {@code 0} if free. */
    private final double[] times = new double[COUNT];
    /** Value of each effect: the points. */
    private final int[] values = new int[COUNT];
    /** Next effect replaced. */
    private int next;

    /**
     * Creates the pool, empty.
     */
    Effects()
    {
        super();
    }

    /**
     * Starts an effect.
     *
     * @param type The type: {@link #COIN}, {@link #POINTS}, {@link #MARK} or {@link #SPLASH}.
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @param value The points, for {@link #POINTS}.
     */
    void add(int type, double x, double y, int value)
    {
        types[next] = type;
        xs[next] = x;
        ys[next] = y;
        values[next] = value;
        times[next] = DURATIONS[type];
        next = (next + 1) % COUNT;
    }

    /**
     * Counts the effects down.
     *
     * @param seconds The time of the step, in seconds.
     */
    void update(double seconds)
    {
        for (int i = 0; i < COUNT; i++)
        {
            times[i] = Math.max(0.0, times[i] - seconds);
        }
    }

    /**
     * Removes every effect.
     */
    public void clear()
    {
        Arrays.fill(times, 0.0);
    }

    /**
     * Returns the progress of an effect.
     *
     * @param index The effect.
     * @return From {@code 0} at its start to {@code 1} at its end; {@code 1} for a free one.
     */
    public double getProgress(int index)
    {
        return 1.0 - times[index] / DURATIONS[types[index]];
    }

    /**
     * Tells whether an effect is playing.
     *
     * @param index The effect.
     * @return {@code true} while playing.
     */
    public boolean isActive(int index)
    {
        return times[index] > 0.0;
    }

    /**
     * Returns the type of an effect.
     *
     * @param index The effect.
     * @return The type.
     */
    public int getType(int index)
    {
        return types[index];
    }

    /**
     * Returns the horizontal position of an effect.
     *
     * @param index The effect.
     * @return The position, in meters.
     */
    public double getX(int index)
    {
        return xs[index];
    }

    /**
     * Returns the vertical position of an effect.
     *
     * @param index The effect.
     * @return The position, in meters.
     */
    public double getY(int index)
    {
        return ys[index];
    }

    /**
     * Returns the points of an effect.
     *
     * @param index The effect.
     * @return The points.
     */
    public int getValue(int index)
    {
        return values[index];
    }
}
