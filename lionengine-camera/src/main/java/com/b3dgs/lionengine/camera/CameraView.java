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
 * View of a {@link Camera} read as primitives: the scale, the offsets and the rectangle of a frame, each a
 * {@code double}, without a value per call (REQ-CAM-001, REQ-CAM-007, ADR-0156).
 *
 * <p>
 * {@link Camera#getViewTransform(double)} and {@link Camera#getViewRectangle(double)} create a record at each call,
 * which a runtime without escape analysis (Android) allocates. Code that runs every frame reads the same numbers here:
 * each method returns the same bits as the matching component of the record and allocates nothing.
 * </p>
 *
 * <p>
 * Conversions, in pixels of the logical frame, Y down on screen and Y up in the world (ADR-0461): a frame is drawn at
 * {@link #toScreenX(double, double)} and {@link #toScreenY(double, double)}, shake included, and
 * {@link #toWorldX(double, double)} and {@link #toWorldY(double, double)} are their inverse: what a pixel shows. A
 * pointer aims with {@link #toPickingX(double, double)} and {@link #toPickingY(double, double)}, which ignore the shake
 * so that the aim does not jitter with it (REQ-CAM-007, ADR-0029).
 * </p>
 *
 * <p>
 * Every method takes the presentation factor of the loop, {@code alpha} in [0, 1] ({@code 0} the step start,
 * {@code 1} the current state), and refuses another one. Unlike the records, nothing refuses a view that overflows
 * {@code double}: the value is then infinite or NaN. The methods read only. Obtained with {@link Camera#getView()},
 * the same instance for the life of the camera. Not thread-safe: runtime thread only, as its camera.
 * </p>
 *
 * @since 11.0.0
 */
public final class CameraView
{
    /** Half of a size. */
    private static final double HALF = 0.5;
    /** Name of the argument in the message of a check. */
    private static final String ALPHA_NAME = "Alpha";

    /** The camera. */
    private final Camera camera;

    /**
     * Creates the view of a camera.
     *
     * @param camera The camera.
     */
    CameraView(Camera camera)
    {
        super();

        this.camera = camera;
    }

    /**
     * Returns the scale of a frame, {@link ViewTransform#scale()}: the frame width divided by the view width,
     * multiplied by the zoom interpolated with {@code alpha}.
     *
     * @param alpha The presentation factor of the loop, in [0, 1].
     * @return The pixels of the logical frame per meter.
     * @throws IllegalArgumentException If {@code alpha} is outside [0, 1].
     */
    public double getScale(double alpha)
    {
        Checks.unit(alpha, ALPHA_NAME);
        return camera.getFrameScale(alpha);
    }

    /**
     * Returns the horizontal offset of a frame for the rendering, shake included, {@link ViewTransform#offsetX()} of
     * {@link Camera#getViewTransform(double)}: the horizontal screen position of the world origin.
     *
     * @param alpha The presentation factor of the loop, in [0, 1].
     * @return The horizontal offset, in pixels of the logical frame.
     * @throws IllegalArgumentException If {@code alpha} is outside [0, 1].
     */
    public double getOffsetX(double alpha)
    {
        Checks.unit(alpha, ALPHA_NAME);
        return camera.getFrameWidth() * HALF - camera.getFrameCenterX(alpha, true) * camera.getFrameScale(alpha);
    }

    /**
     * Returns the vertical offset of a frame for the rendering, shake included, {@link ViewTransform#offsetY()} of
     * {@link Camera#getViewTransform(double)}: the vertical screen position of the world origin, from the top.
     *
     * @param alpha The presentation factor of the loop, in [0, 1].
     * @return The vertical offset, in pixels of the logical frame, Y down.
     * @throws IllegalArgumentException If {@code alpha} is outside [0, 1].
     */
    public double getOffsetY(double alpha)
    {
        Checks.unit(alpha, ALPHA_NAME);
        return camera.getFrameHeight() * HALF + camera.getFrameCenterY(alpha, true) * camera.getFrameScale(alpha);
    }

    /**
     * Returns the horizontal offset of a frame for picking, shake ignored, {@link ViewTransform#offsetX()} of
     * {@link Camera#getViewTransform(double, boolean)} without the shake: a screen position converted with it does not
     * jitter while the camera shakes. Without a shake, the same as {@link #getOffsetX(double)}.
     *
     * @param alpha The presentation factor of the loop, in [0, 1].
     * @return The horizontal offset, in pixels of the logical frame.
     * @throws IllegalArgumentException If {@code alpha} is outside [0, 1].
     */
    public double getPickingOffsetX(double alpha)
    {
        Checks.unit(alpha, ALPHA_NAME);
        return camera.getFrameWidth() * HALF - camera.getFrameCenterX(alpha, false) * camera.getFrameScale(alpha);
    }

    /**
     * Returns the vertical offset of a frame for picking, shake ignored, {@link ViewTransform#offsetY()} of
     * {@link Camera#getViewTransform(double, boolean)} without the shake. Without a shake, the same as
     * {@link #getOffsetY(double)}.
     *
     * @param alpha The presentation factor of the loop, in [0, 1].
     * @return The vertical offset, in pixels of the logical frame, Y down.
     * @throws IllegalArgumentException If {@code alpha} is outside [0, 1].
     */
    public double getPickingOffsetY(double alpha)
    {
        Checks.unit(alpha, ALPHA_NAME);
        return camera.getFrameHeight() * HALF + camera.getFrameCenterY(alpha, false) * camera.getFrameScale(alpha);
    }

    /**
     * Returns the left edge of the area a frame shows, shake included, {@link ViewRectangle#x()} of
     * {@link Camera#getViewRectangle(double)}.
     *
     * @param alpha The presentation factor of the loop, in [0, 1].
     * @return The left edge, in meters.
     * @throws IllegalArgumentException If {@code alpha} is outside [0, 1].
     */
    public double getLeft(double alpha)
    {
        Checks.unit(alpha, ALPHA_NAME);
        final double width = camera.getFrameWidth() / camera.getFrameScale(alpha);
        return camera.getFrameCenterX(alpha, true) - width * HALF;
    }

    /**
     * Returns the bottom edge of the area a frame shows, shake included, {@link ViewRectangle#y()} of
     * {@link Camera#getViewRectangle(double)}.
     *
     * @param alpha The presentation factor of the loop, in [0, 1].
     * @return The bottom edge, in meters, Y up.
     * @throws IllegalArgumentException If {@code alpha} is outside [0, 1].
     */
    public double getBottom(double alpha)
    {
        Checks.unit(alpha, ALPHA_NAME);
        final double height = camera.getFrameHeight() / camera.getFrameScale(alpha);
        return camera.getFrameCenterY(alpha, true) - height * HALF;
    }

    /**
     * Returns the width of the area a frame shows, {@link ViewRectangle#width()} of
     * {@link Camera#getViewRectangle(double)}: the frame width divided by the scale of the frame. It differs from
     * {@link Camera#getViewWidth()}, the width shown at zoom 1.
     *
     * @param alpha The presentation factor of the loop, in [0, 1].
     * @return The width, in meters.
     * @throws IllegalArgumentException If {@code alpha} is outside [0, 1].
     */
    public double getWidth(double alpha)
    {
        Checks.unit(alpha, ALPHA_NAME);
        return camera.getFrameWidth() / camera.getFrameScale(alpha);
    }

    /**
     * Returns the height of the area a frame shows, {@link ViewRectangle#height()} of
     * {@link Camera#getViewRectangle(double)}: the frame height divided by the scale of the frame.
     *
     * @param alpha The presentation factor of the loop, in [0, 1].
     * @return The height, in meters.
     * @throws IllegalArgumentException If {@code alpha} is outside [0, 1].
     */
    public double getHeight(double alpha)
    {
        Checks.unit(alpha, ALPHA_NAME);
        return camera.getFrameHeight() / camera.getFrameScale(alpha);
    }

    /**
     * Converts a horizontal world coordinate to the screen, shake included,
     * {@link ViewTransform#toScreenX(double)} of {@link Camera#getViewTransform(double)}.
     *
     * @param worldX The horizontal world coordinate, in meters.
     * @param alpha The presentation factor of the loop, in [0, 1].
     * @return The horizontal screen coordinate, in pixels of the logical frame.
     * @throws IllegalArgumentException If {@code alpha} is outside [0, 1].
     */
    public double toScreenX(double worldX, double alpha)
    {
        return worldX * getScale(alpha) + getOffsetX(alpha);
    }

    /**
     * Converts a vertical world coordinate, Y up, to the screen, Y down, shake included,
     * {@link ViewTransform#toScreenY(double)} of {@link Camera#getViewTransform(double)}.
     *
     * @param worldY The vertical world coordinate, in meters, Y up.
     * @param alpha The presentation factor of the loop, in [0, 1].
     * @return The vertical screen coordinate, in pixels of the logical frame from the top, Y down.
     * @throws IllegalArgumentException If {@code alpha} is outside [0, 1].
     */
    public double toScreenY(double worldY, double alpha)
    {
        return getOffsetY(alpha) - worldY * getScale(alpha);
    }

    /**
     * Converts a horizontal screen coordinate to the world, shake included: the point the frame shows there.
     *
     * @param screenX The horizontal screen coordinate, in pixels of the logical frame.
     * @param alpha The presentation factor of the loop, in [0, 1].
     * @return The horizontal world coordinate, in meters.
     * @throws IllegalArgumentException If {@code alpha} is outside [0, 1].
     * @see #toPickingX(double, double)
     */
    public double toWorldX(double screenX, double alpha)
    {
        return (screenX - getOffsetX(alpha)) / getScale(alpha);
    }

    /**
     * Converts a vertical screen coordinate, Y down, to the world, Y up, shake included: the point the frame shows
     * there.
     *
     * @param screenY The vertical screen coordinate, in pixels of the logical frame from the top, Y down.
     * @param alpha The presentation factor of the loop, in [0, 1].
     * @return The vertical world coordinate, in meters, Y up.
     * @throws IllegalArgumentException If {@code alpha} is outside [0, 1].
     * @see #toPickingY(double, double)
     */
    public double toWorldY(double screenY, double alpha)
    {
        return (getOffsetY(alpha) - screenY) / getScale(alpha);
    }

    /**
     * Converts the horizontal screen coordinate of a pointer to the world, shake ignored, so that the aim does not
     * jitter while the camera shakes. Without a shake, the same as {@link #toWorldX(double, double)}.
     *
     * @param screenX The horizontal screen coordinate, in pixels of the logical frame.
     * @param alpha The presentation factor of the loop, in [0, 1].
     * @return The horizontal world coordinate, in meters.
     * @throws IllegalArgumentException If {@code alpha} is outside [0, 1].
     */
    public double toPickingX(double screenX, double alpha)
    {
        return (screenX - getPickingOffsetX(alpha)) / getScale(alpha);
    }

    /**
     * Converts the vertical screen coordinate of a pointer, Y down, to the world, Y up, shake ignored, so that the aim
     * does not jitter while the camera shakes. Without a shake, the same as {@link #toWorldY(double, double)}.
     *
     * @param screenY The vertical screen coordinate, in pixels of the logical frame from the top, Y down.
     * @param alpha The presentation factor of the loop, in [0, 1].
     * @return The vertical world coordinate, in meters, Y up.
     * @throws IllegalArgumentException If {@code alpha} is outside [0, 1].
     */
    public double toPickingY(double screenY, double alpha)
    {
        return (getPickingOffsetY(alpha) - screenY) / getScale(alpha);
    }
}
