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

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.ImageDecodingException;
import com.b3dgs.lionengine.graphics.TextAlign;
import com.b3dgs.lionengine.graphics.TextStyle;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.resources.ResourceException;

/**
 * The box of a tooltip in the look of a {@link UiTheme}: colored lines of text over the tooltip image of the theme, or
 * over its tooltip color (REQ-UI-007, REQ-INV-014, ADR-0276, ADR-0477).
 *
 * <p>
 * The one box of the tooltips of a {@link UiScreen}, of the inventory interface and of a game that draws its own. It is
 * as wide as its widest line and as tall as its lines, one per line height of the font of the theme at its scale, with
 * the padding of the theme on each side. Who draws it asks its size ({@link #getWidth(TooltipLines)},
 * {@link #getHeight(TooltipLines)}), then places it, so that each interface keeps its own rule: above a widget, beside
 * a pointer.
 * </p>
 *
 * <p>
 * It acquires the tooltip image of the theme, if any, from the {@link ImageCache} when it is created and releases it at
 * {@link #close()}; the font and the shapes stay owned by the caller. Runtime thread only; measuring and drawing
 * allocate nothing.
 * </p>
 *
 * @since 11.0.0
 */
public final class TooltipBox implements AutoCloseable
{
    /** Name of the lines, for the messages. */
    private static final String LINES = "Lines";

    /** The theme. */
    private final UiTheme theme;
    /** The shapes of the box without image. */
    private final Shapes shapes;
    /** The style of the text. */
    private final TextStyle style = new TextStyle();
    /** {@code true} if the lines end at the right of the box. */
    private boolean mirrored;
    /** The image of the box, {@code null} for none or once closed. */
    private SliceImage image;
    /** {@code true} once closed. */
    private boolean closed;

    /**
     * Creates the box of a theme.
     *
     * @param theme The theme: its font, scale, padding, tooltip color and tooltip image (never {@code null}).
     * @param cache The image cache of the game, from which the tooltip image is acquired (never {@code null}).
     * @param shapes The shapes that fill a box without image, whose layer and color it sets (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}, or if the borders of the tooltip image leave no
     *             center pixel.
     * @throws ResourceException If the tooltip image is missing or cannot be read.
     * @throws ImageDecodingException If the tooltip image cannot be decoded.
     * @throws IllegalStateException If the tooltip image would exceed the limit of the cache, or if called on another
     *             thread than the owner of the cache.
     */
    public TooltipBox(UiTheme theme, ImageCache cache, Shapes shapes)
    {
        super();

        Checks.notNull(theme, "Theme");
        Checks.notNull(cache, "Cache");
        Checks.notNull(shapes, "Shapes");
        this.theme = theme;
        this.shapes = shapes;
        if (theme.getTooltipImage() != null)
        {
            image = new SliceImage(cache, theme.getTooltipImage(), theme.getScale());
        }
    }

    /**
     * Returns the width of the box around lines.
     *
     * @param lines The lines (never {@code null}).
     * @return The width of the widest line and the padding on both sides, in pixels.
     * @throws IllegalArgumentException If the lines are {@code null}.
     */
    public int getWidth(TooltipLines lines)
    {
        Checks.notNull(lines, LINES);
        final BitmapFont font = theme.getFont();
        final int scale = theme.getScale();
        final int count = lines.size();
        int width = 0;
        for (int i = 0; i < count; i++)
        {
            width = Math.max(width, font.getWidth(lines.getText(i), scale));
        }
        return width + 2 * theme.getPadding();
    }

    /**
     * Returns the height of the box around lines.
     *
     * @param lines The lines (never {@code null}).
     * @return The height of the lines and the padding on both sides, in pixels.
     * @throws IllegalArgumentException If the lines are {@code null}.
     */
    public int getHeight(TooltipLines lines)
    {
        Checks.notNull(lines, LINES);
        return lines.size() * getLineHeight() + 2 * theme.getPadding();
    }

    /**
     * Chooses the side of the lines: aligned to the left of the box, the default, or to its right, for a language read
     * from right to left. The size of the box does not change.
     *
     * @param mirrored {@code true} for the right.
     * @since 11.0.0
     */
    public void setMirrored(boolean mirrored)
    {
        this.mirrored = mirrored;
    }

    /**
     * Tells which side the lines are aligned to.
     *
     * @return {@code true} for the right, {@code false} for the left, the default.
     * @since 11.0.0
     */
    public boolean isMirrored()
    {
        return mirrored;
    }

    /**
     * Draws the box and its lines, each in its color, aligned to the side of {@link #setMirrored(boolean)}.
     *
     * @param commands The command buffer of the frame (never {@code null}).
     * @param lines The lines (never {@code null}).
     * @param x The left edge of the box, in pixels of the logical frame.
     * @param y The top edge of the box, in pixels of the logical frame, Y down.
     * @param boxLayer The layer of the box.
     * @param textLayer The layer of the lines, the one of the box or above it.
     * @throws IllegalArgumentException If the commands or the lines are {@code null}; nothing is drawn then.
     * @throws IllegalStateException If the box or the shapes are closed, or the image of the font is released.
     */
    public void draw(CommandBuffer commands, TooltipLines lines, int x, int y, int boxLayer, int textLayer)
    {
        if (closed)
        {
            throw new IllegalStateException("Tooltip box is closed");
        }
        Checks.notNull(commands, "Commands");
        final int width = getWidth(lines);
        final int height = getHeight(lines);
        if (image != null)
        {
            image.draw(commands, x, y, width, height, boxLayer);
        }
        else if (theme.getTooltipColor() != UiTheme.NO_FILL)
        {
            shapes.layer(boxLayer)
                  .color(theme.getTooltipColor())
                  .fillRectangle(commands, (float) x, (float) y, (float) width, (float) height);
        }
        final BitmapFont font = theme.getFont();
        final int lineHeight = getLineHeight();
        final int edge;
        if (mirrored)
        {
            edge = x + width - theme.getPadding();
            style.align(TextAlign.RIGHT);
        }
        else
        {
            edge = x + theme.getPadding();
            style.align(TextAlign.LEFT);
        }
        final int count = lines.size();
        style.scale(theme.getScale()).layer(textLayer);
        for (int i = 0; i < count; i++)
        {
            final int top = y + theme.getPadding() + i * lineHeight;
            font.draw(commands, lines.getText(i), edge, top, style.tint(lines.getColor(i)));
        }
    }

    /**
     * Releases the tooltip image. Idempotent; the box cannot be drawn afterwards.
     */
    @Override
    public void close()
    {
        if (image != null)
        {
            image.close();
            image = null;
        }
        closed = true;
    }

    /**
     * Returns the height of a line.
     *
     * @return The line height of the font at the scale of the theme, in pixels.
     */
    private int getLineHeight()
    {
        return theme.getFont().getLineHeight() * theme.getScale();
    }
}
