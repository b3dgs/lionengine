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
package com.b3dgs.lionengine.showcase.bog.app;

import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The world as the frame shows it (ADR-0272, "Presentation and camera"): the world is drawn in the rectangle
 * {@code (}{@value #X}{@code , }{@value #Y}{@code )} of {@value #WIDTH} by {@value #HEIGHT} pixels of the logical
 * frame, through a viewport of the command buffer, at {@value #SCALE} pixels a meter; the top bar is the band above it
 * and the side panel the band at its left.
 *
 * <p>
 * The lens takes the whole-pixel rectangle of the camera for a frame or a step, and turns a point of the frame into
 * the world (Y up) and a point of the world into the viewport (Y down), from that same rectangle, so that nothing
 * slides against the tiles.
 * </p>
 */
final class Lens
{
    /** Width of the logical frame, in pixels. */
    static final int FRAME_WIDTH = 640;
    /** Height of the logical frame, in pixels. */
    static final int FRAME_HEIGHT = 360;
    /** Left edge of the world in the frame, in pixels: the width of the side panel. */
    static final int X = 128;
    /** Top edge of the world in the frame, in pixels: the height of the top bar. */
    static final int Y = 12;
    /** Width of the world in the frame, in pixels. */
    static final int WIDTH = 512;
    /** Height of the world in the frame, in pixels. */
    static final int HEIGHT = 348;
    /** Pixels a meter, the size of a tile. */
    static final int SCALE = 16;
    /** Width of the view, in meters. */
    static final double VIEW = (double) WIDTH / SCALE;

    /** Left edge of the view in map pixels. */
    private int pixelX;
    /** Bottom edge of the view in map pixels, Y up. */
    private int pixelY;

    /**
     * Creates the lens, at the corner of the map.
     */
    Lens()
    {
        super();
    }

    /**
     * Takes the place of the camera for a frame or a step.
     *
     * @param camera The camera, of {@value #WIDTH} by {@value #HEIGHT} pixels.
     * @param alpha The presentation factor, {@code 1} for a step.
     */
    void aim(Camera camera, double alpha)
    {
        pixelX = camera.getPixelX(alpha);
        pixelY = camera.getPixelY(alpha);
    }

    /**
     * Tells whether a point of the frame is in the world.
     *
     * @param x The horizontal coordinate, in pixels of the frame.
     * @param y The vertical coordinate, in pixels of the frame, Y down.
     * @return {@code true} if in the rectangle of the world.
     */
    static boolean isInside(double x, double y)
    {
        return x >= X && x < X + WIDTH && y >= Y && y < Y + HEIGHT;
    }

    /**
     * Returns the world coordinate of a point of the frame.
     *
     * @param x The horizontal coordinate, in pixels of the frame.
     * @return The horizontal coordinate in the world, in meters.
     */
    double toWorldX(double x)
    {
        return (pixelX + x - X) / SCALE;
    }

    /**
     * Returns the world coordinate of a point of the frame.
     *
     * @param y The vertical coordinate, in pixels of the frame, Y down.
     * @return The vertical coordinate in the world, in meters, Y up.
     */
    double toWorldY(double y)
    {
        return (pixelY + HEIGHT - (y - Y)) / SCALE;
    }

    /**
     * Returns the pixel of the viewport of a coordinate of the world.
     *
     * @param x The horizontal coordinate, in meters.
     * @return The pixel, from the left edge of the world.
     */
    int toViewX(double x)
    {
        return (int) Math.floor(x * SCALE) - pixelX;
    }

    /**
     * Returns the pixel of the viewport of a coordinate of the world.
     *
     * @param y The vertical coordinate, in meters, Y up.
     * @return The pixel, from the top edge of the world, Y down.
     */
    int toViewY(double y)
    {
        return HEIGHT - ((int) Math.floor(y * SCALE) - pixelY);
    }

    /**
     * Returns the pixel of the viewport of an object between two steps.
     *
     * @param position The position of the object.
     * @param alpha The presentation factor of the frame.
     * @return The pixel, from the left edge of the world.
     */
    int toViewX(Transformable position, double alpha)
    {
        return toViewX(interpolate(position.getPreviousX(), position.getX(), alpha));
    }

    /**
     * Returns the pixel of the viewport of an object between two steps.
     *
     * @param position The position of the object.
     * @param alpha The presentation factor of the frame.
     * @return The pixel, from the top edge of the world, Y down.
     */
    int toViewY(Transformable position, double alpha)
    {
        return toViewY(interpolate(position.getPreviousY(), position.getY(), alpha));
    }

    /**
     * Returns a coordinate between two steps.
     *
     * @param previous The coordinate at the previous step.
     * @param current The coordinate at the current step.
     * @param alpha The presentation factor of the frame.
     * @return The coordinate shown.
     */
    static double interpolate(double previous, double current, double alpha)
    {
        return previous + (current - previous) * alpha;
    }

    /**
     * Tells whether a point of the world is in view.
     *
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     * @return {@code true} if it shows in the world rectangle.
     */
    boolean isInView(double x, double y)
    {
        final double left = (double) pixelX / SCALE;
        final double bottom = (double) pixelY / SCALE;
        return x >= left && x < left + VIEW && y >= bottom && y < bottom + (double) HEIGHT / SCALE;
    }

    /**
     * Returns the left edge of the view.
     *
     * @return The edge, in map pixels.
     */
    int getPixelX()
    {
        return pixelX;
    }

    /**
     * Returns the bottom edge of the view.
     *
     * @return The edge, in map pixels, Y up.
     */
    int getPixelY()
    {
        return pixelY;
    }
}
