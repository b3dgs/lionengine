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

import java.util.Collections;
import java.util.List;

import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Shader of the game that computes the colors of single entries of a {@link CommandBuffer}: a sprite that dissolves, an
 * outline, a distortion, a flash of one enemy (ADR-0581, REQ-SPRITE-020). A {@link CustomFilter} works on the whole
 * frame, a shader on the pixels of the entries that name it through a {@link Material}.
 *
 * <p>
 * The game registers it with {@link RenderBackend#registerShader(CustomShader)}, once, at startup; the object is its
 * identity. A GPU backend runs the fragment shader, a CPU backend the {@link CpuShader}. An entry whose shader the
 * backend cannot run (not registered, no implementation for this backend, or refused by the graphics driver) is drawn
 * without it, with everything else it has: a shader never makes a sprite disappear by its absence.
 * </p>
 *
 * <p>
 * The fragment shader is a GLSL ES 1.00 file which defines one function, without {@code #version}, {@code main} nor
 * precision line:
 * </p>
 *
 * <pre>
 * vec4 shade(vec2 pixel, vec4 color)
 * {
 *     float hole = detail(pixel / pictureSize()).r;
 *     return hole &lt; amount ? vec4(0.0) : color;
 * }
 * </pre>
 *
 * <p>
 * {@code pixel} is the place read in the source rectangle of the entry, in texels from its top-left corner, {@code y}
 * down; {@code color} is the color of the texture there, replaced by the raster of the entry (ADR-0618). Both the color
 * received and the one returned have straight alpha, each channel in {@code [0, 1]}, before the tint, the opacity and
 * the blend mode of the entry, which the engine applies to the result. The file may call:
 * </p>
 * <ul>
 * <li>{@code vec4 texel(vec2 pixel)}: the color of another texel of the source rectangle, transparent outside it (or
 * repeated, for a mesh with {@link WrapMode#REPEAT}), so that it never reads a neighbor in an atlas;</li>
 * <li>{@code vec2 pictureSize()}: the size of the source rectangle, in texels;</li>
 * <li>{@code vec4 detail(vec2 coord)}: a color of the second texture of the material ({@link Material#setDetail(int)})
 * at a coordinate where {@code 1} is its width or its height, repeated, and opaque white without a second
 * texture.</li>
 * </ul>
 *
 * <p>
 * Each parameter is a {@code uniform float} of its name, declared by the engine: the file only reads it. The time is a
 * parameter like the others, so that an effect stops with the pause of the game.
 * </p>
 *
 * @since 11.0.0
 */
public interface CustomShader
{
    /**
     * Returns the file of the fragment shader, for the GPU backends.
     *
     * @return The key of the file, {@code null} (the default) without one: a GPU backend draws the entries without the
     *         shader.
     */
    default ResourceKey getFragmentShader()
    {
        return null;
    }

    /**
     * Returns the implementation of the CPU backends, which computes what the fragment shader computes.
     *
     * @return The implementation, {@code null} (the default) without one: a CPU backend draws the entries without the
     *         shader.
     */
    default CpuShader getCpuShader()
    {
        return null;
    }

    /**
     * Returns the parameters, read once by each {@link Material} at its creation and by the backend at the
     * registration: always the same list.
     *
     * @return The parameters, empty by default (never {@code null}).
     */
    default List<FilterParameter> getParameters()
    {
        return Collections.emptyList();
    }
}
