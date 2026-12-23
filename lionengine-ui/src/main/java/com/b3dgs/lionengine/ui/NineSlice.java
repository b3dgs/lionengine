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
 * An image of a {@link UiTheme} drawn as a nine-slice over the rectangle of a widget: the image key and the widths of
 * its four borders, in pixels of the image (REQ-UI-006, ADR-0198 decision 9, ADR-0222).
 *
 * <p>
 * The borders cut the image into nine parts: the four corners are drawn at their size times the scale of the theme,
 * the top and bottom edges stretched across the width left between the corners, the left and right edges stretched
 * across the height left between them, and the center stretched over both. A border of {@code 0} draws no part on that
 * side. When the rectangle is narrower than its two horizontal borders times the scale, they share its width in
 * proportion to their widths, {@code left = floor(width * left / (left + right))}, and no center column is drawn;
 * likewise vertically. The image is acquired from the {@link com.b3dgs.lionengine.graphics.ImageCache} when the theme
 * is bound to a {@link UiScreen}, which refuses an image whose borders leave no center pixel, and released at
 * {@link UiScreen#close()}.
 * </p>
 *
 * @param key The key of the image in the resources of the game (never {@code null}).
 * @param left The width of the left border, in pixels of the image (at least {@code 0}).
 * @param top The height of the top border, in pixels of the image (at least {@code 0}).
 * @param right The width of the right border, in pixels of the image (at least {@code 0}).
 * @param bottom The height of the bottom border, in pixels of the image (at least {@code 0}).
 * @since 11.0.0
 */
public record NineSlice(ResourceKey key, int left, int top, int right, int bottom)
{
    /**
     * Checks the values.
     *
     * @throws IllegalArgumentException If the key is {@code null} or a border is negative.
     */
    public NineSlice
    {
        Checks.notNull(key, "Key");
        if (left < 0 || top < 0 || right < 0 || bottom < 0)
        {
            throw new IllegalArgumentException("Border negative: " + left + '/' + top + '/' + right + '/' + bottom);
        }
    }
}
