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
 * pixels of the logical frame, and the follow of an object with its smoothing (REQ-CAM-001, REQ-CAM-003, REQ-CAM-004,
 * REQ-CAM-005, REQ-CAM-007, REQ-CAM-008, REQ-CAM-009, ADR-0010, ADR-0014, ADR-0029, ADR-0034, ADR-0091, ADR-0092).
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
 * <b>Interpolation.</b> The camera keeps the position of the step start: the game calls {@link #capture()} at the start
 * of each update step, before it moves the camera, and each frame reads the view with the {@code alpha} of the loop
 * (ADR-0017): the center shown is {@code previous + (current - previous) * alpha}. A teleport that must not sweep calls
 * {@link #capture()} again after the move. The zoom, the frame size and the view width are not interpolated: a change
 * shows from the next frame (ADR-0034).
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
 * {@link #setZoomRange(double, double)}; it pivots on the center of the view.
 * </p>
 *
 * <p>
 * <b>Follow.</b> The game sets a {@link FollowLookup} once ({@link #setFollowLookup(FollowLookup)}), then follows an
 * object by its key, the ECS object ID ({@link #follow(long)}), and calls {@link #update(double)} at the end of each
 * update step, after the world's systems and flush: the camera samples the target there and moves its center towards
 * it (REQ-CAM-004). The smoothing is exponential, frame-rate independent: each step moves the center by
 * {@code (target - center) * (1 - exp(-step / timeConstant))}; the time constant is {@link #DEFAULT_TIME_CONSTANT}
 * by default, rigid: the center is the target (REQ-CAM-005). Following another key moves smoothly from the current
 * center; {@link #snap()} jumps to the target without sweep, and a target farther than the snap distance
 * ({@link #setSnapDistance(double)}, off by default) is snapped instead of smoothed. A target the lookup reports
 * absent, for example a removed object, stops the follow and the camera keeps its last position, never an exception.
 * </p>
 *
 * <p>
 * <b>Lifecycle.</b> The state changes in the update phase only; rendering only reads it (REQ-CAM-008, REQ-LOOP-003,
 * REQ-LOOP-006). Several cameras may coexist; none is a singleton. Not thread-safe: runtime thread only. Every setter
 * checks its arguments and leaves the camera unchanged on a refusal; no method allocates except
 * {@link #getViewTransform(double)}, {@link #getViewRectangle(double)} and the message of a refusal.
 * </p>
 *
 * @since 11.0.0
 */
public final class Camera
{
    /** Default zoom: no zoom (ADR-0029). */
    public static final double DEFAULT_ZOOM = 1.0;
    /** Default lowest zoom: a view four times as large (ADR-0029, ADR-0034). */
    public static final double DEFAULT_ZOOM_MIN = 0.25;
    /** Default highest zoom: a view four times as small (ADR-0029, ADR-0034). */
    public static final double DEFAULT_ZOOM_MAX = 4.0;
    /** Default time constant of the follow smoothing, in seconds: rigid, the center is the target (ADR-0029). */
    public static final double DEFAULT_TIME_CONSTANT = 0.0;
    /** Default snap distance, in meters: off, the target is never snapped by its distance (ADR-0029). */
    public static final double DEFAULT_SNAP_DISTANCE = Double.POSITIVE_INFINITY;
    /** Key of no followed object: the invalid ECS object ID (ADR-0074). */
    public static final long NO_TARGET = 0L;

    /** Half of a size. */
    private static final double HALF = 0.5;
    /** Separator of two values in a message. */
    private static final String SEPARATOR = ", ";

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
    /** Position of the followed object, written by the lookup: horizontal then vertical, in meters. */
    private final double[] target = new double[FollowLookup.POSITION_LENGTH];
    /** Lookup of the followed object, {@code null} until set. */
    private FollowLookup lookup;
    /** Key of the followed object, {@link #NO_TARGET} when the camera does not follow. */
    private long followKey;
    /** Time constant of the smoothing, in seconds, {@code 0} for rigid. */
    private double timeConstant;
    /** Snap distance, in meters, positive, infinite when off. */
    private double snapDistance = DEFAULT_SNAP_DISTANCE;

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
        checkFrameSize(frameWidth, frameHeight);
        checkViewWidth(viewWidth);
        this.frameWidth = frameWidth;
        this.frameHeight = frameHeight;
        this.viewWidth = viewWidth;
    }

    /**
     * Checks a frame size.
     *
     * @param width The width, in pixels.
     * @param height The height, in pixels.
     * @throws IllegalArgumentException If a value is below {@code 1}.
     */
    private static void checkFrameSize(int width, int height)
    {
        if (width < 1 || height < 1)
        {
            throw new IllegalArgumentException("Frame size not positive: " + width + SEPARATOR + height);
        }
    }

    /**
     * Checks a view width.
     *
     * @param width The width, in meters.
     * @throws IllegalArgumentException If the width is not positive and finite.
     */
    private static void checkViewWidth(double width)
    {
        if (!isPositive(width))
        {
            throw new IllegalArgumentException("View width not positive and finite: " + width);
        }
    }

    /**
     * Checks a presentation factor.
     *
     * @param alpha The factor.
     * @throws IllegalArgumentException If the factor is outside [0, 1].
     */
    private static void checkAlpha(double alpha)
    {
        if (!(alpha >= 0.0 && alpha <= 1.0))
        {
            throw new IllegalArgumentException("Alpha outside [0, 1]: " + alpha);
        }
    }

    /**
     * Tells whether a value is positive and finite.
     *
     * @param value The value.
     * @return {@code true} if it is positive and finite.
     */
    private static boolean isPositive(double value)
    {
        return value > 0.0 && Double.isFinite(value);
    }

    /**
     * Interpolates between the step start and the current value.
     *
     * @param previous The value at the step start.
     * @param current The current value.
     * @param alpha The presentation factor, in [0, 1].
     * @return The interpolated value.
     */
    private static double interpolate(double previous, double current, double alpha)
    {
        return previous + (current - previous) * alpha;
    }

    /**
     * Samples the followed object into {@link #target}, and stops the follow if the lookup reports it absent.
     *
     * @return {@code true} if the camera follows an object and its position was written.
     * @throws IllegalStateException If the lookup writes a position that is not finite.
     */
    private boolean locateTarget()
    {
        final boolean found = followKey != NO_TARGET && lookup.locate(followKey, target);
        if (!found)
        {
            followKey = NO_TARGET;
        }
        else if (!Double.isFinite(target[0]) || !Double.isFinite(target[1]))
        {
            throw new IllegalStateException("Follow target not finite: " + target[0] + SEPARATOR + target[1]);
        }
        return found;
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
        checkFrameSize(width, height);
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
        checkViewWidth(width);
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
            throw new IllegalArgumentException("Camera position not finite: " + x + SEPARATOR + y);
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
     * Captures the current position as the position of the step start, from which the frames interpolate. Called at
     * the start of each update step, before the camera moves; called after a move, it makes the move a cut without
     * sweep (a teleport).
     */
    public void capture()
    {
        previousX = x;
        previousY = y;
    }

    /**
     * Sets the lookup giving the position of the followed object. A follow in progress keeps its key and uses the new
     * lookup from the next sample.
     *
     * @param lookup The lookup, not {@code null}, kept by the camera.
     * @throws IllegalArgumentException If the lookup is {@code null}; the camera is left unchanged.
     */
    public void setFollowLookup(FollowLookup lookup)
    {
        if (lookup == null)
        {
            throw new IllegalArgumentException("Follow lookup null");
        }
        this.lookup = lookup;
    }

    /**
     * Follows an object, or switches to another one: from the next {@link #update(double)}, the center moves towards
     * its position, smoothly from the current center when the time constant is positive. The camera does not move now.
     *
     * @param key The key of the object, the ECS object ID, not {@link #NO_TARGET}.
     * @throws IllegalArgumentException If the key is {@link #NO_TARGET}; the camera is left unchanged.
     * @throws IllegalStateException If no lookup is set; the camera is left unchanged.
     */
    public void follow(long key)
    {
        if (key == NO_TARGET)
        {
            throw new IllegalArgumentException("Follow key invalid: " + key);
        }
        if (lookup == null)
        {
            throw new IllegalStateException("No follow lookup set");
        }
        followKey = key;
    }

    /**
     * Stops the follow; the camera keeps its position. Does nothing if the camera does not follow.
     */
    public void stopFollow()
    {
        followKey = NO_TARGET;
    }

    /**
     * Tells whether the camera follows an object. It stops following when the lookup reports the object absent.
     *
     * @return {@code true} if it follows an object.
     */
    public boolean isFollowing()
    {
        return followKey != NO_TARGET;
    }

    /**
     * Returns the key of the followed object.
     *
     * @return The key, {@link #NO_TARGET} if the camera does not follow.
     */
    public long getFollowKey()
    {
        return followKey;
    }

    /**
     * Sets the time constant of the follow smoothing: the time the center takes to cover about 63 % of the distance
     * to a still target, whatever the step. Applies from the next {@link #update(double)}.
     *
     * @param seconds The time constant, in seconds, zero or positive and finite: {@code 0} is rigid, the center is the
     *            target.
     * @throws IllegalArgumentException If the time constant is negative or not finite; the camera is left unchanged.
     */
    public void setTimeConstant(double seconds)
    {
        if (!(seconds >= 0.0 && Double.isFinite(seconds)))
        {
            throw new IllegalArgumentException("Time constant not zero or positive and finite: " + seconds);
        }
        timeConstant = seconds;
    }

    /**
     * Returns the time constant of the follow smoothing.
     *
     * @return The time constant, in seconds, {@code 0} for rigid.
     */
    public double getTimeConstant()
    {
        return timeConstant;
    }

    /**
     * Sets the snap distance: at an {@link #update(double)}, a target farther than it from the center is snapped to
     * (as by {@link #snap()}) instead of smoothed. {@link #DEFAULT_SNAP_DISTANCE} turns it off.
     *
     * @param meters The distance, in meters, positive, or {@link Double#POSITIVE_INFINITY} for off.
     * @throws IllegalArgumentException If the distance is not positive (zero, negative or {@code NaN}); the camera is
     *             left unchanged.
     */
    public void setSnapDistance(double meters)
    {
        if (meters <= 0.0 || Double.isNaN(meters))
        {
            throw new IllegalArgumentException("Snap distance not positive: " + meters);
        }
        snapDistance = meters;
    }

    /**
     * Returns the snap distance.
     *
     * @return The distance, in meters, {@link Double#POSITIVE_INFINITY} when off.
     */
    public double getSnapDistance()
    {
        return snapDistance;
    }

    /**
     * Advances the follow by one update step: called by the game at the end of each step, after the world's systems
     * and flush, so that the target is sampled where the step left it. Does nothing if the camera does not follow.
     *
     * <p>
     * The lookup gives the target; if it reports it absent, the follow stops and the camera keeps its position. A
     * target farther than the snap distance is snapped to, without sweep ({@link #capture()} follows the move);
     * otherwise the center becomes the target when the time constant is {@code 0}, or moves by
     * {@code (target - center) * (1 - exp(-stepSeconds / timeConstant))}, so the same still target is reached at the
     * same times whatever the number of steps per second. Allocates nothing.
     * </p>
     *
     * @param stepSeconds The duration of the step, in seconds, positive and finite.
     * @throws IllegalArgumentException If the step is not positive and finite, or the resulting position is not
     *             finite; the camera is left unchanged.
     * @throws IllegalStateException If the lookup writes a position that is not finite; the camera is left unchanged.
     */
    public void update(double stepSeconds)
    {
        if (!isPositive(stepSeconds))
        {
            throw new IllegalArgumentException("Step not positive and finite: " + stepSeconds);
        }
        if (locateTarget())
        {
            final double dx = target[0] - x;
            final double dy = target[1] - y;
            if (dx * dx + dy * dy > snapDistance * snapDistance)
            {
                setPosition(target[0], target[1]);
                capture();
            }
            else if (Double.compare(timeConstant, 0.0) == 0)
            {
                setPosition(target[0], target[1]);
            }
            else
            {
                final double factor = -StrictMath.expm1(-stepSeconds / timeConstant);
                setPosition(x + dx * factor, y + dy * factor);
            }
        }
    }

    /**
     * Jumps to the followed object now, without sweep: the center becomes its position and {@link #capture()} follows,
     * for a teleport of the target. Samples the target at the call, so it is called once the target is in place, after
     * the world's flush. Stops the follow if the lookup reports the target absent; does nothing if the camera does not
     * follow. Allocates nothing.
     *
     * @throws IllegalStateException If the lookup writes a position that is not finite; the camera is left unchanged.
     */
    public void snap()
    {
        if (locateTarget())
        {
            setPosition(target[0], target[1]);
            capture();
        }
    }

    /**
     * Sets the zoom immediately, clamped to the zoom range; shown from the next frame, pivoting on the center.
     *
     * @param zoom The zoom, positive and finite: {@code 2} shows the world twice as large.
     * @throws IllegalArgumentException If the zoom is not positive and finite; the camera is left unchanged.
     */
    public void setZoom(double zoom)
    {
        if (!isPositive(zoom))
        {
            throw new IllegalArgumentException("Zoom not positive and finite: " + zoom);
        }
        this.zoom = Math.clamp(zoom, zoomMin, zoomMax);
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
     * Sets the zoom range and clamps the current zoom to it.
     *
     * @param min The lowest zoom, positive and finite.
     * @param max The highest zoom, positive and finite, at least {@code min}.
     * @throws IllegalArgumentException If a bound is not positive and finite, or {@code min} is above {@code max}; the
     *             camera is left unchanged.
     */
    public void setZoomRange(double min, double max)
    {
        if (!isPositive(min) || !isPositive(max) || min > max)
        {
            throw new IllegalArgumentException("Zoom range not positive, finite and ordered: " + min + SEPARATOR + max);
        }
        zoomMin = min;
        zoomMax = max;
        zoom = Math.clamp(zoom, min, max);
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
     * Returns the scale: the frame width divided by the view width, multiplied by the zoom (ADR-0014).
     *
     * @return The pixels of the logical frame per meter, zoom included.
     */
    public double getPixelsPerMeter()
    {
        return frameWidth / viewWidth * zoom;
    }

    /**
     * Returns the view transform of a frame, from the position interpolated with {@code alpha}: the center of the view
     * at the center of the logical frame, {@code offsetX = frameWidth / 2 - centerX * scale} and
     * {@code offsetY = frameHeight / 2 + centerY * scale}. Reads only; allocates one value.
     *
     * @param alpha The presentation factor of the loop, in [0, 1]: {@code 0} the step start, {@code 1} the current
     *            position.
     * @return The view transform.
     * @throws IllegalArgumentException If {@code alpha} is outside [0, 1], or the transform overflows {@code double}.
     */
    public ViewTransform getViewTransform(double alpha)
    {
        checkAlpha(alpha);
        final double scale = getPixelsPerMeter();
        return new ViewTransform(scale,
                                 frameWidth * HALF - interpolate(previousX, x, alpha) * scale,
                                 frameHeight * HALF + interpolate(previousY, y, alpha) * scale);
    }

    /**
     * Returns the view rectangle of a frame, in meters, from the position interpolated with {@code alpha}: the frame
     * size divided by the scale, centered on the position. Reads only; allocates one value.
     *
     * @param alpha The presentation factor of the loop, in [0, 1].
     * @return The view rectangle.
     * @throws IllegalArgumentException If {@code alpha} is outside [0, 1], or the rectangle overflows {@code double}.
     */
    public ViewRectangle getViewRectangle(double alpha)
    {
        checkAlpha(alpha);
        final double scale = getPixelsPerMeter();
        final double width = frameWidth / scale;
        final double height = frameHeight / scale;
        return new ViewRectangle(interpolate(previousX, x, alpha) - width * HALF,
                                 interpolate(previousY, y, alpha) - height * HALF,
                                 width,
                                 height);
    }

    /**
     * Returns the left edge of the pixel rectangle of a frame: the left edge of the view in pixels at the camera scale
     * from the world origin, rounded down, {@code floor(centerX * scale - frameWidth / 2)}, saturated to the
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
        checkAlpha(alpha);
        return (int) Math.floor(interpolate(previousX, x, alpha) * getPixelsPerMeter() - frameWidth * HALF);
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
        checkAlpha(alpha);
        return (int) Math.floor(interpolate(previousY, y, alpha) * getPixelsPerMeter() - frameHeight * HALF);
    }
}
