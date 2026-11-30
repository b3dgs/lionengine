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
package com.b3dgs.lionengine.showcase.rally;

/**
 * What a human player asks of a paddle for one step: follow a target (the mouse), move at a speed (the keyboard), or
 * stay; and whether to serve. The match scene fills it from the input actions; the match applies it.
 */
final class PaddleInput
{
    /** {@code true} to follow {@link #target}. */
    private boolean aiming;
    /** Target of the paddle center across the court. */
    private double target;
    /** Speed across the court, when not aiming. */
    private double speed;
    /** {@code true} to serve. */
    private boolean serving;

    /**
     * Creates an input that keeps the paddle still.
     */
    PaddleInput()
    {
        super();
    }

    /**
     * Keeps the paddle still and does not serve, until set again.
     */
    void clear()
    {
        aiming = false;
        speed = 0.0;
        serving = false;
    }

    /**
     * Asks the paddle to follow a target.
     *
     * @param target The target of the paddle center across the court.
     */
    void aim(double target)
    {
        aiming = true;
        this.target = target;
    }

    /**
     * Asks the paddle to move at a speed.
     *
     * @param speed The speed across the court, in court units per second, signed.
     */
    void push(double speed)
    {
        aiming = false;
        this.speed = speed;
    }

    /**
     * Asks to serve.
     */
    void serve()
    {
        serving = true;
    }

    /**
     * Tells whether a serve is asked.
     *
     * @return {@code true} to serve.
     */
    boolean isServing()
    {
        return serving;
    }

    /**
     * Moves a paddle for one step.
     *
     * @param paddle The paddle.
     * @param seconds The step duration, in seconds.
     */
    void apply(Paddle paddle, double seconds)
    {
        if (aiming)
        {
            paddle.steer(target, Tuning.MOUSE_SPEED, seconds);
        }
        else if (Double.compare(speed, 0.0) != 0)
        {
            paddle.push(speed, seconds);
        }
        else
        {
            paddle.stay();
        }
    }
}
