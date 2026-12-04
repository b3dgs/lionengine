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
package com.b3dgs.lionengine.inventory.ui;

import com.b3dgs.lionengine.graphics.BitmapFont;

/**
 * The look of the inventory interface that is not in its images: the font and its scale, the two highlight colors of
 * an aimed rectangle and the background color and padding of the tooltip (REQ-INV-012, ADR-0171 decision 7,
 * ADR-0177).
 *
 * <p>
 * Colors are packed {@code 0xAARRGGBB}, with their opacity: the highlight of a press that would do something is
 * {@link #DEFAULT_ACCEPT_COLOR} by default, of one that would not {@link #DEFAULT_REFUSE_COLOR}, and the tooltip
 * background {@link #DEFAULT_TOOLTIP_BACKGROUND}, with a padding of {@value #DEFAULT_TOOLTIP_PADDING} pixels. The font
 * draws the counts of the stacks, at the bottom-right of their cells, in the colors of its glyphs, and the tooltip
 * lines; its scale is a whole factor, {@value #DEFAULT_SCALE} by default. The font stays owned by the game, which keeps
 * the sheet of its glyphs until the panels that use the style are closed.
 * </p>
 *
 * <p>
 * One style may serve several panels and the screen: a change applies from the next frame drawn. Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class UiStyle
{
    /** Highlight color of an aimed rectangle where a press would do something: translucent green. */
    public static final int DEFAULT_ACCEPT_COLOR = 0x6000FF00;
    /** Highlight color of an aimed rectangle where a press would do nothing: translucent red. */
    public static final int DEFAULT_REFUSE_COLOR = 0x60FF0000;
    /** Background color of the tooltip: translucent black. */
    public static final int DEFAULT_TOOLTIP_BACKGROUND = 0xC0000000;
    /** Space between the tooltip lines and the edges of its background, in pixels. */
    public static final int DEFAULT_TOOLTIP_PADDING = 2;
    /** Scale of the font, a whole factor. */
    public static final int DEFAULT_SCALE = 1;

    /** The font of the counts and the tooltip, owned by the game. */
    private final BitmapFont font;
    /** The scale of the font, a whole factor. */
    private int scale = DEFAULT_SCALE;
    /** The highlight color of an accepted press. */
    private int acceptColor = DEFAULT_ACCEPT_COLOR;
    /** The highlight color of a refused press. */
    private int refuseColor = DEFAULT_REFUSE_COLOR;
    /** The background color of the tooltip. */
    private int tooltipBackground = DEFAULT_TOOLTIP_BACKGROUND;
    /** The padding of the tooltip, in pixels. */
    private int tooltipPadding = DEFAULT_TOOLTIP_PADDING;

    /**
     * Creates a style with the default colors, padding and scale.
     *
     * @param font The font of the counts and the tooltip, which stays owned by the game (never {@code null}).
     * @throws IllegalArgumentException If the font is {@code null}.
     */
    public UiStyle(BitmapFont font)
    {
        super();

        if (font == null)
        {
            throw new IllegalArgumentException("Font must not be null");
        }
        this.font = font;
    }

    /**
     * Returns the font of the counts and the tooltip.
     *
     * @return The font, owned by the game.
     */
    public BitmapFont getFont()
    {
        return font;
    }

    /**
     * Returns the scale of the font.
     *
     * @return The scale, a whole factor, {@value #DEFAULT_SCALE} by default.
     */
    public int getScale()
    {
        return scale;
    }

    /**
     * Sets the scale of the font.
     *
     * @param scale The scale, a whole factor so the pixels stay sharp (at least {@code 1}).
     * @throws IllegalArgumentException If the scale is below {@code 1}; nothing changes then.
     */
    public void setScale(int scale)
    {
        if (scale < 1)
        {
            throw new IllegalArgumentException("Scale below 1: " + scale);
        }
        this.scale = scale;
    }

    /**
     * Returns the highlight color of an aimed rectangle where a press would do something.
     *
     * @return The color, packed {@code 0xAARRGGBB}, {@link #DEFAULT_ACCEPT_COLOR} by default.
     */
    public int getAcceptColor()
    {
        return acceptColor;
    }

    /**
     * Sets the highlight color of an aimed rectangle where a press would do something.
     *
     * @param argb The color, packed {@code 0xAARRGGBB}; its alpha is its opacity.
     */
    public void setAcceptColor(int argb)
    {
        acceptColor = argb;
    }

    /**
     * Returns the highlight color of an aimed rectangle where a press would do nothing.
     *
     * @return The color, packed {@code 0xAARRGGBB}, {@link #DEFAULT_REFUSE_COLOR} by default.
     */
    public int getRefuseColor()
    {
        return refuseColor;
    }

    /**
     * Sets the highlight color of an aimed rectangle where a press would do nothing.
     *
     * @param argb The color, packed {@code 0xAARRGGBB}; its alpha is its opacity.
     */
    public void setRefuseColor(int argb)
    {
        refuseColor = argb;
    }

    /**
     * Returns the background color of the tooltip.
     *
     * @return The color, packed {@code 0xAARRGGBB}, {@link #DEFAULT_TOOLTIP_BACKGROUND} by default.
     */
    public int getTooltipBackground()
    {
        return tooltipBackground;
    }

    /**
     * Sets the background color of the tooltip.
     *
     * @param argb The color, packed {@code 0xAARRGGBB}; its alpha is its opacity.
     */
    public void setTooltipBackground(int argb)
    {
        tooltipBackground = argb;
    }

    /**
     * Returns the space between the tooltip lines and the edges of its background.
     *
     * @return The padding, in pixels, {@value #DEFAULT_TOOLTIP_PADDING} by default.
     */
    public int getTooltipPadding()
    {
        return tooltipPadding;
    }

    /**
     * Sets the space between the tooltip lines and the edges of its background.
     *
     * @param pixels The padding, in pixels (at least {@code 0}).
     * @throws IllegalArgumentException If the padding is negative; nothing changes then.
     */
    public void setTooltipPadding(int pixels)
    {
        if (pixels < 0)
        {
            throw new IllegalArgumentException("Tooltip padding negative: " + pixels);
        }
        tooltipPadding = pixels;
    }
}
