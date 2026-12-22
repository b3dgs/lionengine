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
 *
 * <p>
 * A human player sets what it asks for the next step (follow the mouse with {@link #aim(double)}, move at a speed
 * with {@link #push(double)}, {@link #serve()}), then {@link #move(double)} applies it: at once without smoothness,
 * with acceleration and easing as strong as its {@link Settings.Smoothness} otherwise, braking in time to stop on the
 * mouse. The computer moves it with {@link #steer(double, double, double)}. Its length can change between steps, as
 * in the shrink mode.
 * </p>
 *
 * @since 11.0.0
 */
public final class Paddle
{
    /** Position of the paddle center along the court. */
    private final double x;
    /** Position of the paddle face along the court: the side facing the court. */
    private final double face;
    /** Length across the court. */
    private double length = Tuning.NORMAL_LENGTH;
    /** {@code 1} if it faces player 2 (the paddle of player 1), {@code -1} otherwise. */
    private final int direction;
    /** Smoothness of the motion. */
    private Settings.Smoothness smoothness = Settings.Smoothness.OFF;
    /** Position of the center across the court. */
    private double y = Tuning.CENTER;
    /** Position across the court at the previous step. */
    private double previousY = Tuning.CENTER;
    /** Velocity across the court. */
    private double velocity;
    /** {@code true} to follow {@link #target}. */
    private boolean aiming;
    /** Target of the center, for the mouse. */
    private double target;
    /** Speed asked when not aiming, for the keys. */
    private double speed;
    /** {@code true} to serve at this step. */
    private boolean serving;

    /**
     * Creates a paddle at the center of its goal line.
     *
     * @param x The position of its center along the court.
     * @param direction {@code 1} if it faces player 2 (the paddle of player 1), {@code -1} otherwise.
     */
    Paddle(double x, int direction)
    {
        this.x = x;
        this.direction = direction;
        face = x + direction * Tuning.PADDLE_HALF_THICKNESS;
    }

    /**
     * Brings the paddle back to the center, at rest, with a length and a smoothness.
     *
     * @param length The length across the court.
     * @param smoothness The smoothness of the motion, {@link Settings.Smoothness#OFF} for the direct one.
     */
    void reset(double length, Settings.Smoothness smoothness)
    {
        this.length = length;
        this.smoothness = smoothness;
        y = Tuning.CENTER;
        previousY = Tuning.CENTER;
        velocity = 0.0;
        clear();
    }

    /**
     * Shortens the paddle by one step of the shrink mode, down to its minimum.
     */
    void shrink()
    {
        length = Math.max(Tuning.SHRINK_MIN, length - Tuning.SHRINK_STEP);
    }

    /**
     * Forgets the input of the last step: no aim, no speed, no serve.
     */
    public void clear()
    {
        aiming = false;
        speed = 0.0;
        serving = false;
    }

    /**
     * Asks the paddle to follow a target, as the mouse does.
     *
     * @param target The target of the center across the court.
     */
    public void aim(double target)
    {
        aiming = true;
        this.target = target;
    }

    /**
     * Asks the paddle to move at a speed, as the keys do.
     *
     * @param speed The speed across the court, in court units per second, signed.
     */
    public void push(double speed)
    {
        aiming = false;
        this.speed = speed;
    }

    /**
     * Asks to serve at this step.
     */
    public void serve()
    {
        serving = true;
    }

    /**
     * Tells whether a serve is asked at this step.
     *
     * @return {@code true} to serve.
     */
    boolean isServing()
    {
        return serving;
    }

    /**
     * Moves the paddle for one step as its player asked.
     *
     * @param seconds The step duration, in seconds.
     */
    void move(double seconds)
    {
        final boolean smooth = smoothness.isSmooth();
        double wanted = speed;
        if (aiming)
        {
            final double distance = target - y;
            if (smooth)
            {
                final double brake = getBrakingSpeed(Math.abs(distance), seconds);
                wanted = Math.clamp(distance * smoothness.follow, -brake, brake);
            }
            else
            {
                wanted = distance / seconds;
            }
            wanted = Math.clamp(wanted, -Tuning.MOUSE_SPEED, Tuning.MOUSE_SPEED);
        }
        if (smooth)
        {
            final double change = smoothness.acceleration * seconds;
            wanted = velocity + Math.clamp(wanted - velocity, -change, change);
        }
        moveTo(y + wanted * seconds, seconds);
    }

    /**
     * Returns the highest speed from which the smooth paddle still stops on a target, braking at its acceleration from
     * the next step: the speed {@code v} such that one step at {@code v} then the braking distance {@code v^2 / 2a}
     * cover the distance.
     *
     * @param distance The distance to the target, positive.
     * @param seconds The step duration, in seconds.
     * @return The speed, in court units per second.
     */
    private double getBrakingSpeed(double distance, double seconds)
    {
        final double acceleration = smoothness.acceleration;
        final double half = seconds / 2.0;
        return acceleration * (Math.sqrt(half * half + 2.0 * distance / acceleration) - half);
    }

    /**
     * Moves the paddle toward a target at a limited speed for one step, as the computer does.
     *
     * @param target The target of the center across the court.
     * @param maxSpeed The highest speed, in court units per second.
     * @param seconds The step duration, in seconds.
     */
    void steer(double target, double maxSpeed, double seconds)
    {
        final double reach = maxSpeed * seconds;
        moveTo(y + Math.clamp(target - y, -reach, reach), seconds);
    }

    /**
     * Keeps the paddle where it is for one step, as the wall side of the solo mode.
     */
    void stay()
    {
        previousY = y;
        velocity = 0.0;
    }

    /**
     * Moves the center to a position within the side walls and records the velocity of the step.
     *
     * @param position The new position across the court.
     * @param seconds The step duration, in seconds.
     */
    private void moveTo(double position, double seconds)
    {
        previousY = y;
        y = Math.clamp(position, length / 2.0, Tuning.WIDTH - length / 2.0);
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
        return (ballY - y) / (length / 2.0 + Tuning.BALL_RADIUS);
    }

    /**
     * Returns the position of the center along the court.
     *
     * @return The position.
     */
    public double getX()
    {
        return x;
    }

    /**
     * Returns the position of the face along the court.
     *
     * @return The position of the side facing the court.
     */
    public double getFace()
    {
        return face;
    }

    /**
     * Returns the direction the paddle faces along the court.
     *
     * @return {@code 1} for the paddle of player 1, which faces player 2, {@code -1} for the other one.
     */
    int getDirection()
    {
        return direction;
    }

    /**
     * Returns the position of the center across the court.
     *
     * @return The position at the last step.
     */
    public double getY()
    {
        return y;
    }

    /**
     * Returns the position of the center across the court between the last two steps.
     *
     * @param alpha The interpolation factor, {@code 0} for the previous step, {@code 1} for the last one.
     * @return The position.
     */
    public double getY(double alpha)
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

    /**
     * Tells whether the paddle moves smoothly.
     *
     * @return {@code true} for an eased motion.
     */
    public boolean isSmooth()
    {
        return smoothness.isSmooth();
    }

    /**
     * Returns the smoothness of the motion.
     *
     * @return The smoothness.
     */
    Settings.Smoothness getSmoothness()
    {
        return smoothness;
    }

    /**
     * Returns the length.
     *
     * @return The length across the court.
     */
    public double getLength()
    {
        return length;
    }
}
