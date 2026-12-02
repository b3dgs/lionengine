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

/**
 * A headless camera: the visible area of the world, its position, its zoom and the conversion between meters and
 * pixels of the logical frame, the follow of an object with its smoothing, dead zone and offset, the animated zoom,
 * the bounds and the shake (REQ-CAM-001, REQ-CAM-002, REQ-CAM-003, REQ-CAM-004, REQ-CAM-005, REQ-CAM-006, REQ-CAM-007,
 * REQ-CAM-008, REQ-CAM-009, REQ-CAM-010, ADR-0010, ADR-0014, ADR-0029, ADR-0034, ADR-0091, ADR-0092, ADR-0093,
 * ADR-0094, ADR-0095).
 *
 * <p>
 * <b>Scale.</b> The camera is created with the size of the logical frame in pixels (ADR-0002) and the width of the
 * view in meters at zoom {@code 1}; its {@linkplain #getPixelsPerMeter() pixels per meter} are
 * {@code frameWidth / viewWidth * zoom} (ADR-0014). For pixel art, 1 tile = 1 m and the pixels per meter equal the tile
 * size: a frame of 320 pixels and a view of 20 m give 16 pixels per meter.
 * </p>
 *
 * <p>
 * <b>Position.</b> The position, in meters, Y up (ADR-0013), is the <em>center</em> of the view, also the pivot of the
 * zoom. It starts at {@code (0, 0)} and changes by {@linkplain #setPosition(double, double) absolute} or
 * {@linkplain #translate(double, double) relative} translation (REQ-CAM-003).
 * </p>
 *
 * <p>
 * <b>Interpolation.</b> The camera keeps the position and the zoom of the step start: the game calls {@link #capture()}
 * at the start of each update step, before it moves the camera, and each frame reads the view with the {@code alpha} of
 * the loop (ADR-0017): the zoom shown is {@code previous + (current - previous) * alpha}, so an animated zoom is smooth
 * at any frame rate, and so is the center while the zoom is constant; while the zoom changes, the center shown is
 * weighted by the zoom so that every world point moves in a straight line on the screen between two steps, and a zoom
 * anchor keeps its pixel in every frame (ADR-0093). A teleport that must not sweep calls {@link #capture()} again after
 * the move. An immediate zoom ({@link #setZoom(double)}, a zoom request of duration {@code 0}, a new zoom range), the
 * frame size and the view width are not interpolated: a change shows whole from the next frame (ADR-0034).
 * </p>
 *
 * <p>
 * <b>Output.</b> Each frame gives an immutable {@link ViewTransform} ({@link #getViewTransform(double)}) and an
 * immutable {@link ViewRectangle} in meters ({@link #getViewRectangle(double)}), one small value each per call, and the
 * whole-pixel rectangle of a tile map ({@link #getPixelX(double)}, {@link #getPixelY(double)}, the frame size), which
 * allocates nothing. Rendering receives these values, never a camera (REQ-CAM-009).
 * </p>
 *
 * <p>
 * <b>Zoom.</b> A dimensionless multiplier of the scale, {@link #DEFAULT_ZOOM} by default, clamped to a range,
 * {@link #DEFAULT_ZOOM_MIN} to {@link #DEFAULT_ZOOM_MAX} by default, configurable with
 * {@link #setZoomRange(double, double)}. It changes at once ({@link #setZoom(double)}) or is animated towards a target
 * over a duration with a {@link ZoomCurve} ({@link #zoomTo(double, double, ZoomCurve)}), {@link #DEFAULT_ZOOM_CURVE}
 * by default, advanced by {@link #update(double)}: the same request reaches its target at the same time whatever the
 * number of steps per second, and a new request replaces the running one from the current zoom. The zoom pivots on the
 * center of the view, or on a world anchor that keeps its place on the screen
 * ({@link #zoomTo(double, double, ZoomCurve, double, double)}); the anchor is ignored while the camera follows an
 * object, and the zoom then pivots on the center (ADR-0034), and it may drift where the bounds push the center.
 * </p>
 *
 * <p>
 * <b>Follow.</b> The follow of an object lives in the {@link CameraFollow} of the camera ({@link #getFollow()}): the
 * game sets a {@link FollowLookup} once, follows an object by its key, the ECS object ID, and calls
 * {@link #update(double)} at the end of each update step, after the world's systems and flush: the camera samples the
 * target there and moves its center towards the target plus the follow offset, smoothed, kept still while that point
 * stays in the dead zone (REQ-CAM-004, REQ-CAM-005, REQ-CAM-010). {@link #snap()} jumps onto that point without sweep.
 * A target the lookup reports absent, for example a removed object, stops the follow and the camera keeps its last
 * position, never an exception.
 * </p>
 *
 * <p>
 * <b>Bounds.</b> Optional bounds in meters ({@link #setBounds(double, double, double, double)}, none by default) keep
 * the view inside them: {@link #update(double)} clamps the center after the follow, its smoothing and the zoom, with
 * the view size at the zoom of the step, before the shake, so a shake may show a little outside the bounds; on an axis
 * where the view is at least as large as the bounds, the view is centered on them (REQ-CAM-010, ADR-0034). The clamp
 * applies at each update, following or not, and in {@link #snap()}; {@link #setPosition(double, double)} and
 * {@link #translate(double, double)} are exact until the next update clamps them.
 * </p>
 *
 * <p>
 * <b>Shake.</b> {@link #shake(double, double, double)} shakes the view with an amplitude in meters, a frequency in Hz
 * and a duration in seconds, advanced by {@link #update(double)} after the follow and the zoom: each step offsets the
 * view by {@code amplitude * noise * decay} per axis, a fixed-point value noise giving the same bits on every platform
 * and a linear decay reaching {@code 0} on the step that reaches the duration (ADR-0034). The offset is render-side
 * only, outside the bounds clamp: the {@linkplain #getX() position} never changes. The frames show the offset
 * interpolated with {@code alpha}. A shake asked while another runs replaces it if its amplitude is at least the
 * current, decayed, amplitude of the running one; otherwise it is ignored: shakes never add up. The noise uses the seed
 * of the camera, {@link #DEFAULT_SHAKE_SEED} by default, changed by {@link #reseed(int)} from the next shake.
 * </p>
 *
 * <p>
 * <b>Conversions.</b> The frame reads include the shake: the {@linkplain #getViewTransform(double) view transform},
 * the view rectangle and the pixel rectangle, so that world to screen and the tile map shake together. Screen to world
 * for picking uses {@link #getViewTransform(double, boolean)} with {@code includeShake} set to {@code false}, so that
 * the aim does not jitter with the effect (REQ-CAM-007, ADR-0029).
 * </p>
 *
 * <p>
 * <b>Lifecycle.</b> The state changes in the update phase only; rendering only reads it (REQ-CAM-008, REQ-LOOP-003,
 * REQ-LOOP-006). Several cameras may coexist; none is a singleton. Not thread-safe: runtime thread only. Every setter
 * checks its arguments and leaves the camera unchanged on a refusal; no method allocates except the two
 * {@code getViewTransform}, {@link #getViewRectangle(double)} and the message of a refusal.
 * </p>
 *
 * @since 11.0.0
 */
public final class Camera
{
    /** Default curve of an animated zoom (ADR-0029, ADR-0034). */
    public static final ZoomCurve DEFAULT_ZOOM_CURVE = ZoomCurve.SMOOTHSTEP;
    /** Default zoom: no zoom (ADR-0029). */
    public static final double DEFAULT_ZOOM = 1.0;
    /** Default lowest zoom: a view four times as large (ADR-0029, ADR-0034). */
    public static final double DEFAULT_ZOOM_MIN = 0.25;
    /** Default highest zoom: a view four times as small (ADR-0029, ADR-0034). */
    public static final double DEFAULT_ZOOM_MAX = 4.0;
    /** Default seed of the shake noise: the ASCII of "LION" (ADR-0034). */
    public static final int DEFAULT_SHAKE_SEED = 0x4C494F4E;

    /** Half of a size. */
    private static final double HALF = 0.5;
    /** Separator of two values in a message. */
    private static final String SEPARATOR = CameraMath.SEPARATOR;
    /** Message of a position that is not finite. */
    private static final String POSITION_NOT_FINITE = "Camera position not finite: ";

    /** Width of the logical frame, in pixels. */
    private int frameWidth;
    /** Height of the logical frame, in pixels. */
    private int frameHeight;
    /** Width of the view at zoom {@code 1}, in meters. */
    private double viewWidth;
    /** Horizontal coordinate of the center, in meters. */
    private double x;
    /** Vertical coordinate of the center, in meters, Y up. */
    private double y;
    /** Horizontal coordinate of the center at the step start, in meters. */
    private double previousX;
    /** Vertical coordinate of the center at the step start, in meters, Y up. */
    private double previousY;
    /** Zoom, in [{@link #zoomMin}, {@link #zoomMax}]. */
    private double zoom = DEFAULT_ZOOM;
    /** Lowest zoom. */
    private double zoomMin = DEFAULT_ZOOM_MIN;
    /** Highest zoom. */
    private double zoomMax = DEFAULT_ZOOM_MAX;
    /** Zoom at the step start. */
    private double previousZoom = DEFAULT_ZOOM;
    /** The zoom animation. */
    private final ZoomAnimation animation = new ZoomAnimation();
    /** The shake. */
    private final CameraShake shake = new CameraShake();
    /** The follow. */
    private final CameraFollow follow = new CameraFollow();
    /** The bounds. */
    private final CameraBounds bounds = new CameraBounds();

    /**
     * Creates a camera centered on {@code (0, 0)}, at zoom {@link #DEFAULT_ZOOM} in the default range.
     *
     * @param frameWidth The width of the logical frame, in pixels, at least {@code 1}.
     * @param frameHeight The height of the logical frame, in pixels, at least {@code 1}.
     * @param viewWidth The width of the view at zoom {@code 1}, in meters, positive and finite.
     * @throws IllegalArgumentException If a frame size is below {@code 1} or the view width is not positive and finite.
     */
    public Camera(int frameWidth, int frameHeight, double viewWidth)
    {
        super();
        CameraMath.checkFrameSize(frameWidth, frameHeight);
        CameraMath.checkViewWidth(viewWidth);
        this.frameWidth = frameWidth;
        this.frameHeight = frameHeight;
        this.viewWidth = viewWidth;
    }

    /**
     * Returns the scale of a frame, from the zoom interpolated with {@code alpha}.
     *
     * @param alpha The presentation factor, in [0, 1].
     * @return The pixels of the logical frame per meter.
     */
    private double getFrameScale(double alpha)
    {
        return frameWidth / viewWidth * CameraMath.interpolate(previousZoom, zoom, alpha);
    }

    /**
     * Returns a coordinate of the center of a frame, weighted by the zoom while it changes (ADR-0093).
     *
     * @param previous The coordinate at the step start, in meters.
     * @param current The current coordinate, in meters.
     * @param alpha The presentation factor, in [0, 1].
     * @return The coordinate of the frame, in meters.
     */
    private double getFrameCenter(double previous, double current, double alpha)
    {
        return CameraMath.frameCenter(previous, current, previousZoom, zoom, alpha);
    }

    /**
     * Captures the current position as the position of the step start, without the zoom: the cut of a snap.
     */
    private void capturePosition()
    {
        previousX = x;
        previousY = y;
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
                         ZoomCurve curve,
                         boolean pivotOnAnchor,
                         double pivotX,
                         double pivotY)
    {
        final double clamped = Math.clamp(target, zoomMin, zoomMax);
        if (Double.compare(durationSeconds, 0.0) == 0)
        {
            applyZoom(clamped, pivotOnAnchor, pivotX, pivotY, true);
            previousZoom = zoom;
            animation.stop();
        }
        else
        {
            animation.start(zoom, clamped, durationSeconds, curve, pivotOnAnchor, pivotX, pivotY);
        }
    }

    /**
     * Sets the zoom, pivoting on the anchor when the request has one and the camera does not follow, else on the
     * center. Pivoting on the anchor moves the center so that the anchor keeps its place on the screen:
     * {@code center = anchor + (center - anchor) * zoom / newZoom}.
     *
     * @param newZoom The new zoom, in the range.
     * @param pivotOnAnchor {@code true} if the request has an anchor.
     * @param pivotX The horizontal coordinate of the anchor, in meters.
     * @param pivotY The vertical coordinate of the anchor, in meters.
     * @param movePrevious {@code true} to move the center of the step start too, for a zoom shown whole at once.
     * @throws IllegalArgumentException If the new center is not finite; the camera is left unchanged.
     */
    private void applyZoom(double newZoom, boolean pivotOnAnchor, double pivotX, double pivotY, boolean movePrevious)
    {
        if (pivotOnAnchor && !follow.isActive())
        {
            final double ratio = zoom / newZoom;
            final double newPreviousX = movePrevious ? pivotX + (previousX - pivotX) * ratio : previousX;
            final double newPreviousY = movePrevious ? pivotY + (previousY - pivotY) * ratio : previousY;
            if (!Double.isFinite(newPreviousX) || !Double.isFinite(newPreviousY))
            {
                throw new IllegalArgumentException(POSITION_NOT_FINITE + newPreviousX + SEPARATOR + newPreviousY);
            }
            setPosition(pivotX + (x - pivotX) * ratio, pivotY + (y - pivotY) * ratio);
            previousX = newPreviousX;
            previousY = newPreviousY;
        }
        zoom = newZoom;
    }

    /**
     * Advances the running zoom animation by one step. Does nothing if no animation runs.
     *
     * @param stepSeconds The duration of the step, in seconds, positive and finite.
     * @throws IllegalArgumentException If pivoting on the anchor moves the center to a position that is not finite.
     */
    private void stepZoom(double stepSeconds)
    {
        if (animation.isRunning())
        {
            final double reached = animation.next(stepSeconds, zoomMin, zoomMax);
            applyZoom(reached, animation.isAnchored(), animation.getAnchorX(), animation.getAnchorY(), false);
            animation.advance(stepSeconds);
        }
    }

    /**
     * Clamps the center to the bounds, with the view size at the current zoom. Does nothing without bounds.
     */
    private void clampToBounds()
    {
        if (bounds.isSet())
        {
            final double halfWidth = viewWidth / zoom * HALF;
            x = bounds.clampX(x, halfWidth);
            y = bounds.clampY(y, halfWidth * frameHeight / frameWidth);
        }
    }

    /**
     * Sets the size of the logical frame, for a resize of the logical resolution. Shown from the next frame, not
     * interpolated.
     *
     * @param width The width of the logical frame, in pixels, at least {@code 1}.
     * @param height The height of the logical frame, in pixels, at least {@code 1}.
     * @throws IllegalArgumentException If a value is below {@code 1}; the camera is left unchanged.
     */
    public void setFrameSize(int width, int height)
    {
        CameraMath.checkFrameSize(width, height);
        frameWidth = width;
        frameHeight = height;
    }

    /**
     * Returns the width of the logical frame, also the width of the pixel rectangle.
     *
     * @return The width, in pixels.
     */
    public int getFrameWidth()
    {
        return frameWidth;
    }

    /**
     * Returns the height of the logical frame, also the height of the pixel rectangle.
     *
     * @return The height, in pixels.
     */
    public int getFrameHeight()
    {
        return frameHeight;
    }

    /**
     * Sets the width of the view at zoom {@code 1}. Shown from the next frame, not interpolated.
     *
     * @param width The width, in meters, positive and finite.
     * @throws IllegalArgumentException If the width is not positive and finite; the camera is left unchanged.
     */
    public void setViewWidth(double width)
    {
        CameraMath.checkViewWidth(width);
        viewWidth = width;
    }

    /**
     * Returns the width of the view at zoom {@code 1}.
     *
     * @return The width, in meters.
     */
    public double getViewWidth()
    {
        return viewWidth;
    }

    /**
     * Moves the center of the view to a position: the absolute translation. Seen through
     * {@link #getViewTransform(double)} from the step start position, unless {@link #capture()} follows.
     *
     * @param x The horizontal coordinate of the center, in meters, finite.
     * @param y The vertical coordinate of the center, in meters, Y up, finite.
     * @throws IllegalArgumentException If a coordinate is not finite; the camera is left unchanged.
     */
    public void setPosition(double x, double y)
    {
        if (!Double.isFinite(x) || !Double.isFinite(y))
        {
            throw new IllegalArgumentException(POSITION_NOT_FINITE + x + SEPARATOR + y);
        }
        this.x = x;
        this.y = y;
    }

    /**
     * Moves the center of the view by a distance: the relative translation.
     *
     * @param dx The horizontal distance, in meters.
     * @param dy The vertical distance, in meters, Y up.
     * @throws IllegalArgumentException If the resulting position is not finite (a distance not finite, or an overflow);
     *             the camera is left unchanged.
     */
    public void translate(double dx, double dy)
    {
        setPosition(x + dx, y + dy);
    }

    /**
     * Returns the horizontal coordinate of the center.
     *
     * @return The coordinate, in meters.
     */
    public double getX()
    {
        return x;
    }

    /**
     * Returns the vertical coordinate of the center.
     *
     * @return The coordinate, in meters, Y up.
     */
    public double getY()
    {
        return y;
    }

    /**
     * Captures the current position, zoom and shake offset as the ones of the step start, from which the frames
     * interpolate. Called
     * at the start of each update step, before the camera moves; called after a move, it makes the move a cut without
     * sweep (a teleport).
     */
    public void capture()
    {
        capturePosition();
        previousZoom = zoom;
        shake.capture();
    }

    /**
     * Returns the follow of the camera: the followed object, the smoothing, the snap distance, the dead zone and the
     * follow offset. The same instance for the life of the camera.
     *
     * @return The follow.
     */
    public CameraFollow getFollow()
    {
        return follow;
    }

    /**
     * Sets the bounds of the view: from the next {@link #update(double)}, the view stays inside this world rectangle,
     * clamped after the follow, its smoothing and the zoom, before the shake; on an axis where the view is at least as
     * large as the bounds, it is centered on them. Replaces the previous bounds.
     *
     * @param minX The left edge, in meters, finite.
     * @param minY The bottom edge, in meters, Y up, finite.
     * @param maxX The right edge, in meters, finite, at least {@code minX}.
     * @param maxY The top edge, in meters, Y up, finite, at least {@code minY}.
     * @throws IllegalArgumentException If an edge is not finite, or {@code minX} is above {@code maxX} or {@code minY}
     *             above {@code maxY}; the camera is left unchanged.
     */
    public void setBounds(double minX, double minY, double maxX, double maxY)
    {
        bounds.set(minX, minY, maxX, maxY);
    }

    /**
     * Removes the bounds: the view moves freely from now on. Does nothing without bounds.
     */
    public void clearBounds()
    {
        bounds.clear();
    }

    /**
     * Tells whether the view has bounds.
     *
     * @return {@code true} if bounds are set.
     */
    public boolean hasBounds()
    {
        return bounds.isSet();
    }

    /**
     * Returns the left edge of the bounds.
     *
     * @return The edge, in meters, {@link Double#NEGATIVE_INFINITY} without bounds.
     */
    public double getBoundsMinX()
    {
        return bounds.getMinX();
    }

    /**
     * Returns the bottom edge of the bounds.
     *
     * @return The edge, in meters, Y up, {@link Double#NEGATIVE_INFINITY} without bounds.
     */
    public double getBoundsMinY()
    {
        return bounds.getMinY();
    }

    /**
     * Returns the right edge of the bounds.
     *
     * @return The edge, in meters, {@link Double#POSITIVE_INFINITY} without bounds.
     */
    public double getBoundsMaxX()
    {
        return bounds.getMaxX();
    }

    /**
     * Returns the top edge of the bounds.
     *
     * @return The edge, in meters, Y up, {@link Double#POSITIVE_INFINITY} without bounds.
     */
    public double getBoundsMaxY()
    {
        return bounds.getMaxY();
    }

    /**
     * Advances the follow, then the zoom animation, then the bounds clamp, then the shake, by one update step: called
     * by the game at the end of each step, after the world's systems and flush, so that the target is sampled where the
     * step left it. Without follow, zoom animation, bounds and shake, it does nothing.
     *
     * <p>
     * The {@linkplain #getFollow() follow} samples the target; if the lookup reports it absent, the follow stops and
     * the camera keeps its position. The followed point is the target plus the follow offset. A point farther than the
     * snap distance is snapped to, without sweep (the position of the step start becomes the point, clamped to the
     * bounds); otherwise the desired center is the center, or the center moved just enough to bring the point back to
     * the edge of the dead zone (the point itself without dead zone), sized on the view of the step start; the center
     * becomes the desired center when the time constant is {@code 0}, or moves by {@code (desired - center) * (1 -
     * exp(-stepSeconds / timeConstant))}, so the same still target is reached at the same times whatever the number of
     * steps per second.
     * </p>
     *
     * <p>
     * A running zoom animation then adds the step to its elapsed time: the zoom becomes
     * {@code start + (target - start) * curve(elapsed / duration)}, and the target exactly on the step where the
     * elapsed time reaches the duration (within one nanosecond), which ends the animation. With an anchor and no
     * follow, the center moves so that the anchor keeps its place on the screen at each step.
     * </p>
     *
     * <p>
     * With bounds, the center is then clamped so that the view, at the zoom the step reached, stays inside them, or
     * centered on an axis where the view is at least as large as them (ADR-0034, ADR-0095).
     * </p>
     *
     * <p>
     * A running shake last counts the step and computes its offset from the steps elapsed since it started,
     * {@code steps * stepSeconds}, at a constant step (ADR-0017); it ends, with an offset of {@code 0}, on the step
     * where that time reaches its duration (within one nanosecond). Allocates nothing.
     * </p>
     *
     * @param stepSeconds The duration of the step, in seconds, positive and finite.
     * @throws IllegalArgumentException If the step is not positive and finite, or the resulting position is not
     *             finite; the camera is left unchanged by the failing part.
     * @throws IllegalStateException If the lookup writes a position that is not finite; the camera is left unchanged.
     */
    public void update(double stepSeconds)
    {
        if (!CameraMath.isPositive(stepSeconds))
        {
            throw new IllegalArgumentException("Step not positive and finite: " + stepSeconds);
        }
        final double viewMetersWidth = viewWidth / zoom;
        if (follow.step(x, y, viewMetersWidth, viewMetersWidth * frameHeight / frameWidth, stepSeconds))
        {
            setPosition(follow.getNextX(), follow.getNextY());
        }
        stepZoom(stepSeconds);
        clampToBounds();
        if (follow.isCut())
        {
            capturePosition();
        }
        shake.update(stepSeconds);
    }

    /**
     * Jumps to the followed point (the target plus the follow offset) now, without sweep, ignoring the dead zone: the
     * center becomes that point, clamped to the bounds, also the position of the step start, for a teleport of the
     * target; the zoom is not captured, so an animated zoom stays smooth. Samples the target at the call, so it is
     * called once the target is in place, after the world's flush. Stops the follow if the lookup reports the target
     * absent; does nothing if the camera does not follow. Allocates nothing.
     *
     * @throws IllegalArgumentException If the point is not finite (an offset overflowing); the camera is left
     *             unchanged.
     * @throws IllegalStateException If the lookup writes a position that is not finite; the camera is left unchanged.
     */
    public void snap()
    {
        if (follow.locate())
        {
            setPosition(follow.getPointX(), follow.getPointY());
            clampToBounds();
            capturePosition();
        }
    }

    /**
     * Sets the zoom immediately, clamped to the zoom range, pivoting on the center; shown whole from the next frame,
     * not interpolated. Stops a running zoom animation.
     *
     * @param zoom The zoom, positive and finite: {@code 2} shows the world twice as large.
     * @throws IllegalArgumentException If the zoom is not positive and finite; the camera is left unchanged.
     */
    public void setZoom(double zoom)
    {
        if (!CameraMath.isPositive(zoom))
        {
            throw new IllegalArgumentException("Zoom not positive and finite: " + zoom);
        }
        this.zoom = Math.clamp(zoom, zoomMin, zoomMax);
        previousZoom = this.zoom;
        animation.stop();
    }

    /**
     * Animates the zoom towards a target over a duration with the {@linkplain #DEFAULT_ZOOM_CURVE default curve},
     * pivoting on the center. See {@link #zoomTo(double, double, ZoomCurve)}.
     *
     * @param target The target zoom, positive and finite, clamped to the zoom range now.
     * @param durationSeconds The duration, in seconds, zero or positive and finite: {@code 0} zooms at once.
     * @throws IllegalArgumentException If the target is not positive and finite or the duration is negative or not
     *             finite; the camera is left unchanged.
     */
    public void zoomTo(double target, double durationSeconds)
    {
        zoomTo(target, durationSeconds, DEFAULT_ZOOM_CURVE);
    }

    /**
     * Animates the zoom towards a target over a duration with a curve, pivoting on the center. The target is clamped
     * to the zoom range now. The animation starts from the current zoom and replaces a running one; each
     * {@link #update(double)} advances it by its step, and the target is reached on the step where the elapsed time
     * reaches the duration, whatever the number of steps per second. A duration of {@code 0} sets the zoom at once,
     * like {@link #setZoom(double)}: shown whole from the next frame.
     *
     * @param target The target zoom, positive and finite, clamped to the zoom range now.
     * @param durationSeconds The duration, in seconds, zero or positive and finite: {@code 0} zooms at once.
     * @param curve The curve, not {@code null}.
     * @throws IllegalArgumentException If the target is not positive and finite, the duration is negative or not
     *             finite, or the curve is {@code null}; the camera is left unchanged.
     */
    public void zoomTo(double target, double durationSeconds, ZoomCurve curve)
    {
        ZoomAnimation.check(target, durationSeconds, curve);
        request(target, durationSeconds, curve, false, 0.0, 0.0);
    }

    /**
     * Animates the zoom towards a target over a duration with a curve, pivoting on a world anchor: at each step the
     * center moves so that the anchor keeps its place on the screen, {@code center = anchor + (center - anchor) *
     * zoom / newZoom}, for a zoom towards a point. While the camera follows an object, the anchor is ignored and the
     * zoom pivots on the center (ADR-0034); the check is made at each step. Otherwise as
     * {@link #zoomTo(double, double, ZoomCurve)}; a duration of {@code 0} also moves the center of the step start, so
     * that the anchor keeps its place in the frames of the step.
     *
     * @param target The target zoom, positive and finite, clamped to the zoom range now.
     * @param durationSeconds The duration, in seconds, zero or positive and finite: {@code 0} zooms at once.
     * @param curve The curve, not {@code null}.
     * @param anchorX The horizontal coordinate of the anchor, in meters, finite.
     * @param anchorY The vertical coordinate of the anchor, in meters, Y up, finite.
     * @throws IllegalArgumentException If the target is not positive and finite, the duration is negative or not
     *             finite, the curve is {@code null}, a coordinate of the anchor is not finite, or an immediate zoom
     *             moves the center to a position that is not finite; the camera is left unchanged.
     */
    public void zoomTo(double target, double durationSeconds, ZoomCurve curve, double anchorX, double anchorY)
    {
        ZoomAnimation.check(target, durationSeconds, curve);
        if (!Double.isFinite(anchorX) || !Double.isFinite(anchorY))
        {
            throw new IllegalArgumentException("Zoom anchor not finite: " + anchorX + SEPARATOR + anchorY);
        }
        request(target, durationSeconds, curve, true, anchorX, anchorY);
    }

    /**
     * Tells whether a zoom animation runs.
     *
     * @return {@code true} from an animated request until the step that reaches its target.
     */
    public boolean isZooming()
    {
        return animation.isRunning();
    }

    /**
     * Returns the target of the running zoom animation.
     *
     * @return The target, in the zoom range, or the zoom if no animation runs.
     */
    public double getZoomTarget()
    {
        final double value;
        if (animation.isRunning())
        {
            value = animation.getTarget();
        }
        else
        {
            value = zoom;
        }
        return value;
    }

    /**
     * Returns the zoom.
     *
     * @return The zoom, in the zoom range.
     */
    public double getZoom()
    {
        return zoom;
    }

    /**
     * Sets the zoom range and clamps the current zoom to it, shown whole from the next frame. A running animation
     * continues from the clamped zoom to its target clamped to the new range, over its remaining time, with its curve
     * and its pivot.
     *
     * @param min The lowest zoom, positive and finite.
     * @param max The highest zoom, positive and finite, at least {@code min}.
     * @throws IllegalArgumentException If a bound is not positive and finite, or {@code min} is above {@code max}; the
     *             camera is left unchanged.
     */
    public void setZoomRange(double min, double max)
    {
        if (!CameraMath.isPositive(min) || !CameraMath.isPositive(max) || min > max)
        {
            throw new IllegalArgumentException("Zoom range not positive, finite and ordered: " + min + SEPARATOR + max);
        }
        zoomMin = min;
        zoomMax = max;
        zoom = Math.clamp(zoom, min, max);
        previousZoom = Math.clamp(previousZoom, min, max);
        if (animation.isRunning())
        {
            animation.clamp(zoom, min, max);
        }
    }

    /**
     * Returns the lowest zoom.
     *
     * @return The lowest zoom.
     */
    public double getZoomMin()
    {
        return zoomMin;
    }

    /**
     * Returns the highest zoom.
     *
     * @return The highest zoom.
     */
    public double getZoomMax()
    {
        return zoomMax;
    }

    /**
     * Shakes the view: from the next {@link #update(double)}, each step offsets the frames by
     * {@code amplitude * noise * (1 - elapsed / duration)} per axis, in meters, the noise in [-1, 1) changing
     * {@code frequencyHz} times per second, until the step where the elapsed time reaches the duration. The position
     * never changes. If a shake runs, the new one replaces it when its amplitude is at least the
     * {@linkplain #getShakeAmplitude() current amplitude} of the running one, else it is ignored and the running one
     * goes on (ADR-0029). The new shake takes the seed of the camera ({@link #reseed(int)}). Allocates nothing.
     *
     * @param amplitudeMeters The amplitude at the start, in meters, positive and finite; on the screen it follows the
     *            zoom.
     * @param frequencyHz The frequency of the noise, in Hz, positive and finite.
     * @param durationSeconds The duration, in seconds, positive and finite.
     * @throws IllegalArgumentException If a value is not positive and finite; the camera is left unchanged.
     */
    public void shake(double amplitudeMeters, double frequencyHz, double durationSeconds)
    {
        CameraShake.check(amplitudeMeters, frequencyHz, durationSeconds);
        shake.start(amplitudeMeters, frequencyHz, durationSeconds);
    }

    /**
     * Tells whether a shake runs.
     *
     * @return {@code true} from a shake request until the step that reaches its duration.
     */
    public boolean isShaking()
    {
        return shake.isRunning();
    }

    /**
     * Returns the current amplitude of the shake: its amplitude at the start, decayed at the last step.
     *
     * @return The amplitude, in meters, {@code 0} when no shake runs.
     */
    public double getShakeAmplitude()
    {
        return shake.getCurrentAmplitude();
    }

    /**
     * Sets the seed of the shake noise, used from the next {@link #shake(double, double, double)}; a running shake
     * keeps its seed (ADR-0034). Two cameras with the same seed shake the same way.
     *
     * @param seed The seed, any value.
     */
    public void reseed(int seed)
    {
        shake.reseed(seed);
    }

    /**
     * Returns the seed of the next shake.
     *
     * @return The seed, {@link #DEFAULT_SHAKE_SEED} until {@link #reseed(int)}.
     */
    public int getShakeSeed()
    {
        return shake.getSeed();
    }

    /**
     * Returns the scale of the current step: the frame width divided by the view width, multiplied by the zoom
     * (ADR-0014). The frames use the zoom interpolated with {@code alpha} ({@link ViewTransform#scale()}).
     *
     * @return The pixels of the logical frame per meter, zoom included.
     */
    public double getPixelsPerMeter()
    {
        return frameWidth / viewWidth * zoom;
    }

    /**
     * Returns the view transform of a frame, the one of the rendering, from the position, the zoom and the shake
     * offset interpolated with {@code alpha}: the center of the view, shake included, at the center of the logical
     * frame, {@code offsetX = frameWidth / 2 - centerX * scale} and
     * {@code offsetY = frameHeight / 2 + centerY * scale}. Picking ignores the shake with
     * {@link #getViewTransform(double, boolean)}. Reads only; allocates one value.
     *
     * @param alpha The presentation factor of the loop, in [0, 1]: {@code 0} the step start, {@code 1} the current
     *            position.
     * @return The view transform.
     * @throws IllegalArgumentException If {@code alpha} is outside [0, 1], or the transform overflows {@code double}.
     */
    public ViewTransform getViewTransform(double alpha)
    {
        return getViewTransform(alpha, true);
    }

    /**
     * Returns the view transform of a frame, with or without the shake: with it, the transform of the rendering
     * ({@link #getViewTransform(double)}); without it, the transform of picking, whose screen to world conversion
     * ({@link ViewTransform#toWorldX(double)}, {@link ViewTransform#toWorldY(double)}) does not jitter with the shake
     * (REQ-CAM-007, ADR-0029). Without a shake, both are the same. Reads only; allocates one value.
     *
     * @param alpha The presentation factor of the loop, in [0, 1]: {@code 0} the step start, {@code 1} the current
     *            position.
     * @param includeShake {@code true} to offset the view by the shake, {@code false} to ignore it.
     * @return The view transform.
     * @throws IllegalArgumentException If {@code alpha} is outside [0, 1], or the transform overflows {@code double}.
     */
    public ViewTransform getViewTransform(double alpha, boolean includeShake)
    {
        return new ViewTransform(getViewTransformScale(alpha),
                                 getViewTransformOffsetX(alpha, includeShake),
                                 getViewTransformOffsetY(alpha, includeShake));
    }

    /**
     * Returns the scale of the view transform of a frame, {@link ViewTransform#scale()} of
     * {@link #getViewTransform(double)} without the value: the frame width divided by the view width, multiplied by
     * the zoom interpolated with {@code alpha} (ADR-0156). Reads only; allocates nothing.
     *
     * @param alpha The presentation factor of the loop, in [0, 1].
     * @return The pixels of the logical frame per meter.
     * @throws IllegalArgumentException If {@code alpha} is outside [0, 1].
     */
    public double getViewTransformScale(double alpha)
    {
        CameraMath.checkAlpha(alpha);
        return getFrameScale(alpha);
    }

    /**
     * Returns the horizontal offset of the view transform of a frame, {@link ViewTransform#offsetX()} of
     * {@link #getViewTransform(double, boolean)} without the value: {@code frameWidth / 2 - centerX * scale}, so that
     * {@code screenX = worldX * scale + offsetX} (ADR-0156). Unlike the value, it is not checked: a transform that
     * overflows {@code double} gives an infinite or NaN offset. Reads only; allocates nothing.
     *
     * @param alpha The presentation factor of the loop, in [0, 1].
     * @param includeShake {@code true} to offset the view by the shake (rendering), {@code false} to ignore it
     *            (picking).
     * @return The horizontal offset, in pixels of the logical frame.
     * @throws IllegalArgumentException If {@code alpha} is outside [0, 1].
     */
    public double getViewTransformOffsetX(double alpha, boolean includeShake)
    {
        CameraMath.checkAlpha(alpha);
        final double centerX = getFrameCenter(previousX, x, alpha) + (includeShake ? shake.getOffsetX(alpha) : 0.0);
        return frameWidth * HALF - centerX * getFrameScale(alpha);
    }

    /**
     * Returns the vertical offset of the view transform of a frame, {@link ViewTransform#offsetY()} of
     * {@link #getViewTransform(double, boolean)} without the value: {@code frameHeight / 2 + centerY * scale}, so that
     * {@code screenY = offsetY - worldY * scale}, Y down on screen (ADR-0156). Not checked, as
     * {@link #getViewTransformOffsetX(double, boolean)}. Reads only; allocates nothing.
     *
     * @param alpha The presentation factor of the loop, in [0, 1].
     * @param includeShake {@code true} to offset the view by the shake (rendering), {@code false} to ignore it
     *            (picking).
     * @return The vertical offset, in pixels of the logical frame.
     * @throws IllegalArgumentException If {@code alpha} is outside [0, 1].
     */
    public double getViewTransformOffsetY(double alpha, boolean includeShake)
    {
        CameraMath.checkAlpha(alpha);
        final double centerY = getFrameCenter(previousY, y, alpha) + (includeShake ? shake.getOffsetY(alpha) : 0.0);
        return frameHeight * HALF + centerY * getFrameScale(alpha);
    }

    /**
     * Returns the view rectangle of a frame, in meters, from the position, the zoom and the shake offset interpolated
     * with {@code alpha}: the frame size divided by the scale, centered on the position offset by the shake, the area
     * the frame shows. Reads only; allocates one value.
     *
     * @param alpha The presentation factor of the loop, in [0, 1].
     * @return The view rectangle.
     * @throws IllegalArgumentException If {@code alpha} is outside [0, 1], or the rectangle overflows {@code double}.
     */
    public ViewRectangle getViewRectangle(double alpha)
    {
        return new ViewRectangle(getViewRectangleX(alpha),
                                 getViewRectangleY(alpha),
                                 getViewRectangleWidth(alpha),
                                 getViewRectangleHeight(alpha));
    }

    /**
     * Returns the left edge of the view rectangle of a frame, {@link ViewRectangle#x()} of
     * {@link #getViewRectangle(double)} without the value, shake included (ADR-0156). Not checked: a rectangle that
     * overflows {@code double} gives an infinite or NaN edge. Reads only; allocates nothing.
     *
     * @param alpha The presentation factor of the loop, in [0, 1].
     * @return The left edge, in meters.
     * @throws IllegalArgumentException If {@code alpha} is outside [0, 1].
     */
    public double getViewRectangleX(double alpha)
    {
        CameraMath.checkAlpha(alpha);
        final double width = frameWidth / getFrameScale(alpha);
        return getFrameCenter(previousX, x, alpha) + shake.getOffsetX(alpha) - width * HALF;
    }

    /**
     * Returns the bottom edge of the view rectangle of a frame, {@link ViewRectangle#y()} of
     * {@link #getViewRectangle(double)} without the value, shake included (ADR-0156). Not checked, as
     * {@link #getViewRectangleX(double)}. Reads only; allocates nothing.
     *
     * @param alpha The presentation factor of the loop, in [0, 1].
     * @return The bottom edge, in meters, Y up.
     * @throws IllegalArgumentException If {@code alpha} is outside [0, 1].
     */
    public double getViewRectangleY(double alpha)
    {
        CameraMath.checkAlpha(alpha);
        final double height = frameHeight / getFrameScale(alpha);
        return getFrameCenter(previousY, y, alpha) + shake.getOffsetY(alpha) - height * HALF;
    }

    /**
     * Returns the width of the view rectangle of a frame, {@link ViewRectangle#width()} of
     * {@link #getViewRectangle(double)} without the value: the frame width divided by the scale of the frame
     * (ADR-0156). It differs from {@link #getViewWidth()}, the width shown at zoom 1. Reads only; allocates nothing.
     *
     * @param alpha The presentation factor of the loop, in [0, 1].
     * @return The width, in meters.
     * @throws IllegalArgumentException If {@code alpha} is outside [0, 1].
     */
    public double getViewRectangleWidth(double alpha)
    {
        CameraMath.checkAlpha(alpha);
        return frameWidth / getFrameScale(alpha);
    }

    /**
     * Returns the height of the view rectangle of a frame, {@link ViewRectangle#height()} of
     * {@link #getViewRectangle(double)} without the value: the frame height divided by the scale of the frame
     * (ADR-0156). Reads only; allocates nothing.
     *
     * @param alpha The presentation factor of the loop, in [0, 1].
     * @return The height, in meters.
     * @throws IllegalArgumentException If {@code alpha} is outside [0, 1].
     */
    public double getViewRectangleHeight(double alpha)
    {
        CameraMath.checkAlpha(alpha);
        return frameHeight / getFrameScale(alpha);
    }

    /**
     * Returns the left edge of the pixel rectangle of a frame: the left edge of the view in pixels at the camera scale
     * from the world origin, rounded down, {@code floor(centerX * scale - frameWidth / 2)}, the center offset by the
     * shake, saturated to the
     * {@code int} range. With the bottom edge {@link #getPixelY(double)} and the frame size, it is the whole-pixel
     * rectangle that {@code TileMap.render} takes in map pixels (ADR-0087) when the map is at the world origin and its
     * tiles are drawn at the camera scale; a scene subtracts the origin of a map placed elsewhere. Reads only;
     * allocates nothing.
     *
     * @param alpha The presentation factor of the loop, in [0, 1].
     * @return The left edge, in whole pixels.
     * @throws IllegalArgumentException If {@code alpha} is outside [0, 1].
     */
    public int getPixelX(double alpha)
    {
        CameraMath.checkAlpha(alpha);
        final double centerX = getFrameCenter(previousX, x, alpha) + shake.getOffsetX(alpha);
        return (int) Math.floor(centerX * getFrameScale(alpha) - frameWidth * HALF);
    }

    /**
     * Returns the bottom edge of the pixel rectangle of a frame: the bottom edge of the view in pixels at the camera
     * scale from the world origin, Y up, rounded down, {@code floor(centerY * scale - frameHeight / 2)}, saturated to
     * the {@code int} range. See {@link #getPixelX(double)}. Reads only; allocates nothing.
     *
     * @param alpha The presentation factor of the loop, in [0, 1].
     * @return The bottom edge, in whole pixels, Y up.
     * @throws IllegalArgumentException If {@code alpha} is outside [0, 1].
     */
    public int getPixelY(double alpha)
    {
        CameraMath.checkAlpha(alpha);
        final double centerY = getFrameCenter(previousY, y, alpha) + shake.getOffsetY(alpha);
        return (int) Math.floor(centerY * getFrameScale(alpha) - frameHeight * HALF);
    }
}
