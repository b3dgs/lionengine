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

import com.b3dgs.lionengine.Easing;

/**
 * The state of the zoom animation of a {@link Camera}: its start, target, duration, elapsed time, curve and pivot
 * (REQ-CAM-002, ADR-0093). Package-private; the camera applies the zoom it computes.
 */
final class ZoomAnimation
{
    /**
     * Time margin of the end of an animation, in seconds: one nanosecond, so that a duration of a whole number of
     * steps ends on its last step despite the rounding of the sum of the steps (ADR-0093).
     */
    private static final double TIME_MARGIN = 1.0E-9;

    /** {@code true} while the animation runs. */
    private boolean running;
    /** Zoom at the start of the animation. */
    private double start;
    /** Target of the animation, in the zoom range. */
    private double target;
    /** Duration of the animation, in seconds, positive. */
    private double duration;
    /** Time elapsed in the animation, in seconds. */
    private double elapsed;
    /** Curve of the animation, {@code null} until the first animation. */
    private Easing curve;
    /** {@code true} if the animation pivots on its anchor. */
    private boolean anchored;
    /** Horizontal coordinate of the anchor, in meters. */
    private double anchorX;
    /** Vertical coordinate of the anchor, in meters, Y up. */
    private double anchorY;

    /**
     * Creates a stopped animation.
     */
    ZoomAnimation()
    {
        super();
    }

    /**
     * Checks the arguments of a zoom request.
     *
     * @param target The target zoom.
     * @param durationSeconds The duration, in seconds.
     * @param curve The curve.
     * @throws IllegalArgumentException If the target is not positive and finite, the duration is negative or not
     *             finite, the curve is {@code null} or it is not {@linkplain Easing#isMonotone() monotone}, because
     *             the zoom must stay in its range (ADR-0029, ADR-0194).
     */
    static void check(double target, double durationSeconds, Easing curve)
    {
        if (!(target > 0.0 && Double.isFinite(target)))
        {
            throw new IllegalArgumentException("Zoom not positive and finite: " + target);
        }
        if (!(durationSeconds >= 0.0 && Double.isFinite(durationSeconds)))
        {
            throw new IllegalArgumentException("Zoom duration not zero or positive and finite: " + durationSeconds);
        }
        if (curve == null)
        {
            throw new IllegalArgumentException("Zoom curve null");
        }
        if (!curve.isMonotone())
        {
            throw new IllegalArgumentException("Zoom curve leaves the range of its endpoints: " + curve);
        }
    }

    /**
     * Starts an animation, replacing the running one.
     *
     * @param from The current zoom.
     * @param to The target zoom, in the zoom range.
     * @param durationSeconds The duration, in seconds, positive and finite.
     * @param shape The curve, not {@code null}.
     * @param pivotOnAnchor {@code true} to pivot on the anchor.
     * @param x The horizontal coordinate of the anchor, in meters, finite.
     * @param y The vertical coordinate of the anchor, in meters, finite.
     */
    void start(double from,
               double to,
               double durationSeconds,
               Easing shape,
               boolean pivotOnAnchor,
               double x,
               double y)
    {
        start = from;
        target = to;
        duration = durationSeconds;
        elapsed = 0.0;
        curve = shape;
        anchored = pivotOnAnchor;
        anchorX = x;
        anchorY = y;
        running = true;
    }

    /**
     * Stops the animation.
     */
    void stop()
    {
        running = false;
    }

    /**
     * Tells whether the animation runs.
     *
     * @return {@code true} if it runs.
     */
    boolean isRunning()
    {
        return running;
    }

    /**
     * Returns the target.
     *
     * @return The target of the last animation.
     */
    double getTarget()
    {
        return target;
    }

    /**
     * Tells whether the animation pivots on its anchor.
     *
     * @return {@code true} if it pivots on the anchor.
     */
    boolean isAnchored()
    {
        return anchored;
    }

    /**
     * Returns the horizontal coordinate of the anchor.
     *
     * @return The coordinate, in meters.
     */
    double getAnchorX()
    {
        return anchorX;
    }

    /**
     * Returns the vertical coordinate of the anchor.
     *
     * @return The coordinate, in meters, Y up.
     */
    double getAnchorY()
    {
        return anchorY;
    }

    /**
     * Continues a running animation in a new zoom range: from the clamped zoom to the clamped target over the
     * remaining time.
     *
     * @param zoom The current zoom, clamped to the new range.
     * @param min The lowest zoom.
     * @param max The highest zoom.
     */
    void clamp(double zoom, double min, double max)
    {
        start = zoom;
        target = Math.clamp(target, min, max);
        duration -= elapsed;
        elapsed = 0.0;
    }

    /**
     * Returns the zoom after one more step, without advancing: {@code start + (target - start) * curve(t)}, the target
     * exactly when the step reaches the duration.
     *
     * @param stepSeconds The step, in seconds, positive and finite.
     * @param min The lowest zoom.
     * @param max The highest zoom.
     * @return The zoom, in [{@code min}, {@code max}].
     */
    double next(double stepSeconds, double min, double max)
    {
        final double time = elapsed + stepSeconds;
        final double value;
        if (isDone(time))
        {
            value = target;
        }
        else
        {
            value = Math.clamp(start + (target - start) * curve.apply(time / duration), min, max);
        }
        return value;
    }

    /**
     * Advances the animation by one step, and stops it on the step that reaches the duration.
     *
     * @param stepSeconds The step, in seconds, positive and finite.
     */
    void advance(double stepSeconds)
    {
        elapsed += stepSeconds;
        running = !isDone(elapsed);
    }

    /**
     * Tells whether an elapsed time reaches the duration, within {@link #TIME_MARGIN}.
     *
     * @param time The elapsed time, in seconds.
     * @return {@code true} if the animation ends at that time.
     */
    private boolean isDone(double time)
    {
        return time >= duration - TIME_MARGIN;
    }
}
