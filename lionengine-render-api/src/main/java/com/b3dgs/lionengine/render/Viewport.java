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
 * Rectangle of the logical frame that clips and offsets the following render commands, with the zoom they are drawn at
 * (ADR-0021, ADR-0031, ADR-0351, REQ-SPRITE-018).
 *
 * <p>
 * Coordinates are pixels of the logical frame, origin at the top-left, Y down. A scene with several views sets one
 * viewport per view; the default viewport is the whole frame, at zoom {@code 1}. The part outside the logical frame is
 * clipped. Its right and bottom edges, {@code x + width} and {@code y + height}, are {@code int} coordinates: a
 * rectangle that goes beyond {@link Integer#MAX_VALUE} is refused (ADR-0460). Immutable and thread-safe.
 * </p>
 *
 * <p>
 * Zoom (ADR-0351): the entries added under a viewport are drawn with their position and their size multiplied by its
 * zoom, from the top-left corner of the viewport, which is the pivot of the zoom: an entry at the position
 * {@code (px, py)} of scale {@code (sx, sy)} is drawn with its pivot at {@code (x + px * zoom, y + py * zoom)} of the
 * logical frame and the scale {@code (sx * zoom, sy * zoom)}, its pivot, rotation, tint, alpha, layer and blend mode
 * unchanged, and the lights of a lighting stage added under it at {@code (x + lx * zoom, y + ly * zoom)} with their
 * radius and height multiplied by it. The clip stays this rectangle, in pixels of the logical frame, whatever the zoom;
 * an entry drawn through a line table and the stages that change the frame drawn so far (effects, line scrolls) are not
 * zoomed. The zoomed view shows the area of {@code width / zoom} by {@code height / zoom} pixels of the plane its
 * entries are placed in, from {@code (0, 0)}: a tile map drawn for it covers that area, and a pointer at the pixel
 * {@code (fx, fy)} of the logical frame shows the point {@code ((fx - x) / zoom, (fy - y) / zoom)} of that plane. The
 * zoom {@code 1} draws every entry exactly as a viewport without zoom. Sampling stays nearest-neighbor: at a zoom that
 * is not a whole number, a texel covers on each axis the whole number of pixels just below or just above its zoomed
 * size (none for some texels below the zoom {@code 1}), and two entries placed side by side on whole positions, such
 * as the tiles of a map, still meet without a gap or an overlap.
 * </p>
 *
 * @param x The left edge in logical-frame pixels.
 * @param y The top edge in logical-frame pixels.
 * @param width The width in pixels (positive).
 * @param height The height in pixels (positive).
 * @param zoom The zoom of the entries drawn in it, {@link #NO_ZOOM} for none (finite and positive).
 * @since 11.0.0
 */
public record Viewport(int x, int y, int width, int height, float zoom)
{
    /** Zoom of a viewport without zoom: the entries are drawn at their own size and place. */
    public static final float NO_ZOOM = 1.0F;

    /**
     * Creates a viewport with a zoom.
     *
     * @param x The left edge in logical-frame pixels.
     * @param y The top edge in logical-frame pixels.
     * @param width The width in pixels (positive).
     * @param height The height in pixels (positive).
     * @param zoom The zoom of the entries drawn in it, {@link #NO_ZOOM} for none (finite and positive).
     * @throws IllegalArgumentException If {@code width} or {@code height} is not positive, {@code x + width} or
     *             {@code y + height} is above {@link Integer#MAX_VALUE}, or {@code zoom} is not finite and positive.
     */
    public Viewport
    {
        if (width <= 0 || height <= 0)
        {
            throw new IllegalArgumentException("Invalid viewport size: " + width + 'x' + height);
        }
        if (x > Integer.MAX_VALUE - width || y > Integer.MAX_VALUE - height)
        {
            throw new IllegalArgumentException("Viewport beyond the largest coordinate: "
                                               + x
                                               + ' '
                                               + y
                                               + ' '
                                               + width
                                               + 'x'
                                               + height);
        }
        if (!Float.isFinite(zoom) || zoom <= 0.0F)
        {
            throw new IllegalArgumentException("Viewport zoom not finite and positive: " + zoom);
        }
    }

    /**
     * Creates a viewport without zoom: its zoom is {@link #NO_ZOOM}.
     *
     * @param x The left edge in logical-frame pixels.
     * @param y The top edge in logical-frame pixels.
     * @param width The width in pixels (positive).
     * @param height The height in pixels (positive).
     * @throws IllegalArgumentException If {@code width} or {@code height} is not positive, or {@code x + width} or
     *             {@code y + height} is above {@link Integer#MAX_VALUE}.
     */
    public Viewport(int x, int y, int width, int height)
    {
        this(x, y, width, height, NO_ZOOM);
    }
}
