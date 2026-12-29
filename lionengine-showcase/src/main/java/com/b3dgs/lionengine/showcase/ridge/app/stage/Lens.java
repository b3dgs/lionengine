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
package com.b3dgs.lionengine.showcase.ridge.app.stage;

import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Viewport;

/**
 * Where the world is seen in a frame: the camera sampled between two steps, and the zoomed viewport the pictures of the
 * world are drawn in.
 *
 * <p>
 * Three spaces: the world in meters, Y up; the pixels of the map, {@value #PIXELS} for a meter, Y down from the top
 * left corner of the view, in which the pictures are drawn at their own size; the pixels of the frame, Y down, which
 * are those of the map times the zoom.
 * </p>
 */
final class Lens
{
    /** Pixels of a picture for a meter. */
    static final double PIXELS = 32.0;

    /** The camera seen between two steps. */
    private final CameraView view = new CameraView();
    /** The viewport of the world. */
    private Viewport viewport = new Viewport(0, 0, StageCamera.WIDTH, StageCamera.HEIGHT);
    /** Pixels of the frame for a pixel of the map. */
    private double zoom = 1.0;
    /** Left edge of the view, in pixels of the map. */
    private int left;
    /** Top edge of the view, in pixels of the map over the bottom of the world. */
    private int top;

    /**
     * Creates the lens.
     */
    Lens()
    {
        super();
    }

    /**
     * Follows the camera for the frame to draw.
     *
     * @param camera The camera.
     * @param alpha The part of the step drawn, from {@code 0} to {@code 1}.
     */
    void sample(Camera camera, double alpha)
    {
        view.sample(camera, alpha);
        zoom = view.getScale() / PIXELS;
        left = (int) Math.floor(view.getLeft() * PIXELS);
        top = (int) Math.floor((view.getBottom() + view.getHeight()) * PIXELS);
        final float scale = (float) zoom;
        if (Float.compare(scale, viewport.zoom()) != 0)
        {
            viewport = new Viewport(0, 0, StageCamera.WIDTH, StageCamera.HEIGHT, scale);
        }
    }

    /**
     * Draws the next entries in the world, until the viewport is reset.
     *
     * @param commands The render commands.
     */
    void open(CommandBuffer commands)
    {
        commands.setViewport(viewport);
    }

    /**
     * Returns a horizontal place in the viewport.
     *
     * @param x The place in the world, in meters.
     * @return The place, in pixels of the map from the left edge of the view.
     */
    double toMapX(double x)
    {
        return x * PIXELS - left;
    }

    /**
     * Returns a vertical place in the viewport.
     *
     * @param y The place in the world, in meters.
     * @return The place, in pixels of the map from the top edge of the view.
     */
    double toMapY(double y)
    {
        return top - y * PIXELS;
    }

    /**
     * Returns a horizontal place in the frame.
     *
     * @param x The place in the world, in meters.
     * @return The place, in pixels of the frame.
     */
    double toFrameX(double x)
    {
        return toMapX(x) * zoom;
    }

    /**
     * Returns a vertical place in the frame.
     *
     * @param y The place in the world, in meters.
     * @return The place, in pixels of the frame.
     */
    double toFrameY(double y)
    {
        return toMapY(y) * zoom;
    }

    /**
     * Returns the horizontal place in the world of a pixel of the frame.
     *
     * @param frameX The place in the frame, in pixels.
     * @return The place, in meters.
     */
    double toWorldX(double frameX)
    {
        return (frameX / zoom + left) / PIXELS;
    }

    /**
     * Returns the vertical place in the world of a pixel of the frame.
     *
     * @param frameY The place in the frame, in pixels.
     * @return The place, in meters.
     */
    double toWorldY(double frameY)
    {
        return (top - frameY / zoom) / PIXELS;
    }

    /**
     * Returns the horizontal center of the view.
     *
     * @return The place, in meters.
     */
    double getCenterX()
    {
        return view.getLeft() + view.getWidth() / 2.0;
    }

    /**
     * Returns the vertical center of the view.
     *
     * @return The place, in meters.
     */
    double getCenterY()
    {
        return view.getBottom() + view.getHeight() / 2.0;
    }

    /**
     * Returns the left edge of the view.
     *
     * @return The edge, in pixels of the map.
     */
    int getLeft()
    {
        return left;
    }

    /**
     * Returns the top edge of the view.
     *
     * @return The edge, in pixels of the map over the bottom of the world.
     */
    int getTop()
    {
        return top;
    }

    /**
     * Returns the width of the view.
     *
     * @return The width, in pixels of the map.
     */
    int getWidth()
    {
        return (int) Math.ceil(StageCamera.WIDTH / zoom);
    }

    /**
     * Returns the height of the view.
     *
     * @return The height, in pixels of the map.
     */
    int getHeight()
    {
        return (int) Math.ceil(StageCamera.HEIGHT / zoom);
    }

    /**
     * Returns the pixels of the frame for a pixel of the map.
     *
     * @return The zoom, {@code 1} at the closest view.
     */
    double getZoom()
    {
        return zoom;
    }
}
