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
package com.b3dgs.lionengine.showcase.fell;

/**
 * Where a soldier is and how it moves: its walk and its strides, its hop, and the push of a blow. It stays in the
 * arena; keeping two bodies apart is the work of {@link Melee}.
 */
final class Body
{
    /** Farthest place from the middle. */
    private static final double LIMIT = Tuning.ARENA_HALF - Tuning.BODY_HALF;

    /** Place along the ground. */
    private double x;
    /** Place before the last step. */
    private double previousX;
    /** Height of the feet. */
    private double height;
    /** Height before the last step. */
    private double previousHeight;
    /** Vertical speed, while in the air. */
    private double rise;
    /** Speed along the ground, while in the air. */
    private double drift;
    /** Speed of a push, that the ground slows down. */
    private double push;
    /** Part of the stride done, in {@code [0, 1)}. */
    private double stride;
    /** {@code true} in the air. */
    private boolean airborne;

    /**
     * Creates a body in the middle of the arena.
     */
    Body()
    {
        super();
    }

    /**
     * Puts the body on the ground, still.
     *
     * @param place The place, in meters.
     */
    void reset(double place)
    {
        x = place;
        previousX = place;
        height = 0.0;
        previousHeight = 0.0;
        rise = 0.0;
        drift = 0.0;
        push = 0.0;
        stride = 0.0;
        airborne = false;
    }

    /**
     * Keeps where the body is before a step moves it.
     */
    void keep()
    {
        previousX = x;
        previousHeight = height;
    }

    /**
     * Walks on the ground.
     *
     * @param speed The speed, in meters per second, negative to the left.
     * @param facing The direction faced: a stride goes back when the body walks backward.
     * @param step The step, in seconds.
     * @return {@code true} if a foot met the ground.
     */
    boolean walk(double speed, int facing, double step)
    {
        final double before = x;
        shift(speed * step);
        final double done = stride + (x - before) * facing / Tuning.STRIDE;
        final boolean first = stride < 1.0 / 2.0;
        stride = done - Math.floor(done);
        final boolean firstNow = stride < 1.0 / 2.0;
        return first != firstNow;
    }

    /**
     * Leaves the ground.
     *
     * @param speed The vertical speed, in meters per second.
     * @param along The speed along the ground, kept until the landing, negative to the left.
     */
    void hop(double speed, double along)
    {
        airborne = true;
        rise = speed;
        drift = along;
    }

    /**
     * Pushes the body; it stops by itself after a distance. A push in the air ends the drift of a hop.
     *
     * @param distance The distance, in meters, negative to the left.
     */
    void push(double distance)
    {
        final double speed = Math.sqrt(2.0 * Tuning.PUSH_DRAG * Math.abs(distance));
        push = distance < 0.0 ? -speed : speed;
        drift = 0.0;
    }

    /**
     * Moves the body by its push and through the air.
     *
     * @param step The step, in seconds.
     * @return The strength of a landing in {@code (0, 1]}, or {@code 0} without a landing.
     */
    double fly(double step)
    {
        if (Math.abs(push) > 0.0)
        {
            final double left = Math.max(0.0, Math.abs(push) - Tuning.PUSH_DRAG * step);
            final double after = push < 0.0 ? -left : left;
            shift((push + after) / 2.0 * step);
            push = after;
        }
        double landing = 0.0;
        if (airborne)
        {
            shift(drift * step);
            final double after = rise - Tuning.GRAVITY * step;
            height += (rise + after) / 2.0 * step;
            rise = after;
            if (height <= 0.0)
            {
                height = 0.0;
                airborne = false;
                landing = Math.min(1.0, -rise / Tuning.LANDING_SPEED);
            }
        }
        return landing;
    }

    /**
     * Moves the body along the ground, within the arena.
     *
     * @param distance The distance, in meters, negative to the left.
     */
    void shift(double distance)
    {
        x = Math.clamp(x + distance, -LIMIT, LIMIT);
    }

    /**
     * Returns the place along the ground.
     *
     * @return The place, in meters.
     */
    double getX()
    {
        return x;
    }

    /**
     * Returns the place before the last step.
     *
     * @return The place, in meters.
     */
    double getPreviousX()
    {
        return previousX;
    }

    /**
     * Returns the height of the feet.
     *
     * @return The height, in meters.
     */
    double getHeight()
    {
        return height;
    }

    /**
     * Returns the height of the feet before the last step.
     *
     * @return The height, in meters.
     */
    double getPreviousHeight()
    {
        return previousHeight;
    }

    /**
     * Returns the part of the stride done.
     *
     * @return The part, in {@code [0, 1)}.
     */
    double getStride()
    {
        return stride;
    }

    /**
     * Tells whether the body is in the air.
     *
     * @return {@code true} between a hop and its landing.
     */
    boolean isAirborne()
    {
        return airborne;
    }
}
