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
package com.b3dgs.lionengine.ui;

/**
 * The repeat of a held direction: one move on the step where it is first held, then one at the repeat delay and one
 * at each repeat interval after it while it stays held, counted in the seconds given to the updates (REQ-UI-002,
 * ADR-0198 decision 5, ADR-0201).
 *
 * <p>
 * The last direction pressed is the active one: a direction first held in a step replaces it (of several first held in
 * the same step, the first in the order of {@link Direction}). Releasing the active direction stops the repeat, even
 * while another one stays held, until a new press. A step that reaches several repeat instants makes one move per
 * instant, so that the number of moves depends on the time held only, not on how the steps divide it. An instant is
 * reached within {@value #EPSILON} seconds, so that a sum of steps rounded just below it counts. Allocates nothing.
 * </p>
 */
final class DirectionRepeat
{
    /** Tolerance of an instant reached, in seconds. */
    static final double EPSILON = 1.0E-9;

    /** The directions, by ordinal. */
    private static final Direction[] DIRECTIONS = Direction.values();

    /** The held state of each direction at the last step, by ordinal. */
    private final boolean[] held = new boolean[DIRECTIONS.length];
    /** The delay before the first repeat, in seconds. */
    private double delay;
    /** The interval between two repeats, in seconds. */
    private double interval;
    /** The active direction, {@code null} for none. */
    private Direction active;
    /** The seconds the active direction has been held since its press. */
    private double heldSeconds;
    /** The number of repeats made since the press of the active direction. */
    private long repeats;
    /** {@code true} if the active direction was pressed in the last step read. */
    private boolean pressedStep;

    /**
     * Creates the repeat, with no direction active.
     *
     * @param delay The delay before the first repeat, in seconds (finite, positive).
     * @param interval The interval between two repeats, in seconds (finite, positive).
     */
    DirectionRepeat(double delay, double interval)
    {
        super();

        this.delay = delay;
        this.interval = interval;
    }

    /**
     * Sets the delay and the interval; the repeat of the active direction goes on with them.
     *
     * @param delay The delay before the first repeat, in seconds (finite, positive).
     * @param interval The interval between two repeats, in seconds (finite, positive).
     */
    void setTimes(double delay, double interval)
    {
        this.delay = delay;
        this.interval = interval;
        repeats = 0L;
        if (active != null)
        {
            repeats = countInstants();
        }
    }

    /**
     * Returns the delay before the first repeat.
     *
     * @return The delay, in seconds.
     */
    double getDelay()
    {
        return delay;
    }

    /**
     * Returns the interval between two repeats.
     *
     * @return The interval, in seconds.
     */
    double getInterval()
    {
        return interval;
    }

    /**
     * Reads the directions held in a step and returns the moves of the active direction in that step.
     *
     * @param input The input of the step.
     * @param seconds The duration of the step, in seconds (finite, at least {@code 0}).
     * @return The number of moves of {@link #getActive()} in this step, {@code 0} for none.
     */
    int update(UiInput input, double seconds)
    {
        Direction pressed = null;
        for (int i = 0; i < DIRECTIONS.length; i++)
        {
            final boolean down = input.isHeld(DIRECTIONS[i]);
            if (down && !held[i] && pressed == null)
            {
                pressed = DIRECTIONS[i];
            }
            held[i] = down;
        }
        int moves = 0;
        pressedStep = pressed != null;
        if (pressed != null)
        {
            active = pressed;
            heldSeconds = 0.0;
            repeats = 0L;
            moves = 1;
        }
        else if (active != null && held[active.ordinal()])
        {
            heldSeconds += seconds;
            final long instants = countInstants();
            moves = (int) Math.min(instants - repeats, Integer.MAX_VALUE);
            repeats = instants;
        }
        else
        {
            active = null;
        }
        return moves;
    }

    /**
     * Returns the active direction.
     *
     * @return The last direction pressed while it stays held, {@code null} for none.
     */
    Direction getActive()
    {
        return active;
    }

    /**
     * Tells whether the active direction was pressed in the last step read: its first move is the move of the press,
     * the others are repeats.
     *
     * @return {@code true} if the active direction was first held in the last step read.
     */
    boolean isPressed()
    {
        return pressedStep;
    }

    /**
     * Returns the number of repeat instants reached by the time held.
     *
     * @return The instants at the delay and at each interval after it, reached within {@value #EPSILON} seconds.
     */
    private long countInstants()
    {
        final double after = heldSeconds + EPSILON - delay;
        long count = 0L;
        if (after >= 0.0)
        {
            count = (long) Math.floor(after / interval) + 1L;
        }
        return count;
    }
}
