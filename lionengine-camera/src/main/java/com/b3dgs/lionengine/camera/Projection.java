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
 * Projection of a world with depth onto the logical frame: gives a world point {@code (x, y, z)} its place and its
 * scale on screen by one law, so that ordinary 2D sprites and background layers are drawn in perspective
 * (REQ-DEPTH-001, REQ-DEPTH-006, ADR-0250, ADR-0251, ADR-0507).
 *
 * <p>
 * Units and axes (ADR-0013, ADR-0014): the world is in meters, X to the right, Y up and Z away from the viewer, a
 * larger {@code z} being farther; the screen is in pixels of the logical frame, origin at the top left, Y down. The
 * pixels per unit are the frame width divided by the view width, as for a {@link Camera}: the view width is the width
 * of the world the frame shows at the reference depth with a zoom of {@code 1}. A game that thinks in pixels gives
 * its frame width as the view width: one unit is then one pixel at the reference depth.
 * </p>
 *
 * <p>
 * The law. With the camera of the projection at {@code (cameraX, cameraY, cameraZ)} and {@code d = z - cameraZ} the
 * distance of a point:
 * </p>
 * <ul>
 * <li>the point is visible when {@code near < d <= far};</li>
 * <li>its scale is {@code zoom * referenceDepth / d}: the reference depth is the distance at which a sprite is drawn
 * at its authored size, half that distance doubles it;</li>
 * <li>its screen position is {@code vanishingX + (x - cameraX) * scale * pixelsPerUnit} and
 * {@code vanishingY - (y - cameraY) * scale * pixelsPerUnit}, the minus sign being the Y flip between the world and
 * the screen.</li>
 * </ul>
 *
 * <p>
 * The points of a world line parallel to Z are therefore drawn on one screen line through the vanishing point. A
 * point that is not visible has a scale of {@code 0} and is placed on the vanishing point: no caller meets a huge,
 * negative or undefined value, and a sprite given that scale is hidden.
 * </p>
 *
 * <p>
 * Defaults: camera at {@code (0, 0, 0)}, zoom {@link #DEFAULT_ZOOM}, reference depth equal to the view width (a
 * horizontal field of view of about 53 degrees, {@code 2 * atan(viewWidth / (2 * referenceDepth))} in general), near
 * limit at {@link #DEFAULT_NEAR_RATIO} of the view width, far limit at {@link #DEFAULT_FAR_RATIO} view widths,
 * vanishing point at the center of the frame. A scene is drawn by setting the camera each frame and reading the place
 * of its points:
 * </p>
 *
 * <pre>
 * final Projection projection = new Projection(320, 180, 20.0);
 * projection.setCamera(0.0, 1.5, cameraZ);
 * if (projection.isVisible(z))
 * {
 *     final double scale = projection.getScale(z);
 *     sprite.setScale(scale, scale);
 *     sprite.render(commands, projection.toScreenX(x, z), projection.toScreenY(y, z));
 * }
 * </pre>
 *
 * <p>
 * The camera of the projection is a presentation value: the game sets it before drawing a frame, by its coordinates
 * or from a {@link Camera}, whose zoom is that of a lens with {@link #setCamera(Camera, double, double)} and a distance
 * with {@link #setCameraDolly(Camera, double, double)}; the projection keeps no previous state and interpolates
 * nothing. Every refusal is an {@link IllegalArgumentException} and changes nothing. The reads check nothing but what
 * they document: for a visible point, a coordinate that is not finite gives a result that is not finite, and so does a
 * value beyond the range of {@code double}. {@code double} arithmetic only, the same results on every platform; nothing
 * allocates. Not thread-safe: runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class Projection
{
    /** Zoom of a new projection. */
    public static final double DEFAULT_ZOOM = 1.0;
    /** Part of the view width that is the near limit of a new projection: one sixteenth. */
    public static final double DEFAULT_NEAR_RATIO = 0.0625;
    /** Number of view widths that is the far limit of a new projection. */
    public static final double DEFAULT_FAR_RATIO = 64.0;

    /** Half of a size. */
    private static final double HALF = 0.5;

    /** Width of the frame, in pixels. */
    private int frameWidth;
    /** Height of the frame, in pixels. */
    private int frameHeight;
    /** Width of the view at the reference depth and zoom 1, in meters. */
    private double viewWidth;
    /** Pixels of the logical frame per meter at the reference depth and zoom 1. */
    private double pixelsPerUnit;
    /** Distance at which a sprite has its authored size, in meters. */
    private double referenceDepth;
    /** Distance a visible point is beyond, in meters. */
    private double near;
    /** Largest distance of a visible point, in meters. */
    private double far;
    /** Horizontal position of the vanishing point, in pixels. */
    private double vanishingX;
    /** Vertical position of the vanishing point, in pixels, Y down. */
    private double vanishingY;
    /** {@code true} once the game set the vanishing point, which then stays where it is. */
    private boolean vanishingSet;
    /** Zoom. */
    private double zoom = DEFAULT_ZOOM;
    /** Horizontal position of the camera, in meters. */
    private double cameraX;
    /** Vertical position of the camera, in meters, Y up. */
    private double cameraY;
    /** Depth of the camera, in meters. */
    private double cameraZ;
    /** Reader of the 2D camera whose place the projection takes. */
    private final CameraView view = new CameraView();

    /**
     * Creates a projection with its defaults: the camera at the origin, the reference depth equal to the view width,
     * the near limit at {@link #DEFAULT_NEAR_RATIO} of the view width, the far limit at {@link #DEFAULT_FAR_RATIO}
     * view widths and the vanishing point at the center of the frame.
     *
     * @param frameWidth The width of the logical frame, or of the view the projection draws into, in pixels, at
     *            least {@code 1}.
     * @param frameHeight The height of the frame, in pixels, at least {@code 1}.
     * @param viewWidth The width of the world shown by the frame at the reference depth with a zoom of {@code 1}, in
     *            meters, positive and finite.
     * @throws IllegalArgumentException If a frame size is below {@code 1}, the view width is not positive and finite,
     *             or it is so small that the pixels per unit are not finite or so large that the default far limit is
     *             not.
     */
    public Projection(int frameWidth, int frameHeight, double viewWidth)
    {
        super();
        pixelsPerUnit = checkFrame(frameWidth, frameHeight, viewWidth);
        this.frameWidth = frameWidth;
        this.frameHeight = frameHeight;
        this.viewWidth = viewWidth;
        referenceDepth = viewWidth;
        near = viewWidth * DEFAULT_NEAR_RATIO;
        far = viewWidth * DEFAULT_FAR_RATIO;
        vanishingX = frameWidth * HALF;
        vanishingY = frameHeight * HALF;
    }

    /**
     * Checks a frame and the width of the world it shows.
     *
     * @param width The width of the frame, in pixels.
     * @param height The height of the frame, in pixels.
     * @param viewWidth The view width, in meters.
     * @return The pixels per unit, positive and finite.
     * @throws IllegalArgumentException If a value is refused.
     */
    private static double checkFrame(int width, int height, double viewWidth)
    {
        Checks.positive(width, height, "Frame size");
        Checks.positive(viewWidth, "View width");
        final double scale = width / viewWidth;
        if (!(CameraMath.isPositive(scale) && CameraMath.isPositive(viewWidth * DEFAULT_FAR_RATIO)))
        {
            throw new IllegalArgumentException("View width out of range: " + viewWidth);
        }
        return scale;
    }

    /**
     * Changes the frame the projection draws into and the width of the world it shows, when the viewport of a view
     * changes: a split screen, a wide frame (ADR-0461). The pixels per unit follow, and the vanishing point goes to
     * the center of the new frame, unless the game set it with {@link #setVanishingPoint(double, double)}. The
     * reference depth, the limits of the visible distances, the zoom and the camera are kept: they are of the world.
     * Allocates nothing.
     *
     * @param width The width of the frame, in pixels, at least {@code 1}.
     * @param height The height of the frame, in pixels, at least {@code 1}.
     * @param viewWidth The width of the world shown by the frame at the reference depth with a zoom of {@code 1}, in
     *            meters, positive and finite.
     * @throws IllegalArgumentException If a value is refused, as by the constructor; nothing is changed.
     */
    public void setFrame(int width, int height, double viewWidth)
    {
        pixelsPerUnit = checkFrame(width, height, viewWidth);
        frameWidth = width;
        frameHeight = height;
        this.viewWidth = viewWidth;
        if (!vanishingSet)
        {
            vanishingX = width * HALF;
            vanishingY = height * HALF;
        }
    }

    /**
     * Returns the width of the frame.
     *
     * @return The width, in pixels.
     */
    public int getFrameWidth()
    {
        return frameWidth;
    }

    /**
     * Returns the height of the frame.
     *
     * @return The height, in pixels.
     */
    public int getFrameHeight()
    {
        return frameHeight;
    }

    /**
     * Returns the width of the world shown by the frame at the reference depth with a zoom of {@code 1}.
     *
     * @return The view width, in meters.
     */
    public double getViewWidth()
    {
        return viewWidth;
    }

    /**
     * Returns the pixels per unit: the frame width divided by the view width, the size in pixels of one meter at the
     * reference depth with a zoom of {@code 1} (ADR-0014).
     *
     * @return The pixels of the logical frame per meter, positive.
     */
    public double getPixelsPerUnit()
    {
        return pixelsPerUnit;
    }

    /**
     * Sets the reference depth: the distance from the camera at which a sprite is drawn at its authored size. A
     * shorter one widens the field of view, {@code 2 * atan(viewWidth / (2 * referenceDepth))}. The limits do not move
     * with it.
     *
     * @param depth The distance, in meters, positive and finite.
     * @throws IllegalArgumentException If the distance is not positive and finite; nothing is changed.
     */
    public void setReferenceDepth(double depth)
    {
        Checks.positive(depth, "Reference depth");
        referenceDepth = depth;
    }

    /**
     * Returns the reference depth.
     *
     * @return The distance at which a sprite has its authored size, in meters; the view width by default.
     */
    public double getReferenceDepth()
    {
        return referenceDepth;
    }

    /**
     * Sets the limits of the visible distances: a point is visible when its distance is beyond the near limit and at
     * most the far limit.
     *
     * @param near The near limit, in meters, positive and finite.
     * @param far The far limit, in meters, finite and above the near limit.
     * @throws IllegalArgumentException If the near limit is not positive and finite, or the far limit is not finite
     *             or not above it; nothing is changed.
     */
    public void setRange(double near, double far)
    {
        if (!(CameraMath.isPositive(near) && Double.isFinite(far) && near < far))
        {
            throw new IllegalArgumentException("Range not positive, finite and ordered: "
                                               + near
                                               + CameraMath.SEPARATOR
                                               + far);
        }
        this.near = near;
        this.far = far;
    }

    /**
     * Returns the near limit.
     *
     * @return The distance a visible point is beyond, in meters; {@link #DEFAULT_NEAR_RATIO} of the view width by
     *         default.
     */
    public double getNear()
    {
        return near;
    }

    /**
     * Returns the far limit.
     *
     * @return The largest distance of a visible point, in meters; {@link #DEFAULT_FAR_RATIO} view widths by default.
     */
    public double getFar()
    {
        return far;
    }

    /**
     * Sets the vanishing point: where the points infinitely far are drawn, and the screen position of the camera axis.
     * It may lie outside the frame, for a horizon above the screen.
     *
     * @param x The horizontal position, in pixels of the logical frame, finite.
     * @param y The vertical position, in pixels of the logical frame from the top, Y down, finite.
     * @throws IllegalArgumentException If a value is not finite; nothing is changed.
     */
    public void setVanishingPoint(double x, double y)
    {
        Checks.finite(x, y, "Vanishing point");
        vanishingX = x;
        vanishingY = y;
        vanishingSet = true;
    }

    /**
     * Returns the horizontal position of the vanishing point.
     *
     * @return The position, in pixels of the logical frame; half the frame width by default.
     */
    public double getVanishingX()
    {
        return vanishingX;
    }

    /**
     * Returns the vertical position of the vanishing point.
     *
     * @return The position, in pixels of the logical frame from the top, Y down; half the frame height by default.
     */
    public double getVanishingY()
    {
        return vanishingY;
    }

    /**
     * Sets the zoom: a multiplier of every scale, {@code 2} drawing everything twice as large about the vanishing
     * point, as the zoom of a {@link Camera} (ADR-0029). The limits are distances and do not change with it.
     *
     * @param zoom The zoom, positive and finite.
     * @throws IllegalArgumentException If the zoom is not positive and finite; nothing is changed.
     */
    public void setZoom(double zoom)
    {
        Checks.positive(zoom, "Zoom");
        this.zoom = zoom;
    }

    /**
     * Returns the zoom.
     *
     * @return The zoom, {@link #DEFAULT_ZOOM} by default.
     */
    public double getZoom()
    {
        return zoom;
    }

    /**
     * Sets the camera of the projection: the world point the view looks from, along +Z.
     *
     * @param x The horizontal position, in meters, finite.
     * @param y The vertical position, in meters, Y up, finite.
     * @param z The depth, in meters, finite.
     * @throws IllegalArgumentException If a value is not finite; nothing is changed.
     */
    public void setCamera(double x, double y, double z)
    {
        checkCamera(x, y, z);
        cameraX = x;
        cameraY = y;
        cameraZ = z;
    }

    /**
     * Takes the camera of the projection from a 2D camera, for one frame: the center of its view interpolated with
     * {@code alpha}, its shake included as in its {@link CameraView} (ADR-0029), and its zoom, the scale of its view
     * divided by {@link #getPixelsPerUnit()}. With the vanishing point at the center of the frame of that camera, a
     * point at the reference depth is then drawn where {@link CameraView#toScreenX(double)} draws it, so that a
     * flat scene and a scene in depth line up on that plane.
     *
     * <p>
     * The zoom is that of a lens: every scale is multiplied by it, that of the far things as much as that of the near
     * ones. {@link #setCameraDolly(Camera, double, double)} moves the camera along Z instead.
     * </p>
     *
     * <p>
     * The camera is read during the call and not kept: call it each frame, before drawing. It replaces the zoom set
     * with {@link #setZoom(double)} and does not move the vanishing point. Allocates nothing.
     * </p>
     *
     * <p>
     * The shake is part of the position taken, as the rendering wants: a screen position converted back with
     * {@link #toWorldX(double, double)} or {@link #toWorldY(double, double)} then moves with the shake. To pick without
     * it, as {@link CameraView#toPickingX(double)} does in 2D, set the camera of the projection by its
     * coordinates with {@link #setCamera(double, double, double)}, from the center of the view without the shake.
     * </p>
     *
     * @param camera The 2D camera, of the frame of the projection ({@link #setFrame(int, int, double)}).
     * @param alpha The presentation factor of the loop, in [0, 1].
     * @param z The depth of the camera of the projection, in meters, finite.
     * @throws IllegalArgumentException If the camera is {@code null} or of another frame size, {@code alpha} is outside
     *             [0, 1], the depth is not finite, the view of the camera overflows {@code double}, or its scale gives
     *             a zoom that is not positive and finite; nothing is changed.
     */
    public void setCamera(Camera camera, double alpha, double z)
    {
        final double cameraZoom = sample(camera, alpha);
        setCamera(view.getCenterX(), view.getCenterY(), z);
        zoom = cameraZoom;
    }

    /**
     * Takes the camera of the projection from a 2D camera, for one frame, its zoom as a distance: the camera pulls back
     * along Z when the 2D camera zooms out and moves forward when it zooms in, as a film camera on its dolly, where
     * {@link #setCamera(Camera, double, double)} changes the lens (REQ-DEPTH-006, ADR-0507).
     *
     * <p>
     * With {@code zoom} the scale of the view of the camera divided by {@link #getPixelsPerUnit()}, as that other call
     * reads it, the camera of the projection is at the same center, the shake included, at the depth
     * </p>
     *
     * <pre>
     * z + (referenceDepth - referenceDepth / zoom)
     * </pre>
     *
     * <p>
     * and the zoom of the projection is {@link #DEFAULT_ZOOM}. The plane at the world depth {@code z + referenceDepth},
     * the one a flat scene lines up with, is therefore at the distance {@code referenceDepth / zoom} and drawn
     * as with the other call, at the scale {@code zoom}, up to the rounding of {@code double} arithmetic; what is
     * farther changes less than it, all the less as it is far, and what is nearer changes more. With a zoom of
     * {@code 1} both calls do the same.
     * </p>
     *
     * <p>
     * The limits stay distances from the camera, which moves: pulled back, it shows nearer things and loses those that
     * pass the far limit; moved forward, it loses those that come under the near limit. The plane itself is seen while
     * {@code near < referenceDepth / zoom <= far}, for a zoom from {@code 1 / 64} to less than {@code 16} by default.
     * What is drawn at a distance from the camera keeps its scale and its parallax whatever the zoom; what stands at a
     * world depth is at {@link #getDistance(double)}.
     * </p>
     *
     * <p>
     * The camera is read during the call and not kept: call it each frame, before drawing. It replaces the zoom set
     * with {@link #setZoom(double)}, reads the reference depth of the moment and moves neither it, the limits nor the
     * vanishing point. A game that wants another height for the eye sets the coordinates again with
     * {@link #setCamera(double, double, double)}, which keeps the zoom. Allocates nothing.
     * </p>
     *
     * @param camera The 2D camera, of the frame of the projection ({@link #setFrame(int, int, double)}).
     * @param alpha The presentation factor of the loop, in [0, 1].
     * @param z The depth of the camera of the projection at a zoom of {@code 1}, in meters, finite.
     * @throws IllegalArgumentException If the camera is {@code null} or of another frame size, {@code alpha} is outside
     *             [0, 1], the depth or the one it gives is not finite, the view of the camera overflows
     *             {@code double}, or its scale gives a zoom that is not positive and finite; nothing is changed.
     */
    public void setCameraDolly(Camera camera, double alpha, double z)
    {
        final double cameraZoom = sample(camera, alpha);
        // In this order, a zoom of 1 gives z to the bit.
        setCamera(view.getCenterX(), view.getCenterY(), z + (referenceDepth - referenceDepth / cameraZoom));
        zoom = DEFAULT_ZOOM;
    }

    /**
     * Reads a 2D camera for a frame into the view.
     *
     * @param camera The 2D camera.
     * @param alpha The presentation factor of the loop, in [0, 1].
     * @return Its zoom for this projection: the scale of its view divided by the pixels per unit, positive and finite.
     * @throws IllegalArgumentException If the camera, its frame size, its view, its scale or {@code alpha} is refused.
     */
    private double sample(Camera camera, double alpha)
    {
        Checks.notNull(camera, "Camera");
        if (camera.getFrameWidth() != frameWidth || camera.getFrameHeight() != frameHeight)
        {
            throw new IllegalArgumentException("Camera of another frame: "
                                               + camera.getFrameWidth()
                                               + CameraMath.SEPARATOR
                                               + camera.getFrameHeight()
                                               + ", expected "
                                               + frameWidth
                                               + CameraMath.SEPARATOR
                                               + frameHeight);
        }
        view.sample(camera, alpha);
        final double cameraZoom = view.getScale() / pixelsPerUnit;
        if (!CameraMath.isPositive(cameraZoom))
        {
            throw new IllegalArgumentException("Camera scale not positive and finite: " + view.getScale());
        }
        return cameraZoom;
    }

    /**
     * Returns the horizontal position of the camera of the projection.
     *
     * @return The position, in meters; {@code 0} by default.
     */
    public double getCameraX()
    {
        return cameraX;
    }

    /**
     * Returns the vertical position of the camera of the projection.
     *
     * @return The position, in meters, Y up; {@code 0} by default.
     */
    public double getCameraY()
    {
        return cameraY;
    }

    /**
     * Returns the depth of the camera of the projection.
     *
     * @return The depth, in meters; {@code 0} by default.
     */
    public double getCameraZ()
    {
        return cameraZ;
    }

    /**
     * Returns the distance of a world depth from the camera: positive in front of it.
     *
     * @param z The world depth, in meters.
     * @return The distance {@code z - cameraZ}, in meters.
     */
    public double getDistance(double z)
    {
        return z - cameraZ;
    }

    /**
     * Tells whether a point at a world depth is visible: beyond the near limit and at most at the far limit.
     *
     * @param z The world depth, in meters.
     * @return {@code true} if {@code near < z - cameraZ <= far}; {@code false} for a depth that is not a number.
     */
    public boolean isVisible(double z)
    {
        final double distance = z - cameraZ;
        return distance > near && distance <= far;
    }

    /**
     * Returns the scale of a point at a world depth: {@code 1} at the reference depth with a zoom of {@code 1}, twice
     * as much at half that distance.
     *
     * @param z The world depth, in meters.
     * @return {@code zoom * referenceDepth / (z - cameraZ)} when the depth is visible, {@code 0} otherwise.
     */
    public double getScale(double z)
    {
        final double distance = z - cameraZ;
        final double scale;
        if (distance > near && distance <= far)
        {
            scale = zoom * referenceDepth / distance;
        }
        else
        {
            scale = 0.0;
        }
        return scale;
    }

    /**
     * Returns the scale at a distance from the camera, whatever the limits: for what stays at a constant distance,
     * such as a background layer, which follows the camera by that factor.
     *
     * @param distance The distance from the camera, in meters, positive; an infinite one gives {@code 0}.
     * @return {@code zoom * referenceDepth / distance}.
     * @throws IllegalArgumentException If the distance is not positive.
     */
    public double getScaleAtDistance(double distance)
    {
        if (Double.isNaN(distance) || distance <= 0.0)
        {
            throw new IllegalArgumentException("Distance not positive: " + distance);
        }
        return zoom * referenceDepth / distance;
    }

    /**
     * Returns the horizontal screen position of a world point.
     *
     * @param x The horizontal position of the point, in meters.
     * @param z The depth of the point, in meters.
     * @return {@code vanishingX + (x - cameraX) * getScale(z) * pixelsPerUnit}, in pixels of the logical frame: the
     *         vanishing point when the depth is not visible, whatever {@code x}.
     */
    public double toScreenX(double x, double z)
    {
        return vanishingX + screenOffset(x - cameraX, z);
    }

    /**
     * Returns the vertical screen position of a world point.
     *
     * @param y The vertical position of the point, in meters, Y up.
     * @param z The depth of the point, in meters.
     * @return {@code vanishingY - (y - cameraY) * getScale(z) * pixelsPerUnit}, in pixels of the logical frame from
     *         the top, Y down: the vanishing point when the depth is not visible, whatever {@code y}.
     */
    public double toScreenY(double y, double z)
    {
        return vanishingY - screenOffset(y - cameraY, z);
    }

    /**
     * Returns the horizontal world position shown at a screen position, for a point at a world depth: the inverse of
     * {@link #toScreenX(double, double)}, exact up to the rounding of {@code double} arithmetic.
     *
     * @param screenX The horizontal screen position, in pixels of the logical frame.
     * @param z The depth of the point, in meters, visible.
     * @return {@code cameraX + (screenX - vanishingX) / (getScale(z) * pixelsPerUnit)}, in meters.
     * @throws IllegalArgumentException If the depth is not visible.
     */
    public double toWorldX(double screenX, double z)
    {
        return cameraX + (screenX - vanishingX) / (visibleScale(z) * pixelsPerUnit);
    }

    /**
     * Returns the vertical world position shown at a screen position, for a point at a world depth: the inverse of
     * {@link #toScreenY(double, double)}, exact up to the rounding of {@code double} arithmetic.
     *
     * @param screenY The vertical screen position, in pixels of the logical frame from the top, Y down.
     * @param z The depth of the point, in meters, visible.
     * @return {@code cameraY - (screenY - vanishingY) / (getScale(z) * pixelsPerUnit)}, in meters, Y up.
     * @throws IllegalArgumentException If the depth is not visible.
     */
    public double toWorldY(double screenY, double z)
    {
        return cameraY - (screenY - vanishingY) / (visibleScale(z) * pixelsPerUnit);
    }

    /**
     * Returns the offset of a point from the vanishing point, along one axis.
     *
     * @param delta The position of the point relative to the camera along the axis, in meters.
     * @param z The depth of the point, in meters.
     * @return {@code delta * getScale(z) * pixelsPerUnit}, in pixels; {@code 0} when the depth is not visible,
     *         whatever the position, a value that is not a number included.
     */
    private double screenOffset(double delta, double z)
    {
        final double offset;
        if (isVisible(z))
        {
            offset = delta * getScale(z) * pixelsPerUnit;
        }
        else
        {
            offset = 0.0;
        }
        return offset;
    }

    /**
     * Returns the scale of a visible depth.
     *
     * @param z The world depth, in meters.
     * @return The scale, positive.
     * @throws IllegalArgumentException If the depth is not visible.
     */
    private double visibleScale(double z)
    {
        if (!isVisible(z))
        {
            throw new IllegalArgumentException("Depth not visible: " + z);
        }
        return zoom * referenceDepth / (z - cameraZ);
    }

    /**
     * Checks a camera position.
     *
     * @param x The horizontal position.
     * @param y The vertical position.
     * @param z The depth.
     * @throws IllegalArgumentException If a value is not finite.
     */
    private static void checkCamera(double x, double y, double z)
    {
        if (!(Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z)))
        {
            throw new IllegalArgumentException("Camera position not finite: "
                                               + x
                                               + CameraMath.SEPARATOR
                                               + y
                                               + CameraMath.SEPARATOR
                                               + z);
        }
    }
}
