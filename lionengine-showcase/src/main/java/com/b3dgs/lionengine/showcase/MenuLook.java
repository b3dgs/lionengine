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
package com.b3dgs.lionengine.showcase;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.ImageCache;

/**
 * The look of the options of a menu: their font, where they are put and their colors (ADR-0225). The chosen option is
 * white ({@link MenuUi#WHITE}).
 *
 * @param font The font of the options.
 * @param cache The image cache of the game, which holds the image of the font.
 * @param layout Where the options are put.
 * @param normal The color of the options that are not chosen, packed {@code 0xAARRGGBB}.
 * @param dim The color of an option that does not apply.
 * @param marker The color of the markers of the chosen option.
 * @since 11.0.0
 */
public record MenuLook(BitmapFont font, ImageCache cache, MenuLayout layout, int normal, int dim, int marker)
{
    // The values only
}
