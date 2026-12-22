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

import com.b3dgs.lionengine.ui.UiTheme;

/**
 * The look of the inventory interface that is not in its images: the theme of the interface of the game, and the two
 * highlight colors of an aimed rectangle (REQ-INV-012, ADR-0171 decision 7, ADR-0177, ADR-0477).
 *
 * <p>
 * The {@link UiTheme} gives the font of the counts of the stacks and of the tooltip with its scale, and the padding,
 * the color and the image of the tooltip box, so that a menu and an inventory of one game share one look; its other
 * values are not read. The counts and the tooltip lines are drawn in the colors of the glyphs and of the lines.
 * </p>
 *
 * <p>
 * The highlight colors are packed {@code 0xAARRGGBB}, with their opacity: of a press that would do something,
 * {@link #DEFAULT_ACCEPT_COLOR} by default, of one that would not, {@link #DEFAULT_REFUSE_COLOR}.
 * </p>
 *
 * <p>
 * Immutable, as the theme: {@link #withAcceptColor(int)} and {@link #withRefuseColor(int)} return another style. One
 * style may serve several panels and the screen. The font stays owned by the game, which keeps the sheet of its glyphs
 * until the panels that use the style are closed.
 * </p>
 *
 * @since 11.0.0
 */
public final class InventoryStyle
{
    /** Highlight color of an aimed rectangle where a press would do something: translucent green. */
    public static final int DEFAULT_ACCEPT_COLOR = 0x6000FF00;
    /** Highlight color of an aimed rectangle where a press would do nothing: translucent red. */
    public static final int DEFAULT_REFUSE_COLOR = 0x60FF0000;

    /** The theme. */
    private final UiTheme theme;
    /** The highlight color of an accepted press. */
    private final int acceptColor;
    /** The highlight color of a refused press. */
    private final int refuseColor;

    /**
     * Creates a style with the default highlight colors.
     *
     * @param theme The theme of the interface of the game (never {@code null}).
     * @throws IllegalArgumentException If the theme is {@code null}.
     */
    public InventoryStyle(UiTheme theme)
    {
        this(theme, DEFAULT_ACCEPT_COLOR, DEFAULT_REFUSE_COLOR);
    }

    /**
     * Creates a style.
     *
     * @param theme The theme.
     * @param acceptColor The highlight color of an accepted press.
     * @param refuseColor The highlight color of a refused press.
     * @throws IllegalArgumentException If the theme is {@code null}.
     */
    private InventoryStyle(UiTheme theme, int acceptColor, int refuseColor)
    {
        super();

        if (theme == null)
        {
            throw new IllegalArgumentException("Theme must not be null");
        }
        this.theme = theme;
        this.acceptColor = acceptColor;
        this.refuseColor = refuseColor;
    }

    /**
     * Returns the theme.
     *
     * @return The theme, which gives the font of the counts and the look of the tooltip.
     */
    public UiTheme getTheme()
    {
        return theme;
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
     * Returns this style with another highlight color of an aimed rectangle where a press would do something.
     *
     * @param argb The color, packed {@code 0xAARRGGBB}; its alpha is its opacity.
     * @return The new style.
     */
    public InventoryStyle withAcceptColor(int argb)
    {
        return new InventoryStyle(theme, argb, refuseColor);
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
     * Returns this style with another highlight color of an aimed rectangle where a press would do nothing.
     *
     * @param argb The color, packed {@code 0xAARRGGBB}; its alpha is its opacity.
     * @return The new style.
     */
    public InventoryStyle withRefuseColor(int argb)
    {
        return new InventoryStyle(theme, acceptColor, argb);
    }
}
