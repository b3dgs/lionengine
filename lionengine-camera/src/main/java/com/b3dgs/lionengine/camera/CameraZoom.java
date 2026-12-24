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

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Easing;

/**
 * The zoom of a {@link Camera}: its value, its range and its animation (REQ-CAM-002, ADR-0029, ADR-0034, ADR-0093,
 * ADR-0484, ADR-0502).
 *
 * <p>
 * Each camera owns one, reached by {@link Camera#getZoom()}; it is created with the camera and never replaced. The zoom
 * is a dimensionless multiplier of the scale, {@link #DEFAULT_VALUE} by default: {@code 2} shows the world twice as
 * large. It is clamped to a range, {@link #DEFAULT_MIN} to {@link #DEFAULT_MAX} by default, configurable with
 * {@link #setRange(double, double)}.
 * </p>
 *
 * <p>
 * It changes at once ({@link #set(double)}), shown whole from the next frame, or is animated towards a target over a
 * duration with an {@link Easing} ({@link #animate(double, double, Easing)}), {@link #DEFAULT_CURVE} by default,
 * advanced by {@link Camera#update(double)}: the same request reaches its target at the same time whatever the number
 * of steps per second, and a new request replaces the running one from the current zoom. The frames show the zoom
 * interpolated between two steps.
 * </p>
 *
 * <p>
 * The zoom pivots on the center of the view, or on a world anchor that keeps its place on the screen
 * ({@link #animate(double, double, Easing, double, double)}); the anchor is ignored while the camera follows an object
 * or frames points, and the zoom then pivots on the center (ADR-0034), and it may drift where the bounds push the
 * center.
 * </p>
 *
 * <p>
 * While the {@linkplain Camera#getFraming() framing} runs, it moves the zoom at each step without an animation. A
 * request still applies: an animation plays to its end, then the framing takes the zoom back from where it is, and
 * {@link #set(double)} gives the zoom the framing goes on from (ADR-0502).
 * </p>
 *
 * <p>
 * Not thread-safe: runtime thread only, in the update phase (REQ-LOOP-003). Every method checks its arguments and
 * leaves the camera unchanged on a refusal; none allocates except the message of a refusal.
 * </p>
 *
 * @since 11.0.0
 */
public final class CameraZoom
{
    /** Default zoom: the world at its size (ADR-0029). */
    public static final double DEFAULT_VALUE = 1.0;
    /** Default lowest zoom: a view four times as large (ADR-0029, ADR-0034). */
    public static final double DEFAULT_MIN = 0.25;
    /** Default highest zoom: a view four times as small (ADR-0029, ADR-0034). */
    public static final double DEFAULT_MAX = 4.0;
    /** Default curve of an animated zoom (ADR-0029, ADR-0034). */
    public static final Easing DEFAULT_CURVE = Easing.SMOOTHSTEP;

    /** The camera, moved by a zoom on an anchor. */
    private final Camera camera;
    /** The animation. */
    private final ZoomAnimation animation = new ZoomAnimation();
    /** Zoom, in [{@link #min}, {@link #max}]. */
    private double value = DEFAULT_VALUE;
    /** Zoom at the step start. */
    private double previous = DEFAULT_VALUE;
    /** Lowest zoom. */
    private double min = DEFAULT_MIN;
    /** Highest zoom. */
    private double max = DEFAULT_MAX;

    /**
     * Creates the zoom of a camera, at {@link #DEFAULT_VALUE} in the default range. Only the camera creates it.
     *
     * @param camera The camera.
     */
    CameraZoom(Camera camera)
    {
        super();

        this.camera = camera;
    }

    /**
     * Starts a zoom request, or applies it at once for a duration of {@code 0}. The arguments are checked.
     *
     * @param target The target zoom, clamped to the range.
     * @param durationSeconds The duration, in seconds, zero or positive.
     * @param curve The curve.
     * @param pivotOnAnchor {@code true} to pivot on the anchor.
     * @param pivotX The horizontal coordinate of the anchor, in meters, finite.
     * @param pivotY The vertical coordinate of the anchor, in meters, finite.
     * @throws IllegalArgumentException If an immediate zoom on the anchor moves the center to a position that is not
     *             finite; the camera is left unchanged.
     */
    private void request(double target,
                         double durationSeconds,
                         Easing curve,
                         boolean pivotOnAnchor,
                         double pivotX,
                         double pivotY)
    {
        final double clamped = Math.clamp(target, min, max);
        if (Double.compare(durationSeconds, 0.0) == 0)
        {
            apply(clamped, pivotOnAnchor, pivotX, pivotY, true);
            previous = value;
            animation.stop();
        }
        else
        {
            animation.start(value, clamped, durationSeconds, curve, pivotOnAnchor, pivotX, pivotY);
        }
    }

    /**
     * Changes the zoom, pivoting on the anchor when the request has one and the camera neither follows nor frames, else
     * on the center.
     *
     * @param zoom The new zoom, in the range.
     * @param pivotOnAnchor {@code true} if the request has an anchor.
     * @param pivotX The horizontal coordinate of the anchor, in meters.
     * @param pivotY The vertical coordinate of the anchor, in meters.
     * @param movePrevious {@code true} to move the center of the step start too, for a zoom shown whole at once.
     * @throws IllegalArgumentException If the new center is not finite; the camera is left unchanged.
     */
    private void apply(double zoom, boolean pivotOnAnchor, double pivotX, double pivotY, boolean movePrevious)
    {
        if (pivotOnAnchor && !camera.getFollow().isActive() && !camera.getFraming().isActive())
        {
            camera.pivot(pivotX, pivotY, value / zoom, movePrevious);
        }
        value = zoom;
    }

    /**
     * Captures the zoom as the one of the step start.
     */
    void capture()
    {
        previous = value;
    }

    /**
     * Advances the running animation by one step. Does nothing if no animation runs.
     *
     * @param stepSeconds The duration of the step, in seconds, positive and finite.
     * @throws IllegalArgumentException If pivoting on the anchor moves the center to a position that is not finite.
     */
    void update(double stepSeconds)
    {
        if (animation.isRunning())
        {
            final double reached = animation.next(stepSeconds, min, max);
            apply(reached, animation.isAnchored(), animation.getAnchorX(), animation.getAnchorY(), false);
            animation.advance(stepSeconds);
        }
    }

    /**
     * Moves the zoom for the framing, clamped to the range and pivoting on the center, interpolated by the frames from
     * the zoom of the step start.
     *
     * @param zoom The zoom, positive.
     */
    void drive(double zoom)
    {
        value = Math.clamp(zoom, min, max);
    }

    /**
     * Stops the running animation at the current zoom. Does nothing if no animation runs.
     */
    void halt()
    {
        animation.stop();
    }

    /**
     * Returns the zoom of the step start.
     *
     * @return The zoom, in the range.
     */
    double getPrevious()
    {
        return previous;
    }

    /**
     * Sets the zoom immediately, clamped to the range, pivoting on the center; shown whole from the next frame, not
     * interpolated. Stops a running animation.
     *
     * @param zoom The zoom, positive and finite: {@code 2} shows the world twice as large.
     * @throws IllegalArgumentException If the zoom is not positive and finite; the camera is left unchanged.
     */
    public void set(double zoom)
    {
        Checks.positive(zoom, "Zoom");
        value = Math.clamp(zoom, min, max);
        previous = value;
        animation.stop();
    }

    /**
     * Animates the zoom towards a target over a duration with the {@linkplain #DEFAULT_CURVE default curve}, pivoting
     * on the center. See {@link #animate(double, double, Easing)}.
     *
     * @param target The target zoom, positive and finite, clamped to the range now.
     * @param durationSeconds The duration, in seconds, zero or positive and finite: {@code 0} zooms at once.
     * @throws IllegalArgumentException If the target is not positive and finite or the duration is negative or not
     *             finite; the camera is left unchanged.
     */
    public void animate(double target, double durationSeconds)
    {
        animate(target, durationSeconds, DEFAULT_CURVE);
    }

    /**
     * Animates the zoom towards a target over a duration with a curve, pivoting on the center. The target is clamped to
     * the range now. The animation starts from the current zoom and replaces a running one; each
     * {@link Camera#update(double)} advances it by its step, and the target is reached on the step where the elapsed
     * time reaches the duration, whatever the number of steps per second. A duration of {@code 0} sets the zoom at
     * once, like {@link #set(double)}: shown whole from the next frame.
     *
     * @param target The target zoom, positive and finite, clamped to the range now.
     * @param durationSeconds The duration, in seconds, zero or positive and finite: {@code 0} zooms at once.
     * @param curve The curve, not {@code null}.
     * @throws IllegalArgumentException If the target is not positive and finite, the duration is negative or not
     *             finite, the curve is {@code null} or is {@link Easing#BACK_OUT} or {@link Easing#BOUNCE_OUT} (not
     *             {@linkplain Easing#isMonotone() monotone}); the camera is left unchanged.
     */
    public void animate(double target, double durationSeconds, Easing curve)
    {
        ZoomAnimation.check(target, durationSeconds, curve);
        request(target, durationSeconds, curve, false, 0.0, 0.0);
    }

    /**
     * Animates the zoom towards a target over a duration with a curve, pivoting on a world anchor: at each step the
     * center moves so that the anchor keeps its place on the screen, {@code center = anchor + (center - anchor) *
     * zoom / newZoom}, for a zoom towards a point. While the camera follows an object or frames points, the anchor is
     * ignored and the zoom pivots on the center (ADR-0034); the check is made at each step. Otherwise as
     * {@link #animate(double, double, Easing)}; a duration of {@code 0} also moves the center of the step start, so
     * that the anchor keeps its place in the frames of the step.
     *
     * @param target The target zoom, positive and finite, clamped to the range now.
     * @param durationSeconds The duration, in seconds, zero or positive and finite: {@code 0} zooms at once.
     * @param curve The curve, not {@code null}.
     * @param anchorX The horizontal coordinate of the anchor, in meters, finite.
     * @param anchorY The vertical coordinate of the anchor, in meters, Y up, finite.
     * @throws IllegalArgumentException If the target is not positive and finite, the duration is negative or not
     *             finite, the curve is {@code null} or not {@linkplain Easing#isMonotone() monotone}, a coordinate of
     *             the anchor is not finite, or an immediate zoom moves the center to a position that is not finite; the
     *             camera is left unchanged.
     */
    public void animate(double target, double durationSeconds, Easing curve, double anchorX, double anchorY)
    {
        ZoomAnimation.check(target, durationSeconds, curve);
        Checks.finite(anchorX, anchorY, "Zoom anchor");
        request(target, durationSeconds, curve, true, anchorX, anchorY);
    }

    /**
     * Tells whether an animation runs.
     *
     * @return {@code true} from an animated request until the step that reaches its target.
     */
    public boolean isRunning()
    {
        return animation.isRunning();
    }

    /**
     * Returns the target of the running animation.
     *
     * @return The target, in the range, or the zoom if no animation runs.
     */
    public double getTarget()
    {
        final double target;
        if (animation.isRunning())
        {
            target = animation.getTarget();
        }
        else
        {
            target = value;
        }
        return target;
    }

    /**
     * Returns the zoom of the current step.
     *
     * @return The zoom, in the range.
     */
    public double getValue()
    {
        return value;
    }

    /**
     * Sets the range and clamps the current zoom to it, shown whole from the next frame. A running animation continues
     * from the clamped zoom to its target clamped to the new range, over its remaining time, with its curve and its
     * pivot.
     *
     * @param lowest The lowest zoom, positive and finite.
     * @param highest The highest zoom, positive and finite, at least {@code lowest}.
     * @throws IllegalArgumentException If a bound is not positive and finite, or {@code lowest} is above
     *             {@code highest}; the camera is left unchanged.
     */
    public void setRange(double lowest, double highest)
    {
        CameraMath.checkRange(lowest, highest, "Zoom range");
        min = lowest;
        max = highest;
        value = Math.clamp(value, lowest, highest);
        previous = Math.clamp(previous, lowest, highest);
        if (animation.isRunning())
        {
            animation.clamp(value, lowest, highest);
        }
    }

    /**
     * Returns the lowest zoom.
     *
     * @return The lowest zoom.
     */
    public double getMin()
    {
        return min;
    }

    /**
     * Returns the highest zoom.
     *
     * @return The highest zoom.
     */
    public double getMax()
    {
        return max;
    }
}
