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
 * Implementation of a {@link CustomShader} for the CPU backends (ADR-0581, REQ-SPRITE-020). Called for each pixel drawn
 * of each entry of the shader: it allocates nothing and keeps no state.
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface CpuShader
{
    /**
     * Computes the color of a pixel of an entry.
     *
     * @param input The place, the color of the texture there, and what the shader may read. The object is reused for
     *            each pixel: it is not kept.
     * @return The color, packed {@code 0xAARRGGBB} with straight alpha, before the tint, the opacity and the blend mode
     *         of the entry.
     */
    int shade(ShaderInput input);
}
