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
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The icon of an {@link ImageButton}: the key of an image of the {@link com.b3dgs.lionengine.graphics.ImageCache} and
 * the rectangle of that image to draw, an icon of a sheet (REQ-UI-007, ADR-0272 decision 10, ADR-0276).
 *
 * <p>
 * Immutable: a game keeps one icon per command as a constant and gives it to a button when its panel changes, which
 * allocates nothing. The image is acquired by the {@link UiScreen} when the page of its button opens, or at the first
 * drawing for an icon given to a button of the page shown, and released at {@link UiScreen#close()}; the rectangle is
 * checked against the image then: a rectangle that leaves the image is an {@link IllegalStateException} naming the key,
 * thrown by the opening of the page or by the drawing.
 * </p>
 *
 * @param key The key of the image in the resources of the game (never {@code null}).
 * @param x The left edge of the icon in the image, in pixels (at least {@code 0}).
 * @param y The top edge of the icon in the image, in pixels (at least {@code 0}).
 * @param width The width of the icon, in pixels (at least {@code 1}).
 * @param height The height of the icon, in pixels (at least {@code 1}).
 * @since 11.0.0
 */
public record Icon(ResourceKey key, int x, int y, int width, int height)
{
    /**
     * Checks the values.
     *
     * @throws IllegalArgumentException If the key is {@code null}, an edge is negative or a size is below {@code 1}.
     */
    public Icon
    {
        Checks.notNull(key, "Key");
        if (x < 0 || y < 0)
        {
            throw new IllegalArgumentException("Icon edge negative: " + x + ", " + y);
        }
        Checks.positive(width, height, "Size");
    }
}
