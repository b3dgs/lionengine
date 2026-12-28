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
package com.b3dgs.lionengine.camera;

import com.b3dgs.lionengine.Angles;
import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Easing;

/**
 * The rotation of a {@link Camera} about the center of its view: its angle and its animation (REQ-CAM-012, ADR-0557).
 *
 * <p>
 * Each camera owns one, reached by {@link Camera#getRotation()}; it is created with the camera and never replaced. The
 * angle is in degrees, counter-clockwise, {@code 0} by default: the camera itself turns, as a head that tilts, so the
 * world shown turns the other way on the screen. A camera turned by the heading of a vehicle that points to the top of
 * the screen at {@code 0} keeps the vehicle pointing to the top.
 * </p>
 *
 * <p>
 * The angle is kept as given, never brought back in one turn, so that a turn from {@code 350} to {@code 370} goes
 * forward and an animation may make several turns. {@link #getNearest(double)} gives the angle of a direction reached
 * by the shorter way.
 * </p>
 *
 * <p>
 * It changes at once ({@link #set(double)}), shown whole from the next frame; by a step that the frames interpolate
 * ({@link #turn(double)}, {@link #turnTo(double)}); or along an animation ({@link #animate(double, double, Easing)}),
 * {@link #DEFAULT_CURVE} by default, advanced by {@link Camera#update(double)}: the same request reaches its target at
 * the same time whatever the number of steps per second. Each of them replaces the running animation.
 * </p>
 *
 * <p>
 * Not thread-safe: runtime thread only, in the update phase (REQ-LOOP-003). Every method checks its arguments and
 * leaves the rotation unchanged on a refusal; none allocates except the message of a refusal.
 * </p>
 *
 * @since 11.0.0
 */
public final class CameraRotation
{
    /** Default curve of an animated rotation. */
    public static final Easing DEFAULT_CURVE = Easing.SMOOTHSTEP;

    /** Name of the argument in the message of a check. */
    private static final String ROTATION_NAME = "Rotation";
    /** Time margin of the end of an animation, in seconds, as for the zoom (ADR-0093). */
    private static final double TIME_MARGIN = 1.0E-9;
    /** Half a turn, in degrees. */
    private static final double HALF_TURN = 180.0;

    /** Angle, in degrees, counter-clockwise. */
    private double value;
    /** Angle at the step start, in degrees. */
    private double previous;
    /** {@code true} while an animation runs. */
    private boolean running;
    /** Angle at the start of the animation, in degrees. */
    private double start;
    /** Target of the animation, in degrees. */
    private double target;
    /** Duration of the animation, in seconds. */
    private double duration;
    /** Time elapsed in the animation, in seconds. */
    private double elapsed;
    /** Curve of the animation. */
    private Easing curve = DEFAULT_CURVE;

    /**
     * Creates the rotation of a camera, not turned. Only the camera creates it.
     */
    CameraRotation()
    {
        super();
    }

    /**
     * Captures the angle as the one of the step start.
     */
    void capture()
    {
        previous = value;
    }

    /**
     * Advances the running animation by one step. Does nothing if no animation runs.
     *
     * @param stepSeconds The duration of the step, in seconds, positive and finite.
     */
    void update(double stepSeconds)
    {
        if (running)
        {
            elapsed += stepSeconds;
            if (elapsed >= duration - TIME_MARGIN)
            {
                value = target;
                running = false;
            }
            else
            {
                value = start + (target - start) * curve.apply(elapsed / duration);
            }
        }
    }

    /**
     * Returns the angle of a frame.
     *
     * @param alpha The presentation factor of the loop, in [0, 1].
     * @return The angle, in degrees, in {@code [0, 360)}.
     */
    double getFrame(double alpha)
    {
        return Angles.normalize(CameraMath.interpolate(previous, value, alpha));
    }

    /**
     * Returns the cosine of the angle.
     *
     * @return The cosine, exactly {@code 1} when not turned.
     */
    double getCos()
    {
        return Angles.cos(value);
    }

    /**
     * Returns the sine of the angle.
     *
     * @return The sine, exactly {@code 0} when not turned.
     */
    double getSin()
    {
        return Angles.sin(value);
    }

    /**
     * Returns the width of the upright box that holds a rectangle turned as the camera.
     *
     * @param width The width of the rectangle.
     * @param height The height of the rectangle.
     * @return The width of the box, the one of the rectangle when not turned.
     */
    double getBoxWidth(double width, double height)
    {
        return ViewTurn.getBoxSide(width, height, value);
    }

    /**
     * Returns the height of the upright box that holds a rectangle turned as the camera.
     *
     * @param width The width of the rectangle.
     * @param height The height of the rectangle.
     * @return The height of the box, the one of the rectangle when not turned.
     */
    double getBoxHeight(double width, double height)
    {
        return ViewTurn.getBoxSide(height, width, value);
    }

    /**
     * Sets the angle at once: shown whole from the next frame, not interpolated. Stops a running animation.
     *
     * @param degrees The angle, in degrees, counter-clockwise, finite.
     * @throws IllegalArgumentException If the angle is not finite; nothing is changed.
     */
    public void set(double degrees)
    {
        value = Checks.finite(degrees, ROTATION_NAME);
        previous = degrees;
        running = false;
    }

    /**
     * Turns by an angle in this step, interpolated by the frames from the angle of the step start: a rotation speed
     * times the step, for example. Stops a running animation.
     *
     * @param degrees The angle added, in degrees, counter-clockwise, finite.
     * @throws IllegalArgumentException If the angle or the one reached is not finite; nothing is changed.
     */
    public void turn(double degrees)
    {
        value = Checks.finite(value + degrees, ROTATION_NAME);
        running = false;
    }

    /**
     * Turns to a direction in this step by the shorter way, interpolated by the frames from the angle of the step
     * start: the heading of the vehicle followed, for example. Stops a running animation.
     *
     * @param degrees The direction, in degrees, counter-clockwise, finite.
     * @throws IllegalArgumentException If the direction is not finite; nothing is changed.
     */
    public void turnTo(double degrees)
    {
        value = getNearest(degrees);
        running = false;
    }

    /**
     * Animates the angle towards a target over a duration with the {@linkplain #DEFAULT_CURVE default curve}. See
     * {@link #animate(double, double, Easing)}.
     *
     * @param degrees The target, in degrees, counter-clockwise, finite.
     * @param durationSeconds The duration, in seconds, zero or positive, finite.
     * @throws IllegalArgumentException If the target is not finite or the duration is negative or not finite; nothing
     *             is changed.
     */
    public void animate(double degrees, double durationSeconds)
    {
        animate(degrees, durationSeconds, DEFAULT_CURVE);
    }

    /**
     * Animates the angle towards a target over a duration with a curve. The target is taken as given: from {@code 0},
     * {@code 270} turns three quarters counter-clockwise and {@code -90} one quarter clockwise; a target from
     * {@link #getNearest(double)} takes the shorter way. The animation starts from the current angle and replaces a
     * running one; the target is reached exactly on the step where the elapsed time reaches the duration, within one
     * nanosecond. A duration of {@code 0} is {@link #set(double)}.
     *
     * @param degrees The target, in degrees, counter-clockwise, finite.
     * @param durationSeconds The duration, in seconds, zero or positive, finite.
     * @param easing The curve, not {@code null}; any one, those that go beyond the target too.
     * @throws IllegalArgumentException If the target is not finite, the duration is negative or not finite, or the
     *             curve is {@code null}; nothing is changed.
     */
    public void animate(double degrees, double durationSeconds, Easing easing)
    {
        Checks.finite(degrees, ROTATION_NAME);
        Checks.notNegative(durationSeconds, "Rotation duration");
        Checks.notNull(easing, "Rotation curve");
        if (Double.compare(durationSeconds, 0.0) == 0)
        {
            set(degrees);
        }
        else
        {
            start = value;
            target = degrees;
            duration = durationSeconds;
            elapsed = 0.0;
            curve = easing;
            running = true;
        }
    }

    /**
     * Returns the angle of a direction that is the nearest to the current angle: at most half a turn from it.
     *
     * @param degrees The direction, in degrees, counter-clockwise, finite.
     * @return The angle, in degrees, a whole number of turns from {@code degrees}; for the opposite direction, half a
     *         turn counter-clockwise.
     * @throws IllegalArgumentException If the direction is not finite.
     */
    public double getNearest(double degrees)
    {
        final double forward = Angles.normalize(Checks.finite(degrees, ROTATION_NAME) - value);
        return value + (forward > HALF_TURN ? forward - 2.0 * HALF_TURN : forward);
    }

    /**
     * Tells whether an animation runs.
     *
     * @return {@code true} from the request to the step that reaches the target.
     */
    public boolean isRunning()
    {
        return running;
    }

    /**
     * Returns the target of the running animation.
     *
     * @return The target, in degrees; the angle of the current step if no animation runs.
     */
    public double getTarget()
    {
        return running ? target : value;
    }

    /**
     * Returns the angle of the current step.
     *
     * @return The angle, in degrees, counter-clockwise, as set or reached, {@code 0} at first.
     */
    public double getValue()
    {
        return value;
    }
}
