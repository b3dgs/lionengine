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
 * How the texels of a texture become the pixels of an entry that is scaled, rotated, zoomed or placed between two
 * pixels, chosen for each texture at its creation ({@link TextureStore#create(int, int, int[], TextureSampling)},
 * ADR-0643, REQ-SPRITE-025).
 *
 * @since 11.0.0
 */
public enum TextureSampling
{
    /**
     * Each pixel takes the nearest texel: the edges of the texels stay sharp, which suits pixel art. The default.
     */
    SHARP,
    /**
     * Each pixel mixes the four texels around it, and an entry drawn smaller than its picture reads reduced copies of
     * the texture (mipmaps) where the backend has them, so that fine lines do not flicker while the view zooms. It
     * suits detailed art that is not pixel art. The reduced copies take a third more memory.
     */
    SMOOTH
}
