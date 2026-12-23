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
package com.b3dgs.lionengine.ui;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * The image of a {@link NineSlice}, acquired from the image cache and drawn over a rectangle (REQ-UI-006, REQ-UI-007,
 * ADR-0198 decision 9, ADR-0222, ADR-0228, ADR-0477).
 *
 * <p>
 * It is drawn as up to nine entries of its texture, row by row from the top, each row from the left: the corners, then
 * the edges and the center, a span without size skipped ({@link SliceAxis}). The entries have no tint, an alpha of
 * {@code 1} and the blend mode {@code NORMAL}; an image in an atlas page is read at its place in the page.
 * </p>
 */
final class SliceImage implements AutoCloseable
{
    /**
     * Acquires the image of a nine-slice and checks that its borders leave a center.
     *
     * @param cache The image cache.
     * @param slice The nine-slice.
     * @return The image, to release.
     * @throws IllegalArgumentException If the borders leave no center pixel; the image is released then.
     */
    private static Image load(ImageCache cache, NineSlice slice)
    {
        final Image image = cache.load(slice.key());
        final boolean wide = slice.left() + slice.right() < image.getWidth();
        final boolean high = slice.top() + slice.bottom() < image.getHeight();
        if (!wide || !high)
        {
            image.release();
            throw new IllegalArgumentException("Borders leave no center: " + slice);
        }
        return image;
    }

    /** The nine-slice. */
    private final NineSlice slice;
    /** The image, released at the close. */
    private final Image image;
    /** The scale of the borders. */
    private final int scale;
    /** The horizontal cut. */
    private final SliceAxis columns = new SliceAxis();
    /** The vertical cut. */
    private final SliceAxis rows = new SliceAxis();

    /**
     * Acquires the image.
     *
     * @param cache The image cache of the game.
     * @param slice The nine-slice.
     * @param scale The scale of the borders.
     * @throws IllegalArgumentException If the borders of the image leave no center pixel; it is released then.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the image is missing or cannot be read.
     * @throws com.b3dgs.lionengine.graphics.ImageDecodingException If the image cannot be decoded.
     * @throws IllegalStateException If the image would exceed the limit of the cache, or if called on another thread
     *             than the owner of the cache.
     */
    SliceImage(ImageCache cache, NineSlice slice, int scale)
    {
        super();

        this.slice = slice;
        this.scale = scale;
        image = load(cache, slice);
    }

    /**
     * Draws the image over a rectangle.
     *
     * @param commands The command buffer.
     * @param x The left edge of the rectangle.
     * @param y The top edge of the rectangle.
     * @param width The width of the rectangle.
     * @param height The height of the rectangle.
     * @param layer The layer of the entries.
     */
    void draw(CommandBuffer commands, int x, int y, int width, int height, int layer)
    {
        columns.cut(x, width, slice.left(), slice.right(), image.getWidth(), scale);
        rows.cut(y, height, slice.top(), slice.bottom(), image.getHeight(), scale);
        for (int row = 0; row < SliceAxis.SPANS; row++)
        {
            if (rows.isDrawn(row))
            {
                drawRow(commands, row, layer);
            }
        }
    }

    /**
     * Releases the image, once.
     */
    @Override
    public void close()
    {
        image.release();
    }

    /**
     * Draws the parts of a row of the cut image, from the left, skipping a column of size {@code 0}.
     *
     * @param commands The buffer.
     * @param row The row, from {@code 0} to {@code 2}, drawn.
     * @param layer The layer.
     */
    private void drawRow(CommandBuffer commands, int row, int layer)
    {
        for (int column = 0; column < SliceAxis.SPANS; column++)
        {
            if (columns.isDrawn(column))
            {
                drawPart(commands, column, row, layer);
            }
        }
    }

    /**
     * Adds the entry of one part of the image, scaled to its spans in the frame.
     *
     * @param commands The command buffer.
     * @param column The horizontal span.
     * @param row The vertical span.
     * @param layer The layer of the entry.
     */
    private void drawPart(CommandBuffer commands, int column, int row, int layer)
    {
        final int x = columns.getStart(column);
        final int y = rows.getStart(row);
        commands.add(image.getTexture(),
                     image.getTextureX() + columns.getSourceStart(column),
                     image.getTextureY() + rows.getSourceStart(row),
                     columns.getSourceSize(column),
                     rows.getSourceSize(row))
                .position((float) x, (float) y)
                .scale((float) columns.getScale(column), (float) rows.getScale(row))
                .layer(layer);
    }
}
