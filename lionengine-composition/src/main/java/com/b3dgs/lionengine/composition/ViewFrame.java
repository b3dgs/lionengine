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
package com.b3dgs.lionengine.composition;

import com.b3dgs.lionengine.camera.ViewTransform;
import com.b3dgs.lionengine.render.Viewport;

/**
 * The values of one view for one frame, given to its {@link ViewRenderer}: the rank of the view, the {@code alpha} of
 * the frame, the viewport, the camera's {@link ViewTransform} and its whole-pixel rectangle (REQ-CAM-009, ADR-0029,
 * ADR-0091, ADR-0149).
 *
 * <p>
 * Read-only for the game: each {@link View} owns one frame and rewrites it before each call to its renderer, so a
 * renderer reads it during the call and keeps no reference to it. The transform converts world positions in meters,
 * Y up, to pixels of the view, origin at the top-left of the viewport, Y down: the camera's frame size is the
 * viewport's size, so the positions it gives are relative to the viewport, as the command buffer expects. The
 * whole-pixel rectangle ({@link #getPixelX()}, {@link #getPixelY()}, {@link #getWidth()}, {@link #getHeight()}) is the
 * one {@code TileMap.render} takes for a map at the world origin (ADR-0087). Runtime thread only; allocates nothing.
 * </p>
 *
 * @since 11.0.0
 */
public final class ViewFrame
{
    /** Rank of the view in the views rendered, {@code 0} for a view rendered alone. */
    private int index;
    /** Presentation factor of the frame. */
    private double alpha;
    /** Viewport of the view. */
    private Viewport viewport;
    /** View transform of the frame. */
    private ViewTransform transform;
    /** Left edge of the pixel rectangle. */
    private int pixelX;
    /** Bottom edge of the pixel rectangle, Y up. */
    private int pixelY;

    /**
     * Creates an empty frame, filled by its view before each call to a renderer.
     */
    ViewFrame()
    {
        super();
    }

    /**
     * Fills the frame.
     *
     * @param index The rank of the view.
     * @param alpha The presentation factor.
     * @param viewport The viewport of the view.
     * @param transform The view transform.
     * @param pixelX The left edge of the pixel rectangle.
     * @param pixelY The bottom edge of the pixel rectangle.
     */
    void set(int index, double alpha, Viewport viewport, ViewTransform transform, int pixelX, int pixelY)
    {
        this.index = index;
        this.alpha = alpha;
        this.viewport = viewport;
        this.transform = transform;
        this.pixelX = pixelX;
        this.pixelY = pixelY;
    }

    /**
     * Returns the rank of the view among the views rendered this frame: the index of the view in its {@link Views},
     * {@code 0} for a view rendered alone. A split-screen game uses it to tell which player the view shows.
     *
     * @return The rank, from {@code 0}.
     */
    public int getIndex()
    {
        return index;
    }

    /**
     * Returns the presentation factor of the frame, to interpolate the positions the renderer draws as the camera
     * does (ADR-0017).
     *
     * @return The presentation factor, in [0, 1].
     */
    public double getAlpha()
    {
        return alpha;
    }

    /**
     * Returns the viewport of the view, the one set on the command buffer.
     *
     * @return The viewport, in logical-frame pixels.
     */
    public Viewport getViewport()
    {
        return viewport;
    }

    /**
     * Returns the view transform of the frame, the camera state interpolated with {@link #getAlpha()}, shake
     * included ({@code Camera.getViewTransform(double)}).
     *
     * @return The view transform: world meters to pixels relative to the viewport.
     */
    public ViewTransform getTransform()
    {
        return transform;
    }

    /**
     * Returns the left edge of the whole-pixel rectangle of the frame ({@code Camera.getPixelX(double)}).
     *
     * @return The left edge, in whole pixels from the world origin.
     */
    public int getPixelX()
    {
        return pixelX;
    }

    /**
     * Returns the bottom edge of the whole-pixel rectangle of the frame ({@code Camera.getPixelY(double)}).
     *
     * @return The bottom edge, in whole pixels from the world origin, Y up.
     */
    public int getPixelY()
    {
        return pixelY;
    }

    /**
     * Returns the width of the view, the width of its viewport and of the pixel rectangle.
     *
     * @return The width, in pixels.
     */
    public int getWidth()
    {
        return viewport.width();
    }

    /**
     * Returns the height of the view, the height of its viewport and of the pixel rectangle.
     *
     * @return The height, in pixels.
     */
    public int getHeight()
    {
        return viewport.height();
    }
}
