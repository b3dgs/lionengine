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
package com.b3dgs.lionengine.examples.debug;

import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.CameraView;

/**
 * The view of a camera that never moves, for a scene without scrolling: the camera is sampled once and its view is read
 * by every frame (ADR-0484).
 */
final class StillView
{
    /** Half of a size. */
    private static final double HALF = 0.5;

    /**
     * Creates the view of a frame whose left edge is the world origin.
     *
     * @param width The width of the frame, in pixels.
     * @param height The height of the frame, in pixels.
     * @param pixelsPerMeter The scale, in pixels per meter.
     * @param bottom The vertical coordinate of the bottom edge of the frame, in meters, Y up.
     * @return The view.
     */
    static CameraView create(int width, int height, double pixelsPerMeter, double bottom)
    {
        final Camera camera = new Camera(width, height, width / pixelsPerMeter);
        camera.setPosition(width / pixelsPerMeter * HALF, bottom + height / pixelsPerMeter * HALF);
        final CameraView view = new CameraView();
        view.sample(camera, 1.0);
        return view;
    }

    /**
     * Private constructor.
     */
    private StillView()
    {
        throw new UnsupportedOperationException();
    }
}
