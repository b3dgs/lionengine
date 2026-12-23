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

/**
 * Samples of a camera for the tests: a reader of one frame, and its values as records that compare to the bit.
 */
final class CameraSamples
{
    /**
     * Private constructor.
     */
    private CameraSamples()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Samples a camera with a new reader.
     *
     * @param camera The camera.
     * @param alpha The presentation factor.
     * @return The reader.
     */
    static CameraView view(Camera camera, double alpha)
    {
        final CameraView view = new CameraView();
        view.sample(camera, alpha);
        return view;
    }

    /**
     * Returns the scale and the offsets of a frame, shake included.
     *
     * @param camera The camera.
     * @param alpha The presentation factor.
     * @return The values.
     */
    static Transform transform(Camera camera, double alpha)
    {
        final CameraView view = view(camera, alpha);
        return new Transform(view.getScale(), view.getOffsetX(), view.getOffsetY());
    }

    /**
     * Returns the scale and the offsets of a frame for picking, shake ignored.
     *
     * @param camera The camera.
     * @param alpha The presentation factor.
     * @return The values.
     */
    static Transform picking(Camera camera, double alpha)
    {
        final CameraView view = view(camera, alpha);
        return new Transform(view.getScale(), view.getPickingOffsetX(), view.getPickingOffsetY());
    }

    /**
     * Returns the area a frame shows, shake included.
     *
     * @param camera The camera.
     * @param alpha The presentation factor.
     * @return The values.
     */
    static Area area(Camera camera, double alpha)
    {
        final CameraView view = view(camera, alpha);
        return new Area(view.getLeft(), view.getBottom(), view.getWidth(), view.getHeight());
    }

    /**
     * The scale and the offsets of a frame.
     *
     * @param scale The scale, in pixels per meter.
     * @param offsetX The horizontal offset, in pixels.
     * @param offsetY The vertical offset, in pixels, Y down.
     */
    record Transform(double scale, double offsetX, double offsetY)
    {
        // Values only
    }

    /**
     * The area a frame shows.
     *
     * @param x The left edge, in meters.
     * @param y The bottom edge, in meters, Y up.
     * @param width The width, in meters.
     * @param height The height, in meters.
     */
    record Area(double x, double y, double width, double height)
    {
        // Values only
    }
}
