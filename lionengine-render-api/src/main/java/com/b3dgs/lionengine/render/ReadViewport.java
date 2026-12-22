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

/**
 * Viewport of a {@link RenderCommand} or of a {@link RenderStage}, as read for a backend: its rectangle moved right by
 * the guard band of the buffer (ADR-0452), its zoom, and its clip against a drawing target, computed here for every
 * backend (ADR-0460).
 *
 * <p>
 * Mutable: held once for the life of its holder, so that a read allocates nothing.
 * </p>
 */
final class ReadViewport
{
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
