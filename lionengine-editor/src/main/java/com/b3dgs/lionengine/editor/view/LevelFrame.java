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
package com.b3dgs.lionengine.editor.view;

import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.render.Viewport;

/**
 * Where a {@link LevelPreview} looks (level-format.md, "Level view", ADR-0387): a {@link Camera} at the scale of the
 * game, its center moved in meters, and what a frame derives from it, computed at each change and kept between frames.
 *
 * <p>
 * A frame is drawn as a game draws a view of its camera ({@code com.b3dgs.lionengine.composition.view.View}): the tile
 * maps and the backgrounds draw the whole-pixel rectangle of the camera ({@link CameraView#getPixelX()},
 * {@link CameraView#getPixelY()}, {@link #getWidth()} by {@link #getHeight()} pixels), the sprites, the emitters and
 * the debug drawing go through the conversions of its {@link CameraView}. The zoom is a {@link Viewport} of the whole
 * logical frame zoomed by a whole factor (ADR-0351): the camera keeps the scale of the game over a frame of the logical
 * frame divided by the zoom, rounded up, which the viewport enlarges; at the zoom {@value LevelPreview#MIN_ZOOM} the
 * camera is the one of a game scene of the logical frame at that scale.
 * </p>
 */
final class LevelFrame
{
    /** Largest distance of the center of the view from the origin, in pixels at the scale of the game. */
    static final int MAX_PIXELS = 0x4000_0000;

    /** The camera of the frame, at the scale of the game. */
    private final Camera camera;
    /** Logical frame width in pixels. */
    private int logicalWidth;
    /** Logical frame height in pixels. */
    private int logicalHeight;
    /** Pixels of the logical frame per meter at the zoom 1: the scale of the game. */
    private final double pixelsPerMeter;
    /** Viewport of the frame, at the zoom. */
    private Viewport viewport;
    /** Reader of the camera, from the world into the plane of the viewport. */
    private final CameraView view = new CameraView();
    /** Width of the frame of the camera: the plane of the viewport, in pixels. */
    private int width;
    /** Height of the frame of the camera: the plane of the viewport, in pixels. */
    private int height;
    /** Whole zoom. */
    private int zoom = LevelPreview.MIN_ZOOM;

    /**
     * Creates the frame, centered on the origin at the zoom {@value LevelPreview#MIN_ZOOM}.
     *
     * @param logicalWidth The logical frame width in pixels, positive.
     * @param logicalHeight The logical frame height in pixels, positive.
     * @param pixelsPerMeter The scale of the game, positive and finite.
     */
    LevelFrame(int logicalWidth, int logicalHeight, double pixelsPerMeter)
    {
        super();

        this.logicalWidth = logicalWidth;
        this.logicalHeight = logicalHeight;
        this.pixelsPerMeter = pixelsPerMeter;
        camera = new Camera(logicalWidth, logicalHeight, logicalWidth / pixelsPerMeter);
        compute();
    }

    /**
     * Moves the center of the view, without a sweep.
     *
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters, Y up.
     * @throws IllegalArgumentException If a coordinate is not finite or past {@value #MAX_PIXELS} pixels from the
     *             origin; the frame is left unchanged.
     */
    void setPosition(double x, double y)
    {
        if (!isInView(x) || !isInView(y))
        {
            throw new IllegalArgumentException("Position out of the view: " + x + ", " + y);
        }
        camera.setPosition(x, y);
        camera.capture();
        compute();
    }

    /**
     * Returns the horizontal coordinate of the center.
     *
     * @return The coordinate, in meters.
     */
    double getX()
    {
        return camera.getX();
    }

    /**
     * Returns the vertical coordinate of the center.
     *
     * @return The coordinate, in meters, Y up.
     */
    double getY()
    {
        return camera.getY();
    }

    /**
     * Sets the zoom, the center kept.
     *
     * @param value The whole zoom, in the range of the view.
     */
    void setZoom(int value)
    {
        zoom = value;
        compute();
    }

    /**
     * Sets the size of the logical frame, the center and the zoom kept.
     *
     * @param newWidth The logical frame width in pixels, positive.
     * @param newHeight The logical frame height in pixels, positive.
     */
    void resize(int newWidth, int newHeight)
    {
        logicalWidth = newWidth;
        logicalHeight = newHeight;
        compute();
    }

    /**
     * Returns the zoom.
     *
     * @return The whole zoom.
     */
    int getZoom()
    {
        return zoom;
    }

    /**
     * Returns the pixels of the logical frame per meter.
     *
     * @return The scale of the game times the zoom.
     */
    double getScale()
    {
        return pixelsPerMeter * zoom;
    }

    /**
     * Returns the viewport of the frame.
     *
     * @return The whole logical frame at the zoom.
     */
    Viewport getViewport()
    {
        return viewport;
    }

    /**
     * Returns the reader of the camera, from the world into the plane of the viewport.
     *
     * @return The view of the camera.
     */
    CameraView getCameraView()
    {
        return view;
    }

    /**
     * Returns the left edge of the whole-pixel rectangle of the camera.
     *
     * @return The left edge, in whole pixels from the world origin.
     */
    int getLeft()
    {
        return view.getPixelX();
    }

    /**
     * Returns the bottom edge of the whole-pixel rectangle of the camera.
     *
     * @return The bottom edge, in whole pixels from the world origin, Y up.
     */
    int getBottom()
    {
        return view.getPixelY();
    }

    /**
     * Returns the width of the whole-pixel rectangle of the camera.
     *
     * @return The logical frame width divided by the zoom, rounded up.
     */
    int getWidth()
    {
        return width;
    }

    /**
     * Returns the height of the whole-pixel rectangle of the camera.
     *
     * @return The logical frame height divided by the zoom, rounded up.
     */
    int getHeight()
    {
        return height;
    }

    /**
     * Converts a horizontal position of the logical frame into meters.
     *
     * @param frameX The position, in logical-frame pixels from the left.
     * @return The position, in meters.
     */
    double toMetersX(double frameX)
    {
        return view.toWorldX(frameX / zoom);
    }

    /**
     * Converts a vertical position of the logical frame into meters.
     *
     * @param frameY The position, in logical-frame pixels from the top.
     * @return The position, in meters, Y up.
     */
    double toMetersY(double frameY)
    {
        return view.toWorldY(frameY / zoom);
    }

    /**
     * Converts a horizontal position in meters into the logical frame.
     *
     * @param metersX The position, in meters.
     * @return The position, in logical-frame pixels from the left.
     */
    double toFrameX(double metersX)
    {
        return view.toScreenX(metersX) * zoom;
    }

    /**
     * Converts a vertical position in meters into the logical frame.
     *
     * @param metersY The position, in meters, Y up.
     * @return The position, in logical-frame pixels from the top.
     */
    double toFrameY(double metersY)
    {
        return view.toScreenY(metersY) * zoom;
    }

    /**
     * Computes what a frame derives from the camera: its frame the logical frame divided by the zoom at the scale of
     * the game, its view, the viewport at the zoom.
     */
    private void compute()
    {
        width = (int) Math.ceil(logicalWidth / (double) zoom);
        height = (int) Math.ceil(logicalHeight / (double) zoom);
        camera.setFrameSize(width, height);
        camera.setViewWidth(width / pixelsPerMeter);
        view.sample(camera, 0.0);
        viewport = new Viewport(0, 0, logicalWidth, logicalHeight, (float) zoom);
    }

    /**
     * Tells whether a coordinate of the center is in the range of the view.
     *
     * @param meters The coordinate, in meters.
     * @return {@code true} if it is finite and at most {@value #MAX_PIXELS} pixels from the origin.
     */
    private boolean isInView(double meters)
    {
        return Double.isFinite(meters) && Math.abs(meters * pixelsPerMeter) <= MAX_PIXELS;
    }
}
