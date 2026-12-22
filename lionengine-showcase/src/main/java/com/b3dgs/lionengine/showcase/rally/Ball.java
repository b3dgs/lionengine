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
 * The ball, in court coordinates ({@link Tuning}): its position at the last two steps, for the interpolated drawing,
 * and its velocity.
 *
 * <p>
 * A return sends it back at an angle that grows from the center of the paddle to its edge, and the steeper the angle,
 * the more speed it gains ({@link #bounce(int, double, double)}).
 * </p>
 *
 * @since 11.0.0
 */
public final class Ball
{
    /** Lowest center position across the court. */
    static final double MIN_Y = Tuning.BALL_RADIUS;
    /** Highest center position across the court. */
    private static final double MAX_Y = Tuning.WIDTH - Tuning.BALL_RADIUS;

    /** Position along the court. */
    private double x;
    /** Position across the court. */
    private double y;
    /** Position along the court at the previous step. */
    private double previousX;
    /** Position across the court at the previous step. */
    private double previousY;
    /** Velocity along the court. */
    private double vx;
    /** Velocity across the court. */
    private double vy;
    /** Speed, the length of the velocity. */
    private double speed;

    /**
     * Creates a ball at rest at the origin.
     */
    Ball()
    {
        super();
    }

    /**
     * Holds the ball at a position, at rest, as when it waits for a serve.
     *
     * @param x The position along the court.
     * @param y The position across the court.
     */
    void hold(double x, double y)
    {
        previousX = this.x;
        previousY = this.y;
        this.x = x;
        this.y = y;
        vx = 0.0;
        vy = 0.0;
        speed = 0.0;
    }

    /**
     * Launches the ball.
     *
     * @param direction {@code 1} toward player 2, {@code -1} toward player 1.
     * @param speed The speed, in court units per second.
     * @param angle The angle from the court axis, in degrees, positive toward a larger {@code y}.
     */
    public void launch(int direction, double speed, double angle)
    {
        this.speed = speed;
        final double radians = Math.toRadians(angle);
        vx = direction * speed * Math.cos(radians);
        vy = speed * Math.sin(radians);
    }

    /**
     * Moves the ball by one step and bounces it on the side walls.
     *
     * @param seconds The step duration, in seconds.
     * @return {@code true} if it bounced on a side wall.
     */
    boolean move(double seconds)
    {
        previousX = x;
        previousY = y;
        x += vx * seconds;
        y += vy * seconds;
        boolean bounced = false;
        if (y < MIN_Y)
        {
            y = MIN_Y + MIN_Y - y;
            vy = -vy;
            bounced = true;
        }
        else if (y > MAX_Y)
        {
            y = MAX_Y + MAX_Y - y;
            vy = -vy;
            bounced = true;
        }
        return bounced;
    }

    /**
     * Returns the ball from a paddle face, or from the wall.
     *
     * @param direction {@code 1} to send it toward player 2, {@code -1} toward player 1.
     * @param offset Where it hit the paddle, from {@code -1} (edge toward a smaller {@code y}) to {@code 1}; {@code 0}
     *            at the center or on the wall.
     * @param maxSpeed The highest speed, in court units per second.
     */
    void bounce(int direction, double offset, double maxSpeed)
    {
        final double gain = Tuning.RETURN_GAIN + Tuning.EDGE_GAIN * Math.abs(offset);
        launch(direction, Math.min(maxSpeed, speed * (1.0 + gain)), offset * Tuning.MAX_ANGLE);
    }

    /**
     * Sends the ball back along the court with the same speed and angle, as the wall of the solo mode does.
     *
     * @param face The position along the court where the ball touches the wall.
     */
    void reflect(double face)
    {
        x = face + face - x;
        vx = -vx;
    }

    /**
     * Places the ball along the court, keeping its velocity, as when it leaves a paddle face.
     *
     * @param x The position along the court.
     */
    void setX(double x)
    {
        this.x = x;
    }

    /**
     * Returns the position along the court.
     *
     * @return The position at the last step.
     */
    public double getX()
    {
        return x;
    }

    /**
     * Returns the position across the court.
     *
     * @return The position at the last step.
     */
    public double getY()
    {
        return y;
    }

    /**
     * Returns the position along the court between the last two steps.
     *
     * @param alpha The interpolation factor, {@code 0} for the previous step, {@code 1} for the last one.
     * @return The position.
     */
    public double getX(double alpha)
    {
        return previousX + (x - previousX) * alpha;
    }

    /**
     * Returns the position across the court between the last two steps.
     *
     * @param alpha The interpolation factor.
     * @return The position.
     */
    public double getY(double alpha)
    {
        return previousY + (y - previousY) * alpha;
    }

    /**
     * Returns the velocity along the court.
     *
     * @return The velocity, positive toward player 2.
     */
    public double getVelocityX()
    {
        return vx;
    }

    /**
     * Returns the velocity across the court.
     *
     * @return The velocity.
     */
    double getVelocityY()
    {
        return vy;
    }

    /**
     * Returns the speed.
     *
     * @return The speed, in court units per second.
     */
    public double getSpeed()
    {
        return speed;
    }
}
