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
package com.b3dgs.lionengine.render.opengl;

/**
 * Receiver of the strips {@link GlLines} cuts the lines of a line table into (ADR-0256, ADR-0260): a pass of the
 * OpenGL renderer that draws them as rectangles of one pixel row.
 */
interface GlStrips
{
    /**
     * Receives a strip: the pixels {@code [left, right)} of a line of the frame, their texture coordinate
     * interpolated from the left edge of the strip to its right edge.
     *
     * @param line The line of the frame, from its top.
     * @param left The column of its first pixel.
     * @param right The column after its last pixel.
     * @param from The texture coordinate at its left edge, in texels from the left of the texture.
     * @param to The texture coordinate at its right edge, in texels from the left of the texture.
     * @param row The row of the texture it shows, from the top of the image the texture holds.
     */
    void strip(int line, int left, int right, double from, double to, int row);
}
