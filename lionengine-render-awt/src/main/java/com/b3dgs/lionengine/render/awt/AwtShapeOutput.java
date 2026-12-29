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
package com.b3dgs.lionengine.render.awt;

/**
 * What the pixels of the triangles are written to: the frame, a texture or the normals.
 */
@FunctionalInterface
interface AwtShapeOutput
{
    /**
     * Writes a pixel.
     *
     * @param pixels The pixels of the picture.
     * @param index The index of the pixel.
     * @param color The color, straight {@code 0xAARRGGBB}, of an alpha above {@code 0}.
     */
    void write(int[] pixels, int index, int color);
}
