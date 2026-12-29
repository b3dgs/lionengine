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
 * What a {@link CpuShader} reads for one pixel (ADR-0581, REQ-SPRITE-020): the counterpart of the arguments and of the
 * functions a fragment shader has ({@link CustomShader}). Implemented by the CPU backends.
 *
 * @since 11.0.0
 */
public interface ShaderInput
{
    /**
     * Returns the horizontal place read in the source rectangle of the entry.
     *
     * @return The distance to its left edge, in texels, in {@code [0, getWidth())}.
     */
    float getX();

    /**
     * Returns the vertical place read in the source rectangle of the entry.
     *
     * @return The distance to its top edge, in texels, in {@code [0, getHeight())}.
     */
    float getY();

    /**
     * Returns the width of the source rectangle of the entry.
     *
     * @return The width in texels.
     */
    int getWidth();

    /**
     * Returns the height of the source rectangle of the entry.
     *
     * @return The height in texels.
     */
    int getHeight();

    /**
     * Returns the color of the texture at the place read, replaced by the raster of the entry (ADR-0618).
     *
     * @return The color, packed {@code 0xAARRGGBB}, straight alpha.
     */
    int getColor();

    /**
     * Returns the color of a texel of the source rectangle.
     *
     * @param x The distance to the left edge of the rectangle, in texels.
     * @param y The distance to the top edge of the rectangle, in texels.
     * @return The color, packed {@code 0xAARRGGBB}, straight alpha: {@code 0} outside the rectangle, or the repeated
     *         texel for a mesh with {@link WrapMode#REPEAT}.
     */
    int getTexel(float x, float y);

    /**
     * Returns a color of the second texture of the material, repeated.
     *
     * @param u The horizontal coordinate, {@code 1} for the width of the texture.
     * @param v The vertical coordinate, {@code 1} for the height of the texture.
     * @return The color, packed {@code 0xAARRGGBB}, straight alpha; opaque white without a second texture.
     */
    int getDetail(float u, float v);

    /**
     * Returns the value of a parameter.
     *
     * @param index The index of the parameter in {@link CustomShader#getParameters()}.
     * @return The value.
     * @throws IndexOutOfBoundsException If the shader has no parameter of that index.
     */
    float getValue(int index);
}
