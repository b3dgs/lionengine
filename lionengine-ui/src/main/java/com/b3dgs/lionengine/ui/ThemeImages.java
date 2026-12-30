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

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;

/**
 * The nine-slice images of a theme acquired by a screen: loaded from the image cache when the screen is created,
 * drawn over the rectangles of its widgets, its tooltip box and the frame of a page, released at its close (REQ-UI-006,
 * REQ-UI-007, ADR-0198 decision 9, ADR-0222, ADR-0276).
 *
 * <p>
 * A state without image of its own draws the image of {@link WidgetState#NORMAL}, if any. Each image is drawn as a
 * {@link SliceImage}; the one of the tooltip belongs to its {@link TooltipBox}.
 * </p>
 */
final class ThemeImages implements AutoCloseable
{
    /** Index of the image of the frame of a page, after the states. */
    private static final int FRAME = WidgetState.values().length;

    /** The image of each state, by ordinal, then of the page frame, {@code null} for none. */
    private final SliceImage[] images = new SliceImage[FRAME + 1];
    /** The box of the tooltips, {@code null} until its image is acquired. */
    private TooltipBox tooltip;

    /**
     * Acquires the images of a theme from a cache.
     *
     * @param theme The theme.
     * @param cache The image cache of the game.
     * @param shapes The shapes of the screen, which draw the box of a tooltip without image.
     * @throws IllegalArgumentException If the borders of an image leave no center pixel.
     * @throws com.b3dgs.lionengine.resources.ResourceException If an image is missing or cannot be read.
     * @throws com.b3dgs.lionengine.graphics.ImageDecodingException If an image cannot be decoded.
     * @throws IllegalStateException If an image would exceed the limit of the cache, or if called on another thread
     *             than the owner of the cache. The images already acquired are released on any failure.
     */
    ThemeImages(UiTheme theme, ImageCache cache, Shapes shapes)
    {
        super();

        boolean loaded = false;
        try
        {
            load(theme, cache, shapes);
            loaded = true;
        }
        finally
        {
            if (!loaded)
            {
                release();
            }
        }
    }

    /**
     * Acquires the image of each state, the box of the tooltips, then the image of the frame of a page.
     *
     * @param theme The theme.
     * @param cache The image cache of the game.
     * @param shapes The shapes of the screen.
     */
    private void load(UiTheme theme, ImageCache cache, Shapes shapes)
    {
        final WidgetState[] states = WidgetState.values();
        final int scale = theme.getScale();
        for (int i = 0; i < states.length; i++)
        {
            images[i] = acquire(cache, theme.getImage(states[i]), scale);
        }
        tooltip = new TooltipBox(theme, cache, shapes);
        images[FRAME] = acquire(cache, theme.getFrameImage(), scale);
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
     * @param x The left edge of the widget in the frame.
     * @param layer The layer of the entries.
     * @return {@code true} if an image was drawn, {@code false} if the state and the normal state have none.
     */
    boolean draw(CommandBuffer commands, WidgetState state, Widget widget, int x, int layer)
    {
        int index = state.ordinal();
        if (images[index] == null)
        {
            index = WidgetState.NORMAL.ordinal();
        }
        return drawImage(commands, index, x, widget.getY(), widget.getWidth(), widget.getHeight(), layer);
    }

    /**
     * Returns the box of the tooltips.
     *
     * @return The box, closed with these images.
     */
    TooltipBox getTooltip()
    {
        return tooltip;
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
     * @param scale The scale of the borders.
     * @return The image, {@code null} for none.
     */
    private static SliceImage acquire(ImageCache cache, NineSlice slice, int scale)
    {
        SliceImage image = null;
        if (slice != null)
        {
            image = new SliceImage(cache, slice, scale);
        }
        return image;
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
        final SliceImage image = images[index];
        final boolean drawn = image != null;
        if (drawn)
        {
            image.draw(commands, x, y, width, height, layer);
        }
        return drawn;
    }

    /**
     * Releases the images. Idempotent.
     */
    @Override
    public void close()
    {
        release();
    }

    /**
     * Releases the images acquired so far, all of them or those before a failure.
     */
    private void release()
    {
        for (int i = 0; i < images.length; i++)
        {
            final SliceImage image = images[i];
            if (image != null)
            {
                image.close();
                images[i] = null;
            }
        }
        if (tooltip != null)
        {
            tooltip.close();
            tooltip = null;
        }
    }
}
