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
package com.b3dgs.lionengine.composition.view;

import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.render.Viewport;

/**
 * The values of one view for one frame, given to its {@link ViewRenderer}: the rank of the view, the {@code alpha} of
 * the frame, the viewport, the {@link CameraView} that sampled the camera and its whole-pixel rectangle (REQ-CAM-009,
 * ADR-0029, ADR-0091, ADR-0149, ADR-0484).
 *
 * <p>
 * Read-only for the game: each {@link View} owns one frame and rewrites it before each call to its renderer, so a
 * renderer reads it and its camera view during the call and keeps no reference to them. The camera view converts world
 * positions in meters, Y up, to pixels of the view, origin at the top-left of the viewport, Y down: the camera's frame
 * size is the viewport's size, so the positions it gives are relative to the viewport, as the command buffer expects.
 * The whole-pixel rectangle ({@link #getPixelX()}, {@link #getPixelY()}, {@link #getWidth()}, {@link #getHeight()}) is
 * the one {@code TileMap.render} takes for a map at the world origin (ADR-0087), with the margins of the camera view
 * ({@link CameraView#getMarginX()}, {@link CameraView#getMarginY()}) for a camera that may be turned. Runtime thread
 * only; allocates nothing.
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
    /** Reader of the camera of the view. */
    private final CameraView cameraView = new CameraView();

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
     * @param camera The camera of the view, sampled here and not kept.
     * @throws IllegalArgumentException If {@code alpha} is outside [0, 1] or the view of the camera overflows
     *             {@code double}; the frame is left unchanged.
     */
    void set(int index, double alpha, Viewport viewport, Camera camera)
    {
        cameraView.sample(camera, alpha);
        this.index = index;
        this.alpha = alpha;
        this.viewport = viewport;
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
     * Returns the reader of the camera of the view, sampled at {@link #getAlpha()}: the scale, the offsets, the area
     * shown and the conversions between world meters and pixels relative to the viewport, shake included. The same
     * instance at each frame of the view: read during the call of the renderer, neither kept nor sampled again.
     *
     * @return The camera view of the frame.
     */
    public CameraView getCameraView()
    {
        return cameraView;
    }

    /**
     * Returns the left edge of the whole-pixel rectangle of the frame ({@link CameraView#getPixelX()}).
     *
     * @return The left edge, in whole pixels from the world origin.
     */
    public int getPixelX()
    {
        return cameraView.getPixelX();
    }

    /**
     * Returns the bottom edge of the whole-pixel rectangle of the frame ({@link CameraView#getPixelY()}).
     *
     * @return The bottom edge, in whole pixels from the world origin, Y up.
     */
    public int getPixelY()
    {
        return cameraView.getPixelY();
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
