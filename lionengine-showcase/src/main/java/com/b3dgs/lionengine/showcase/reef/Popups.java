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
package com.b3dgs.lionengine.showcase.reef;

import java.util.Arrays;

/**
 * The points won, shown for a while where they were won: a ring of {@value #COUNT} popups, the oldest replaced by a new
 * one. Positions in meters, times in seconds; allocates nothing.
 *
 * @since 11.0.0
 */
public final class Popups
{
    /** Number of popups. */
    public static final int COUNT = 4;

    /** Horizontal position of each popup. */
    private final double[] xs = new double[COUNT];
    /** Vertical position of each popup. */
    private final double[] ys = new double[COUNT];
    /** Time left of each popup, {@code 0} when hidden. */
    private final double[] times = new double[COUNT];
    /** Points of each popup. */
    private final int[] points = new int[COUNT];
    /** Next popup used. */
    private int next;

    /**
     * Creates the popups, all hidden.
     */
    Popups()
    {
        super();
    }

    /**
     * Shows points at a position for {@link Tuning#POPUP_TIME}.
     *
     * @param x The horizontal position.
     * @param y The vertical position.
     * @param value The points.
     */
    void add(double x, double y, int value)
    {
        xs[next] = x;
        ys[next] = y;
        points[next] = value;
        times[next] = Tuning.POPUP_TIME;
        next = (next + 1) % COUNT;
    }

    /**
     * Advances the time.
     *
     * @param stepSeconds The step.
     */
    void update(double stepSeconds)
    {
        for (int i = 0; i < COUNT; i++)
        {
            times[i] = Math.max(0.0, times[i] - stepSeconds);
        }
    }

    /**
     * Hides every popup.
     */
    void clear()
    {
        Arrays.fill(times, 0.0);
    }

    /**
     * Returns the time left of a popup.
     *
     * @param index The popup.
     * @return The time, {@code 0} if hidden.
     */
    public double getTime(int index)
    {
        return times[index];
    }

    /**
     * Returns the horizontal position of a popup.
     *
     * @param index The popup.
     * @return The position.
     */
    public double getX(int index)
    {
        return xs[index];
    }

    /**
     * Returns the vertical position of a popup.
     *
     * @param index The popup.
     * @return The position.
     */
    public double getY(int index)
    {
        return ys[index];
    }

    /**
     * Returns the points of a popup.
     *
     * @param index The popup.
     * @return The points.
     */
    public int getPoints(int index)
    {
        return points[index];
    }
}
