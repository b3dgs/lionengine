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
 * The view transform of one frame: the plain value that converts world positions in meters to pixels of the logical
 * frame and back (REQ-CAM-007, REQ-CAM-009, ADR-0014, ADR-0029, ADR-0034, ADR-0091).
 *
 * <p>
 * World to screen: {@code screenX = worldX * scale + offsetX} and {@code screenY = offsetY - worldY * scale}; the minus
 * sign is the Y flip between the world, Y up (ADR-0013), and the screen, origin at the top-left of the logical frame
 * and Y down (ADR-0014). Screen to world is the inverse. {@link Camera#getViewTransform(double)} creates one from
 * the camera state interpolated with {@code alpha}, for a tool, a test or a view that keeps it; code that runs every
 * frame converts with the {@link CameraView} of the camera, which gives the same bits without a value to allocate.
 * Values are converted to {@code float} only when written into render commands (ADR-0014).
 * </p>
 *
 * <p>
 * The conversions allocate nothing. The round trip is exact up to the rounding of {@code double} arithmetic. Immutable
 * and thread-safe.
 * </p>
 *
 * @param scale The scale, in pixels of the logical frame per meter, zoom included: positive and finite.
 * @param offsetX The horizontal screen position of the world origin, in pixels of the logical frame, finite.
 * @param offsetY The vertical screen position of the world origin, in pixels of the logical frame from the top, Y
 *            down, finite.
 * @since 11.0.0
 */
public record ViewTransform(double scale, double offsetX, double offsetY)
{
    /**
     * Creates a view transform.
     *
     * @param scale The scale, in pixels of the logical frame per meter, zoom included: positive and finite.
     * @param offsetX The horizontal screen position of the world origin, in pixels of the logical frame, finite.
     * @param offsetY The vertical screen position of the world origin, in pixels of the logical frame from the top, Y
     *            down, finite.
     * @throws IllegalArgumentException If the scale is not positive and finite, or an offset is not finite.
     */
    public ViewTransform
    {
        if (scale <= 0.0 || !Double.isFinite(scale))
        {
            throw new IllegalArgumentException("View scale not positive and finite: " + scale);
        }
        if (!Double.isFinite(offsetX) || !Double.isFinite(offsetY))
        {
            throw new IllegalArgumentException("View offset not finite: " + offsetX + ", " + offsetY);
        }
    }

    /**
     * Converts a horizontal world coordinate to the screen.
     *
     * @param worldX The horizontal world coordinate, in meters.
     * @return The horizontal screen coordinate, in pixels of the logical frame: {@code worldX * scale + offsetX}.
     */
    public double toScreenX(double worldX)
    {
        return worldX * scale + offsetX;
    }

    /**
     * Converts a vertical world coordinate, Y up, to the screen, Y down.
     *
     * @param worldY The vertical world coordinate, in meters, Y up.
     * @return The vertical screen coordinate, in pixels of the logical frame from the top, Y down:
     *         {@code offsetY - worldY * scale}.
     */
    public double toScreenY(double worldY)
    {
        return offsetY - worldY * scale;
    }

    /**
     * Converts a horizontal screen coordinate to the world.
     *
     * @param screenX The horizontal screen coordinate, in pixels of the logical frame.
     * @return The horizontal world coordinate, in meters: {@code (screenX - offsetX) / scale}.
     */
    public double toWorldX(double screenX)
    {
        return (screenX - offsetX) / scale;
    }

    /**
     * Converts a vertical screen coordinate, Y down, to the world, Y up.
     *
     * @param screenY The vertical screen coordinate, in pixels of the logical frame from the top, Y down.
     * @return The vertical world coordinate, in meters, Y up: {@code (offsetY - screenY) / scale}.
     */
    public double toWorldY(double screenY)
    {
        return (offsetY - screenY) / scale;
    }
}
