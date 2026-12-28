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

/**
 * The framing of a {@link Camera}: it keeps several points in view, centered on their box, zooming out when they go
 * apart and back in when they come close (REQ-CAM-011, ADR-0502). For a versus game, a game with several players on one
 * screen, or a fight against a boss.
 *
 * <p>
 * Each camera owns one, reached by {@link Camera#getFraming()}; it is created with the camera and never replaced. The
 * game {@linkplain #start() starts} it once; then, at each update step, before {@link Camera#update(double)}, it
 * {@linkplain #clear() clears} the points and {@linkplain #add(double, double) adds} the current ones.
 * </p>
 *
 * <p>
 * <b>Points.</b> The framing keeps the box of the points added since the last clear, not the points: any number may be
 * added, and they stay until the next clear. One point alone is allowed: the camera then follows it at the highest zoom
 * its margin allows. Without point, the framing keeps running and the camera keeps its position and its zoom.
 * </p>
 *
 * <p>
 * <b>Desired view.</b> The desired center is the center of the box plus the
 * {@linkplain #setOffset(double, double) offset}. The desired zoom is the largest one of the
 * {@linkplain #setZoomRange(double, double) zoom range} at which the view on that center shows the box and its
 * {@linkplain #setMargin(double, double) margin} on both axes; at the lowest zoom, points farther apart leave the view.
 * With {@linkplain CameraBounds bounds}, it is raised to the zoom at which the view is no larger than them, as far as
 * the range allows. The {@linkplain CameraZoom#setRange(double, double) range} of the zoom of the camera applies last.
 * </p>
 *
 * <p>
 * <b>Smoothing.</b> Exponential, independent of the number of steps per second, as for the {@link CameraFollow}: each
 * step moves the center and the zoom by {@code (desired - current) * (1 - exp(-step / timeConstant))}, each with its
 * own time constant, rigid by default. While it is smoothed, the view may be late on fast points: the margin gives them
 * room. {@link Camera#snap()} jumps to the desired center and zoom without sweep. The bounds clamp the center after the
 * framing, and the shake adds its offset after the clamp.
 * </p>
 *
 * <p>
 * <b>With the follow and the zoom.</b> The last one started wins: {@link #start()} stops the follow and a running zoom
 * animation; a follow started, or given a point, stops the framing. While the framing runs, a zoom request still
 * applies: {@link CameraZoom#animate(double, double)} plays to its end while the framing moves the center, then the
 * framing takes the zoom back from there; {@link CameraZoom#set(double)} gives the zoom it goes on from. The anchor of
 * a request is ignored.
 * </p>
 *
 * <p>
 * Not thread-safe: runtime thread only, in the update phase (REQ-LOOP-003). Every setter checks its arguments and
 * leaves the framing unchanged on a refusal; no method allocates except the message of a refusal.
 * </p>
 *
 * @since 11.0.0
 */
public final class CameraFraming
{
    /** Default margin on each axis, in meters: none. */
    public static final double DEFAULT_MARGIN = 0.0;
    /** Default offset on each axis, in meters: none. */
    public static final double DEFAULT_OFFSET = 0.0;
    /** Default lowest zoom: the lowest of the default range of the camera. */
    public static final double DEFAULT_MIN_ZOOM = CameraZoom.DEFAULT_MIN;
    /** Default highest zoom: the world at its size, never closer. */
    public static final double DEFAULT_MAX_ZOOM = CameraZoom.DEFAULT_VALUE;
    /** Default time constant of the center and of the zoom, in seconds: rigid, the desired values at each step. */
    public static final double DEFAULT_TIME_CONSTANT = 0.0;

    /** Half of a size. */
    private static final double HALF = 0.5;

    /** The camera. */
    private final Camera camera;
    /** {@code true} while the framing runs. */
    private boolean active;
    /** Left edge of the box of the points, in meters, {@link Double#POSITIVE_INFINITY} without point. */
    private double minX = Double.POSITIVE_INFINITY;
    /** Bottom edge of the box of the points, in meters, {@link Double#POSITIVE_INFINITY} without point. */
    private double minY = Double.POSITIVE_INFINITY;
    /** Right edge of the box of the points, in meters, {@link Double#NEGATIVE_INFINITY} without point. */
    private double maxX = Double.NEGATIVE_INFINITY;
    /** Top edge of the box of the points, in meters, {@link Double#NEGATIVE_INFINITY} without point. */
    private double maxY = Double.NEGATIVE_INFINITY;
    /** Margin on the left and on the right of the box, in meters. */
    private double marginX = DEFAULT_MARGIN;
    /** Margin under and over the box, in meters. */
    private double marginY = DEFAULT_MARGIN;
    /** Horizontal offset, in meters. */
    private double offsetX = DEFAULT_OFFSET;
    /** Vertical offset, in meters, Y up. */
    private double offsetY = DEFAULT_OFFSET;
    /** Lowest zoom of the framing. */
    private double minZoom = DEFAULT_MIN_ZOOM;
    /** Highest zoom of the framing. */
    private double maxZoom = DEFAULT_MAX_ZOOM;
    /** Time constant of the center, in seconds, {@code 0} for rigid. */
    private double centerTimeConstant = DEFAULT_TIME_CONSTANT;
    /** Time constant of the zoom, in seconds, {@code 0} for rigid. */
    private double zoomTimeConstant = DEFAULT_TIME_CONSTANT;
    /** Horizontal coordinate of the desired center of the last aim, in meters. */
    private double desiredX;
    /** Vertical coordinate of the desired center of the last aim, in meters, Y up. */
    private double desiredY;
    /** Desired zoom of the last aim. */
    private double desiredZoom;

    /**
     * Creates a stopped framing without point. Only the camera creates it.
     *
     * @param camera The camera.
     */
    CameraFraming(Camera camera)
    {
        super();

        this.camera = camera;
    }

    /**
     * Starts the framing: from the next {@link Camera#update(double)}, the center and the zoom move towards those that
     * show the points, from the current ones. Stops the follow, and a running zoom animation at its current zoom. The
     * camera does not move now ({@link Camera#snap()} does it). Does nothing if the framing runs.
     */
    public void start()
    {
        if (!active)
        {
            active = true;
            camera.getFollow().stop();
            camera.getZoom().halt();
        }
    }

    /**
     * Stops the framing; the camera keeps its position and its zoom, and the framing its points and its settings. Does
     * nothing if the framing does not run.
     */
    public void stop()
    {
        active = false;
    }

    /**
     * Tells whether the framing runs, with or without points.
     *
     * @return {@code true} from {@link #start()} until {@link #stop()} or the start of a follow.
     */
    public boolean isActive()
    {
        return active;
    }

    /**
     * Removes every point: called at each update step, before the current ones are added.
     */
    public void clear()
    {
        minX = Double.POSITIVE_INFINITY;
        minY = Double.POSITIVE_INFINITY;
        maxX = Double.NEGATIVE_INFINITY;
        maxY = Double.NEGATIVE_INFINITY;
    }

    /**
     * Adds a point to keep in view, whether the framing runs or not. It counts until {@link #clear()}.
     *
     * @param x The horizontal coordinate of the point, in meters, finite.
     * @param y The vertical coordinate of the point, in meters, Y up, finite.
     * @throws IllegalArgumentException If a coordinate is not finite; the framing is left unchanged.
     */
    public void add(double x, double y)
    {
        Checks.finite(x, y, "Framing point");
        minX = Math.min(minX, x);
        minY = Math.min(minY, y);
        maxX = Math.max(maxX, x);
        maxY = Math.max(maxY, y);
    }

    /**
     * Tells whether the framing has no point: the camera then keeps its position and its zoom.
     *
     * @return {@code true} if no point was added since the last {@link #clear()}.
     */
    public boolean isEmpty()
    {
        return minX > maxX;
    }

    /**
     * Sets the margin: the space the view shows around the box of the points, on each side. Applies from the next
     * {@link Camera#update(double)}.
     *
     * @param x The margin on the left and on the right, in meters, zero or positive and finite.
     * @param y The margin under and over, in meters, zero or positive and finite.
     * @throws IllegalArgumentException If a margin is negative or not finite; the framing is left unchanged.
     */
    public void setMargin(double x, double y)
    {
        Checks.notNegative(x, "Framing horizontal margin");
        Checks.notNegative(y, "Framing vertical margin");
        marginX = x;
        marginY = y;
    }

    /**
     * Returns the horizontal margin.
     *
     * @return The margin on the left and on the right of the box, in meters.
     */
    public double getMarginX()
    {
        return marginX;
    }

    /**
     * Returns the vertical margin.
     *
     * @return The margin under and over the box, in meters.
     */
    public double getMarginY()
    {
        return marginY;
    }

    /**
     * Sets the offset: the vector added to the center of the box to give the desired center, for example to show more
     * sky than ground. The zoom keeps the box and its margin in the view so moved. Applies from the next
     * {@link Camera#update(double)}.
     *
     * @param x The horizontal offset, in meters, finite.
     * @param y The vertical offset, in meters, Y up, finite.
     * @throws IllegalArgumentException If a value is not finite; the framing is left unchanged.
     */
    public void setOffset(double x, double y)
    {
        Checks.finite(x, y, "Framing offset");
        offsetX = x;
        offsetY = y;
    }

    /**
     * Returns the horizontal offset.
     *
     * @return The offset, in meters.
     */
    public double getOffsetX()
    {
        return offsetX;
    }

    /**
     * Returns the vertical offset.
     *
     * @return The offset, in meters, Y up.
     */
    public double getOffsetY()
    {
        return offsetY;
    }

    /**
     * Sets the zoom range of the framing: the desired zoom stays in it, then in the
     * {@linkplain CameraZoom#setRange(double, double) range} of the camera, which wins where they differ. Applies from
     * the next {@link Camera#update(double)}, smoothed: the current zoom does not change now.
     *
     * @param lowest The lowest zoom, reached by points far apart, positive and finite.
     * @param highest The highest zoom, reached by points close together, positive and finite, at least {@code lowest}.
     * @throws IllegalArgumentException If a bound is not positive and finite, or {@code lowest} is above
     *             {@code highest}; the framing is left unchanged.
     */
    public void setZoomRange(double lowest, double highest)
    {
        CameraMath.checkRange(lowest, highest, "Framing zoom range");
        minZoom = lowest;
        maxZoom = highest;
    }

    /**
     * Returns the lowest zoom of the framing.
     *
     * @return The lowest zoom.
     */
    public double getMinZoom()
    {
        return minZoom;
    }

    /**
     * Returns the highest zoom of the framing.
     *
     * @return The highest zoom.
     */
    public double getMaxZoom()
    {
        return maxZoom;
    }

    /**
     * Sets the time constant of the center: the time it takes to cover about 63 % of the distance to a still desired
     * center, whatever the step. Applies from the next {@link Camera#update(double)}.
     *
     * @param seconds The time constant, in seconds, zero or positive and finite: {@code 0} is rigid.
     * @throws IllegalArgumentException If the time constant is negative or not finite; the framing is left unchanged.
     */
    public void setCenterTimeConstant(double seconds)
    {
        Checks.notNegative(seconds, "Framing center time constant");
        centerTimeConstant = seconds;
    }

    /**
     * Returns the time constant of the center.
     *
     * @return The time constant, in seconds, {@code 0} for rigid.
     */
    public double getCenterTimeConstant()
    {
        return centerTimeConstant;
    }

    /**
     * Sets the time constant of the zoom: the time it takes to cover about 63 % of the difference to a still desired
     * zoom, whatever the step. Applies from the next {@link Camera#update(double)}.
     *
     * @param seconds The time constant, in seconds, zero or positive and finite: {@code 0} is rigid.
     * @throws IllegalArgumentException If the time constant is negative or not finite; the framing is left unchanged.
     */
    public void setZoomTimeConstant(double seconds)
    {
        Checks.notNegative(seconds, "Framing zoom time constant");
        zoomTimeConstant = seconds;
    }

    /**
     * Returns the time constant of the zoom.
     *
     * @return The time constant, in seconds, {@code 0} for rigid.
     */
    public double getZoomTimeConstant()
    {
        return zoomTimeConstant;
    }

    /**
     * Computes the desired center and zoom from the points, the view and the bounds of the camera now. The result is
     * read with {@link #getDesiredX()}, {@link #getDesiredY()} and {@link #getDesiredZoom()}.
     *
     * @return {@code true} if the framing runs and has points.
     */
    boolean aim()
    {
        final boolean aimed = active && !isEmpty();
        if (aimed)
        {
            desiredX = minX * HALF + maxX * HALF + offsetX;
            desiredY = minY * HALF + maxY * HALF + offsetY;

            final double viewWidth = camera.getViewWidth();
            final double viewHeight = viewWidth * camera.getFrameHeight() / camera.getFrameWidth();
            final double width = maxX - minX + (marginX + Math.abs(offsetX)) * 2.0;
            final double height = maxY - minY + (marginY + Math.abs(offsetY)) * 2.0;
            // An empty box divides by zero: an infinite zoom, clamped to the highest one.
            // A turned view holds the box of the points when it holds the box of that box turned the other way.
            final CameraRotation rotation = camera.getRotation();
            final double fit = Math.min(viewWidth / rotation.getBoxWidth(width, height),
                                        viewHeight / rotation.getBoxHeight(width, height));
            final double lowest = camera.getBounds().getLowestZoom(rotation.getBoxWidth(viewWidth, viewHeight),
                                                                   rotation.getBoxHeight(viewWidth, viewHeight));
            final double inBounds = Math.max(fit, lowest);
            final CameraZoom zoom = camera.getZoom();
            desiredZoom = Math.clamp(Math.clamp(inBounds, minZoom, maxZoom), zoom.getMin(), zoom.getMax());
        }
        return aimed;
    }

    /**
     * Returns the horizontal coordinate of the desired center of the last {@link #aim()}.
     *
     * @return The coordinate, in meters.
     */
    double getDesiredX()
    {
        return desiredX;
    }

    /**
     * Returns the vertical coordinate of the desired center of the last {@link #aim()}.
     *
     * @return The coordinate, in meters, Y up.
     */
    double getDesiredY()
    {
        return desiredY;
    }

    /**
     * Returns the desired zoom of the last {@link #aim()}.
     *
     * @return The zoom, in the range of the camera.
     */
    double getDesiredZoom()
    {
        return desiredZoom;
    }
}
