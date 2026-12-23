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
import com.b3dgs.lionengine.showcase.bog.Level;

/**
 * The scroll of the view (ADR-0272, "Presentation and camera"): the camera moves at {@value #SPEED} m/s by the keys of
 * the scroll and while the pointer is inside the frame within {@value #EDGE} pixels of one of its edges, bounded by the
 * map; a point may also center it. The direction of an edge scroll gives the scroll arrow of the cursor. Played by
 * touch, the edges do not scroll and a finger drags the view instead ({@link #drag(double, double)}, ADR-0290).
 */
final class Scroll
{
    /** Speed of the scroll, in meters per second. */
    static final double SPEED = 20.0;
    /** Distance of the pointer to an edge of the frame that scrolls, in pixels. */
    static final int EDGE = 3;
    /** No direction. */
    static final int NONE = -1;
    /** The directions from north clockwise, by the signs of the scroll: index {@code (y + 1) * 3 + x + 1}. */
    private static final int[] DIRECTIONS =
    {
        5, 4, 3, 6, NONE, 2, 7, 0, 1
    };

    /** The camera. */
    private final Camera camera;
    /** The direction of the last edge scroll, {@link #NONE} if none. */
    private int direction = NONE;

    /**
     * Creates the scroll and its camera, of the size of the world in the frame, bounded by the map.
     */
    Scroll()
    {
        camera = new Camera(Lens.WIDTH, Lens.HEIGHT, Lens.VIEW);
        camera.getBounds().set(0.0, 0.0, Level.SIZE, Level.SIZE);
    }

    /**
     * Returns the camera.
     *
     * @return The camera, of {@value Lens#WIDTH} by {@value Lens#HEIGHT} pixels and a view of {@value Lens#VIEW} m.
     */
    Camera getCamera()
    {
        return camera;
    }

    /**
     * Returns the sign of the scroll of a coordinate of the pointer near the edges of an axis.
     *
     * @param position The coordinate, in pixels.
     * @param size The size of the frame on the axis, in pixels.
     * @return {@code -1} near the low edge, {@code 1} near the high edge, {@code 0} elsewhere.
     */
    private static int edge(double position, int size)
    {
        int sign = 0;
        if (position < EDGE)
        {
            sign = -1;
        }
        else if (position >= size - EDGE)
        {
            sign = 1;
        }
        return sign;
    }

    /**
     * Scrolls the view for a step.
     *
     * @param keyX The horizontal scroll of the keys, from {@code -1} to {@code 1}.
     * @param keyY The vertical scroll of the keys, from {@code -1} to {@code 1}, up when positive.
     * @param pointerX The horizontal coordinate of the pointer, in pixels of the frame.
     * @param pointerY The vertical coordinate of the pointer, in pixels of the frame, Y down.
     * @param inside {@code true} if the pointer is inside the frame.
     * @param stepSeconds The step, in seconds.
     */
    void update(double keyX, double keyY, double pointerX, double pointerY, boolean inside, double stepSeconds)
    {
        int edgeX = 0;
        int edgeY = 0;
        if (inside)
        {
            edgeX = edge(pointerX, Lens.FRAME_WIDTH);
            edgeY = -edge(pointerY, Lens.FRAME_HEIGHT);
        }
        direction = DIRECTIONS[(edgeY + 1) * (2 + 1) + edgeX + 1];
        final double x = Math.clamp(keyX + edgeX, -1.0, 1.0);
        final double y = Math.clamp(keyY + edgeY, -1.0, 1.0);
        if (Double.compare(x, 0.0) != 0 || Double.compare(y, 0.0) != 0)
        {
            camera.translate(x * SPEED * stepSeconds, y * SPEED * stepSeconds);
        }
    }

    /**
     * Moves the view with a finger dragged over the world, so that the point of the world under the finger stays under
     * it; the camera keeps the view inside the map at its update.
     *
     * @param dx The horizontal move of the finger, in pixels of the frame.
     * @param dy The vertical move of the finger, in pixels of the frame, Y down.
     */
    void drag(double dx, double dy)
    {
        camera.translate(-dx / Lens.SCALE, dy / Lens.SCALE);
    }

    /**
     * Centers the view on a point, kept inside the bounds of the map.
     *
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     */
    void center(double x, double y)
    {
        final double halfWidth = Lens.VIEW / 2.0;
        final double halfHeight = Lens.HEIGHT / 2.0 / Lens.SCALE;
        camera.setPosition(Math.clamp(x, halfWidth, Level.SIZE - halfWidth),
                           Math.clamp(y, halfHeight, Level.SIZE - halfHeight));
    }

    /**
     * Returns the direction of the last edge scroll.
     *
     * @return From {@code 0} (north) clockwise to {@code 7} (north-west), {@link #NONE} if the pointer is at no edge.
     */
    int getDirection()
    {
        return direction;
    }
}
