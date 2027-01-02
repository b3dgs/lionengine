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
package com.b3dgs.lionengine.showcase.demos.app;

/**
 * A direction held that moves a choice at once, then again after a while.
 */
final class Repeater
{
    /** Push of a stick that counts, in {@code ]0, 1]}. */
    private static final double THRESHOLD = 0.5;
    /** Time held before the second move, in seconds. */
    private static final double DELAY = 0.4;
    /** Time between the next moves, in seconds. */
    private static final double PERIOD = 0.12;

    /** The direction held, 0 for none. */
    private int held;
    /** The time before the next move, in seconds. */
    private double left;

    /**
     * Creates a direction that is not held.
     */
    Repeater()
    {
        super();
    }

    /**
     * Reads the direction.
     *
     * @param axis The axis, in {@code [-1, 1]}.
     * @param seconds The duration of the step, in seconds.
     * @return The move: -1, 0 or 1.
     */
    int poll(double axis, double seconds)
    {
        int direction = 0;
        if (Math.abs(axis) >= THRESHOLD)
        {
            direction = axis > 0.0 ? 1 : -1;
        }
        int move = 0;
        left -= seconds;
        if (direction != held)
        {
            move = direction;
            left = DELAY;
        }
        else if (left <= 0.0)
        {
            move = direction;
            left = PERIOD;
        }
        held = direction;
        return move;
    }
}
