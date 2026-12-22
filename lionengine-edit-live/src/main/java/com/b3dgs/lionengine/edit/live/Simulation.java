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
package com.b3dgs.lionengine.edit.live;

/**
 * Whether the world of the game steps at a step of the loop: paused, one step, slowed or running (ADR-0335 decision 1,
 * ADR-0349).
 *
 * <p>
 * The loop keeps running its fixed steps; the game asks {@link #beginStep()} once per step. Paused: never; after
 * {@link #step()}: once, then paused again; slowed by 2 or 4: every second or fourth step; otherwise always. Runtime
 * thread only; no allocation.
 * </p>
 */
final class Simulation
{
    /** Slowdown of a running world: every step. */
    static final int NORMAL = 1;
    /** Slowdown of half the speed. */
    static final int HALF = 2;
    /** Slowdown of a quarter of the speed. */
    static final int QUARTER = 4;

    /**
     * Tells whether a value is a slowdown: the one check of what the game, the interface and a session set.
     *
     * @param value The value.
     * @return {@code true} for {@link #NORMAL}, {@link #HALF} and {@link #QUARTER}.
     */
    static boolean isSlowdown(int value)
    {
        return value == NORMAL || value == HALF || value == QUARTER;
    }

    /** {@code true} while paused. */
    private boolean paused;
    /** {@code true} when one step is requested. */
    private boolean stepRequested;
    /** Steps of the loop per step of the world. */
    private int slowdown = NORMAL;
    /** Steps of the loop since the last step of the world. */
    private int counter;

    /**
     * Creates a running simulation.
     */
    Simulation()
    {
        super();
    }

    /**
     * Pauses the world; a step requested is cancelled.
     */
    void pause()
    {
        paused = true;
        stepRequested = false;
    }

    /**
     * Resumes the world at its slowdown, counting from this step.
     */
    void resume()
    {
        paused = false;
        stepRequested = false;
        counter = 0;
    }

    /**
     * Pauses the world if it runs and requests one step of it.
     */
    void step()
    {
        paused = true;
        stepRequested = true;
    }

    /**
     * Tells whether the world is paused.
     *
     * @return {@code true} while paused, a requested step included.
     */
    boolean isPaused()
    {
        return paused;
    }

    /**
     * Sets the slowdown, counting from this step.
     *
     * @param value {@link #NORMAL}, {@link #HALF} or {@link #QUARTER}.
     * @throws IllegalArgumentException If the value is another one.
     */
    void setSlowdown(int value)
    {
        if (!isSlowdown(value))
        {
            throw new IllegalArgumentException("Slowdown must be 1, 2 or 4: " + value);
        }
        slowdown = value;
        counter = 0;
    }

    /**
     * Returns the slowdown.
     *
     * @return The steps of the loop per step of the world.
     */
    int getSlowdown()
    {
        return slowdown;
    }

    /**
     * Begins a step of the loop: tells whether the world steps in it, uses up a requested step and counts the step for
     * the slowdown. Called once per step.
     *
     * @return {@code true} if the game steps its world now.
     */
    boolean beginStep()
    {
        final boolean steps;
        if (paused)
        {
            steps = stepRequested;
            stepRequested = false;
        }
        else
        {
            counter++;
            steps = counter >= slowdown;
            if (steps)
            {
                counter = 0;
            }
        }
        return steps;
    }
}
