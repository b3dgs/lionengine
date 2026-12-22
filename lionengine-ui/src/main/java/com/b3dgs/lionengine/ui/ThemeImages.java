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
 * The nine-slice images of a theme acquired by a screen: loaded from the image cache when the screen is created,
 * drawn over the rectangles of its widgets, its tooltip box and the frame of a page, released at its close (REQ-UI-006,
 * REQ-UI-007, ADR-0198 decision 9, ADR-0222, ADR-0276).
 *
 * <p>
 * A state without image of its own draws the image of {@link WidgetState#NORMAL}, if any. An image is drawn as up to
 * nine entries of its texture, row by row from the top, each row from the left: the corners, then the edges and the
 * center, a span without size skipped ({@link SliceAxis}). The entries have no tint, an alpha of {@code 1} and the
 * blend mode {@code NORMAL}.
 * </p>
 */
final class ThemeImages implements AutoCloseable
{
    /** Index of the image of the tooltip box, after the states. */
    private static final int TOOLTIP = WidgetState.values().length;
    /** Index of the image of the frame of a page, the last one. */
    private static final int FRAME = TOOLTIP + 1;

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

    /** The nine-slice of each state, by ordinal, then of the tooltip box and the page frame, {@code null} for none. */
    private final NineSlice[] slices;
    /** The image of each state, by ordinal, then of the tooltip box and the page frame, {@code null} for none. */
    private final Image[] images;
    /** The scale of the borders. */
    private final int scale;
    /** The horizontal cut. */
    private final SliceAxis columns = new SliceAxis();
    /** The vertical cut. */
    private final SliceAxis rows = new SliceAxis();
    /** Left edge of the image being drawn in its texture: its place in an atlas page (ADR-0228), {@code 0} if none. */
    private int originX;
    /** Top edge of the image being drawn in its texture: its place in an atlas page (ADR-0228), {@code 0} if none. */
    private int originY;

    /**
     * Acquires the images of a theme from a cache.
     *
     * @param theme The theme.
     * @param cache The image cache of the game.
     * @throws IllegalArgumentException If the borders of an image leave no center pixel.
     * @throws com.b3dgs.lionengine.resources.ResourceException If an image is missing or cannot be read.
     * @throws com.b3dgs.lionengine.graphics.ImageDecodingException If an image cannot be decoded.
     * @throws IllegalStateException If an image would exceed the limit of the cache, or if called on another thread
     *             than the owner of the cache. The images already acquired are released on any failure.
     */
    ThemeImages(UiTheme theme, ImageCache cache)
    {
        super();

        final WidgetState[] states = WidgetState.values();
        slices = new NineSlice[FRAME + 1];
        images = new Image[FRAME + 1];
        scale = theme.getScale();
        boolean loaded = false;
        try
        {
            for (int i = 0; i < states.length; i++)
            {
                acquire(cache, theme.getImage(states[i]), i);
            }
            acquire(cache, theme.getTooltipImage(), TOOLTIP);
            acquire(cache, theme.getFrameImage(), FRAME);
            loaded = true;
        }
        finally
        {
            if (!loaded)
            {
                close();
            }
        }
    }

    /**
     * Tells whether a state has an image of its own, drawn in place of its fill.
     *
     * @param state The state.
     * @return {@code true} if the theme gives the state an image.
     */
    boolean hasOwn(WidgetState state)
    {
        return images[state.ordinal()] != null;
    }

    /**
     * Draws the image of a state over the rectangle of a widget: its own image, else the image of
     * {@link WidgetState#NORMAL}.
     *
     * @param commands The command buffer.
     * @param state The state of the widget.
     * @param widget The widget.
     * @param layer The layer of the entries.
     * @return {@code true} if an image was drawn, {@code false} if the state and the normal state have none.
     */
    boolean draw(CommandBuffer commands, WidgetState state, Widget widget, int layer)
    {
        int index = state.ordinal();
        if (images[index] == null)
        {
            index = WidgetState.NORMAL.ordinal();
        }
        return drawImage(commands, index, widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight(), layer);
    }

    /**
     * Tells whether the theme gives the tooltip box an image.
     *
     * @return {@code true} if the box is drawn with an image in place of its fill.
     */
    boolean hasTooltip()
    {
        return images[TOOLTIP] != null;
    }

    /**
     * Draws the image of the tooltip box over its rectangle, if the theme gives it one.
     *
     * @param commands The command buffer.
     * @param x The left edge of the box.
     * @param y The top edge of the box.
     * @param width The width of the box.
     * @param height The height of the box.
     * @param layer The layer of the entries.
     */
    void drawTooltip(CommandBuffer commands, int x, int y, int width, int height, int layer)
    {
        drawImage(commands, TOOLTIP, x, y, width, height, layer);
    }

    /**
     * Draws the image of the frame of a page over a rectangle, if the theme gives it one.
     *
     * @param commands The command buffer.
     * @param x The left edge of the frame.
     * @param y The top edge of the frame.
     * @param width The width of the frame.
     * @param height The height of the frame.
     * @param layer The layer of the entries.
     * @return {@code true} if the theme gives the frame an image.
     */
    boolean drawFrame(CommandBuffer commands, int x, int y, int width, int height, int layer)
    {
        return drawImage(commands, FRAME, x, y, width, height, layer);
    }

    /**
     * Acquires the image of a nine-slice of the theme, if any.
     *
     * @param cache The image cache.
     * @param slice The nine-slice, {@code null} for none.
     * @param index The index of the image.
     */
    private void acquire(ImageCache cache, NineSlice slice, int index)
    {
        if (slice != null)
        {
            images[index] = load(cache, slice);
            slices[index] = slice;
        }
    }

    /**
     * Draws an image over a rectangle.
     *
     * @param commands The command buffer.
     * @param index The index of the image.
     * @param x The left edge of the rectangle.
     * @param y The top edge of the rectangle.
     * @param width The width of the rectangle.
     * @param height The height of the rectangle.
     * @param layer The layer of the entries.
     * @return {@code true} if the image exists and was drawn.
     */
    private boolean drawImage(CommandBuffer commands, int index, int x, int y, int width, int height, int layer)
    {
        final Image image = images[index];
        final boolean drawn = image != null;
        if (drawn)
        {
            final NineSlice slice = slices[index];
            columns.cut(x, width, slice.left(), slice.right(), image.getWidth(), scale);
            rows.cut(y, height, slice.top(), slice.bottom(), image.getHeight(), scale);
            final int texture = image.getTexture();
            originX = image.getTextureX();
            originY = image.getTextureY();
            for (int row = 0; row < SliceAxis.SPANS; row++)
            {
                if (rows.isDrawn(row))
                {
                    drawRow(commands, texture, row, layer);
                }
            }
        }
        return drawn;
    }

    /**
     * Draws the parts of a row of the last cut image, from the left, skipping a column of size {@code 0}.
     *
     * @param commands The buffer.
     * @param texture The texture of the image.
     * @param row The row, from {@code 0} to {@code 2}, drawn.
     * @param layer The layer.
     */
    private void drawRow(CommandBuffer commands, int texture, int row, int layer)
    {
        for (int column = 0; column < SliceAxis.SPANS; column++)
        {
            if (columns.isDrawn(column))
            {
                drawPart(commands, texture, column, row, layer);
            }
        }
    }

    /**
     * Releases the images. Idempotent.
     */
    @Override
    public void close()
    {
        for (int i = 0; i < images.length; i++)
        {
            final Image image = images[i];
            if (image != null)
            {
                image.release();
                images[i] = null;
                slices[i] = null;
            }
        }
    }

    /**
     * Adds the entry of one part of the image, scaled to its spans in the frame.
     *
     * @param commands The command buffer.
     * @param texture The texture of the image.
     * @param column The horizontal span.
     * @param row The vertical span.
     * @param layer The layer of the entry.
     */
    private void drawPart(CommandBuffer commands, int texture, int column, int row, int layer)
    {
        final int x = columns.getStart(column);
        final int y = rows.getStart(row);
        commands.add(texture,
                     originX + columns.getSourceStart(column),
                     originY + rows.getSourceStart(row),
                     columns.getSourceSize(column),
                     rows.getSourceSize(row))
                .position((float) x, (float) y)
                .scale((float) columns.getScale(column), (float) rows.getScale(row))
                .layer(layer);
    }
}
