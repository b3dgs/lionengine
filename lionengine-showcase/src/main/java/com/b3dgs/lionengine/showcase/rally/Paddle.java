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
 * A paddle, in court coordinates ({@link Tuning}): fixed along the court, it moves across it within the side walls.
 */
final class Paddle
{
    /** Lowest center position across the court. */
    private static final double MIN_Y = Tuning.PADDLE_HALF_LENGTH;
    /** Highest center position across the court. */
    private static final double MAX_Y = Tuning.WIDTH - Tuning.PADDLE_HALF_LENGTH;
    /** Half of the court width, where a paddle starts. */
    private static final double CENTER = Tuning.WIDTH / 2.0;
    /** Distance across the court from the paddle center to the edge that still returns the ball. */
    private static final double REACH = Tuning.PADDLE_HALF_LENGTH + Tuning.BALL_RADIUS;

    /** Position of the paddle center along the court. */
    private final double x;
    /** Position of the paddle face along the court: the side facing the court. */
    private final double face;
    /** Position of the center across the court. */
    private double y = CENTER;
    /** Position across the court at the previous step. */
    private double previousY = CENTER;
    /** Velocity of the last step, across the court. */
    private double velocity;

    /**
     * Creates a paddle at the center of its goal line.
     *
     * @param x The position of its center along the court.
     * @param direction {@code 1} if it faces player 2 (the paddle of player 1), {@code -1} otherwise.
     */
    Paddle(double x, int direction)
    {
        this.x = x;
        face = x + direction * Tuning.PADDLE_HALF_THICKNESS;
    }

    /**
     * Brings the paddle back to the center, at rest.
     */
    void center()
    {
        y = CENTER;
        previousY = CENTER;
        velocity = 0.0;
    }

    /**
     * Moves the paddle toward a target, at a limited speed, for one step.
     *
     * @param target The target position of its center across the court.
     * @param maxSpeed The highest speed, in court units per second.
     * @param seconds The step duration, in seconds.
     */
    void steer(double target, double maxSpeed, double seconds)
    {
        final double reach = maxSpeed * seconds;
        moveTo(y + Math.max(-reach, Math.min(reach, target - y)), seconds);
    }

    /**
     * Moves the paddle at a speed for one step.
     *
     * @param speed The speed across the court, in court units per second, signed.
     * @param seconds The step duration, in seconds.
     */
    void push(double speed, double seconds)
    {
        moveTo(y + speed * seconds, seconds);
    }

    /**
     * Keeps the paddle where it is for one step.
     */
    void stay()
    {
        previousY = y;
        velocity = 0.0;
    }

    /**
     * Moves the center to a position within the side walls and records the velocity of the step.
     *
     * @param target The new position across the court.
     * @param seconds The step duration, in seconds.
     */
    private void moveTo(double target, double seconds)
    {
        previousY = y;
        y = Math.max(MIN_Y, Math.min(MAX_Y, target));
        velocity = (y - previousY) / seconds;
    }

    /**
     * Tells where a ball at a position across the court touches the paddle face.
     *
     * @param ballY The position of the ball center across the court.
     * @return From {@code -1} (edge toward a smaller {@code y}) to {@code 1}, {@code 0} at the center; beyond this
     *         range when the ball misses the paddle.
     */
    double getOffset(double ballY)
    {
        return (ballY - y) / REACH;
    }

    /**
     * Returns the position of the center along the court.
     *
     * @return The position.
     */
    double getX()
    {
        return x;
    }

    /**
     * Returns the position of the face along the court.
     *
     * @return The position of the side facing the court.
     */
    double getFace()
    {
        return face;
    }

    /**
     * Returns the position of the center across the court.
     *
     * @return The position at the last step.
     */
    double getY()
    {
        return y;
    }

    /**
     * Returns the position of the center across the court between the last two steps.
     *
     * @param alpha The interpolation factor, {@code 0} for the previous step, {@code 1} for the last one.
     * @return The position.
     */
    double getY(double alpha)
    {
        return previousY + (y - previousY) * alpha;
    }

    /**
     * Returns the velocity of the last step.
     *
     * @return The velocity across the court, in court units per second.
     */
    double getVelocity()
    {
        return velocity;
    }
}
