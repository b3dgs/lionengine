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
package com.b3dgs.lionengine.render;

import com.b3dgs.lionengine.Angles;

/**
 * Viewport of a {@link RenderCommand} or of a {@link RenderStage}, as read for a backend: its rectangle moved right by
 * the guard band of the buffer (ADR-0452), its zoom, the rotation of the view shown in it (ADR-0557), and its clip
 * against a drawing target, computed here for every backend (ADR-0460).
 *
 * <p>
 * Mutable: held once for the life of its holder, so that a read allocates nothing.
 * </p>
 */
final class ReadViewport
{
    /** Half of a size. */
    private static final double HALF = 0.5;

    /** The left edge in pixels of the drawing target, {@code 0} for the whole frame without guard. */
    int x;
    /** The top edge in logical-frame pixels, {@code 0} for the whole frame. */
    int y;
    /** The width in pixels, the logical frame width for the whole frame. */
    int width;
    /** The height in pixels, the logical frame height for the whole frame. */
    int height;
    /** The zoom, {@link Viewport#NO_ZOOM} for none. */
    float zoom;
    /** The rotation of the view, in degrees, counter-clockwise, in {@code [0, 360)}. */
    double rotation;
    /** The cosine of the rotation. */
    private double cos = 1.0;
    /** The sine of the rotation. */
    private double sin;

    /**
     * Creates the values, meaningless until the first read.
     */
    ReadViewport()
    {
        super();
    }

    /**
     * Copies a viewport of a buffer, moved right by its guard.
     *
     * @param viewports The viewports of the buffer.
     * @param index The index of the viewport.
     * @param guard The guard of the buffer in pixels, {@code 0} for none.
     */
    void read(CommandViewports viewports, int index, int guard)
    {
        x = viewports.getX(index, guard);
        y = viewports.getY(index);
        width = viewports.getWidth(index);
        height = viewports.getHeight(index);
        zoom = viewports.getZoom(index);
        final double read = viewports.getRotation(index);
        // The entries of a viewport follow each other: its rotation is computed once.
        if (Double.compare(read, rotation) != 0)
        {
            rotation = read;
            cos = Angles.cos(read);
            sin = Angles.sin(read);
        }
    }

    /**
     * Tells whether the view is rotated.
     *
     * @return {@code true} if its rotation is not {@code 0}.
     */
    private boolean isRotated()
    {
        return Double.compare(rotation, 0.0) != 0;
    }

    /**
     * Returns the horizontal place of a point given relative to the viewport: multiplied by the zoom from the top-left
     * corner, then turned about the center of the viewport by the opposite of the rotation of the view.
     *
     * @param pointX The horizontal position relative to the viewport, before the zoom.
     * @param pointY The vertical position relative to the viewport, before the zoom, Y down.
     * @return The horizontal position in pixels of the drawing target.
     */
    double placeX(float pointX, float pointY)
    {
        final double placed;
        if (isRotated())
        {
            final double halfWidth = width * HALF;
            final double dx = pointX * (double) zoom - halfWidth;
            final double dy = pointY * (double) zoom - height * HALF;
            placed = x + halfWidth + (cos * dx - sin * dy);
        }
        else
        {
            placed = x + pointX * (double) zoom;
        }
        return placed;
    }

    /**
     * Returns the vertical place of a point given relative to the viewport, as {@link #placeX(float, float)}.
     *
     * @param pointX The horizontal position relative to the viewport, before the zoom.
     * @param pointY The vertical position relative to the viewport, before the zoom, Y down.
     * @return The vertical position in pixels of the drawing target, Y down.
     */
    double placeY(float pointX, float pointY)
    {
        final double placed;
        if (isRotated())
        {
            final double halfHeight = height * HALF;
            final double dx = pointX * (double) zoom - width * HALF;
            final double dy = pointY * (double) zoom - halfHeight;
            placed = y + halfHeight + (sin * dx + cos * dy);
        }
        else
        {
            placed = y + pointY * (double) zoom;
        }
        return placed;
    }

    /**
     * Returns the rotation an entry is drawn with: its own minus the one of the view.
     *
     * @param entry The rotation of the entry, in degrees, counter-clockwise.
     * @return The rotation in degrees, the one of the entry, unchanged, in a view that is not rotated.
     */
    double placeRotation(float entry)
    {
        return isRotated() ? entry - rotation : entry;
    }

    /**
     * Returns the left edge clipped to a drawing target.
     *
     * @param targetWidth The width of the target in pixels (positive).
     * @return The edge, in {@code [0, targetWidth]}.
     */
    int getClipLeft(int targetWidth)
    {
        return Math.clamp(x, 0, targetWidth);
    }

    /**
     * Returns the top edge clipped to a drawing target.
     *
     * @param targetHeight The height of the target in pixels (positive).
     * @return The edge, in {@code [0, targetHeight]}.
     */
    int getClipTop(int targetHeight)
    {
        return Math.clamp(y, 0, targetHeight);
    }

    /**
     * Returns the right edge clipped to a drawing target. The sum is computed in {@code long}: the guard may move the
     * edge beyond the largest {@code int}.
     *
     * @param targetWidth The width of the target in pixels (positive).
     * @return The edge, excluded, in {@code [getClipLeft(targetWidth), targetWidth]}.
     */
    int getClipRight(int targetWidth)
    {
        return Math.clamp((long) x + width, 0, targetWidth);
    }

    /**
     * Returns the bottom edge clipped to a drawing target.
     *
     * @param targetHeight The height of the target in pixels (positive).
     * @return The edge, excluded, in {@code [getClipTop(targetHeight), targetHeight]}.
     */
    int getClipBottom(int targetHeight)
    {
        return Math.clamp((long) y + height, 0, targetHeight);
    }
}
