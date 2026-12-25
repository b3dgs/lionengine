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
package com.b3dgs.lionengine.showcase.fell.app;

import java.util.function.DoubleConsumer;

import com.b3dgs.lionengine.Easing;

/**
 * The slow motion of a blow that cuts a limb or a head, and of the last blow of a match: the time drops at once, holds,
 * then eases back to its speed (ADR-0515).
 *
 * <p>
 * It sets the time scale of the loop, so that everything a step moves slows together, each step staying the same: a
 * match has the same steps with it or without it. Its own length is counted in the real time given to the frames, which
 * the scale does not stretch. Runtime thread only; allocates nothing.
 * </p>
 */
final class SlowMotion
{
    /** Time scale of the slow motion. */
    static final double SCALE = 0.25;
    /** Real time the time stays slow for a cut, in seconds. */
    static final double CUT_HOLD = 0.65;
    /** Real time the time stays slow for the last blow of a match, in seconds. */
    static final double LAST_HOLD = 1.25;
    /** Real time the time takes to come back to its speed, in seconds. */
    static final double RETURN = 0.35;

    /** The loop, which takes the time scale. */
    private final DoubleConsumer loop;
    /** Real time left, in seconds, {@code 0} at the normal speed. */
    private double left;
    /** The time scale. */
    private double scale = 1.0;

    /**
     * Creates the slow motion, the time at its speed.
     *
     * @param loop Takes the time scale.
     */
    SlowMotion(DoubleConsumer loop)
    {
        super();

        this.loop = loop;
    }

    /**
     * Slows the time down for a cut, again from the start if it is slow already.
     */
    void cut()
    {
        start(CUT_HOLD);
    }

    /**
     * Slows the time down for the last blow of a match, longer than for a cut.
     */
    void finish()
    {
        start(LAST_HOLD);
    }

    /**
     * Slows the time down.
     *
     * @param hold The real time it stays slow, in seconds.
     */
    private void start(double hold)
    {
        left = hold + RETURN;
        apply(SCALE);
    }

    /**
     * Brings the time back to its speed at once; nothing if it is at its speed.
     */
    void end()
    {
        if (isActive())
        {
            left = 0.0;
            apply(1.0);
        }
    }

    /**
     * Lets the real time of a frame pass.
     *
     * @param seconds The real time since the frame before, in seconds.
     */
    void pass(double seconds)
    {
        if (isActive())
        {
            left = Math.max(0.0, left - seconds);
            if (left < RETURN)
            {
                apply(1.0 - (1.0 - SCALE) * Easing.SMOOTHSTEP.apply(left / RETURN));
            }
        }
    }

    /**
     * Gives a time scale to the loop.
     *
     * @param value The time scale.
     */
    private void apply(double value)
    {
        scale = value;
        loop.accept(value);
    }

    /**
     * Tells whether the time is slow, or comes back to its speed.
     *
     * @return {@code true} until it is at its speed.
     */
    boolean isActive()
    {
        return left > 0.0;
    }

    /**
     * Returns the time scale.
     *
     * @return The scale, {@code 1} at the normal speed.
     */
    double getScale()
    {
        return scale;
    }
}
