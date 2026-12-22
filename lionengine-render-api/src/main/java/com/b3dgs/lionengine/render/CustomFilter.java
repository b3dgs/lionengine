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
 * Output filter supplied by a game, registered explicitly on the render backend at startup (ADR-0025, ADR-0033,
 * ADR-0047, ADR-0131, ADR-0135, REQ-FILTER-003, REQ-FILTER-005, REQ-FILTER-006, REQ-FILTER-007).
 *
 * <p>
 * It provides a fragment shader, optionally with its vertex shader, or an ordered list of passes
 * ({@link #getPasses()}), for GPU backends; a CPU implementation for CPU backends; or both. A filter implements the
 * methods of what it provides only, the others answering that it has none; a filter that provides nothing is refused at
 * the registration (ADR-0460). A backend lacking the implementation it needs skips the filter and reports the skip in
 * the effective result; it never throws. It may declare parameters, which the game changes through
 * {@link RenderBackend#setParameter(OutputFilter, String, float)}. The backend reads the methods of this interface at
 * the registration only.
 * </p>
 *
 * <p>
 * Shader rules: GLSL ES 1.00 feature set, no {@code #version} line and no precision qualifier in the file (the
 * backend prepends {@code #version 100} or {@code #version 120}, and on OpenGL ES 2.0 the default precision of the
 * fragment stage to both stages of a filter); standard uniforms are the source texture, the source and output sizes in
 * pixels, the presentation time in seconds and the frame count, and each parameter is a {@code uniform float} of its
 * name. The shaders are a {@code .frag} and a {@code .vert} resource opened by the backend through {@code Resources}.
 * The vertex shader reads the attributes {@code a_position} (clip coordinates of the corners of a quad covering the
 * output, from {@code -1} to {@code 1}) and {@code a_texCoord} ({@code (0, 0)} at the bottom-left corner of the
 * source), and writes {@code gl_Position} and the varyings its fragment shader reads; without one, the backend's own
 * passes the texture coordinate in {@code varying vec2 v_texCoord}.
 * </p>
 *
 * @since 11.0.0
 */
public interface CustomFilter
{
    /**
     * Returns the identifier of the filter, used in the filter chain of the display request.
     *
     * @return The identifier, with a custom id (never {@code null}, never a standard filter).
     */
    OutputFilter getFilter();

    /**
     * Returns the fragment shader for GPU backends.
     *
     * @return The key of the fragment shader resource, {@code null} (the default) if the filter has none: it is made of
     *         passes, or has no GPU implementation.
     */
    default ResourceKey getFragmentShader()
    {
        return null;
    }

    /**
     * Returns the vertex shader for GPU backends, used with the fragment shader (ADR-0131, REQ-FILTER-006). A filter
     * with a vertex shader and no fragment shader has no GPU implementation.
     *
     * @return The key of the vertex shader resource, {@code null} (the default) for the vertex stage of the backend.
     */
    default ResourceKey getVertexShader()
    {
        return null;
    }

    /**
     * Returns the parameters the filter declares (ADR-0131, REQ-FILTER-005), read once at the registration.
     *
     * @return The parameters, no two with the same name (never {@code null}, no {@code null} element); none by default.
     */
    default List<FilterParameter> getParameters()
    {
        return Collections.emptyList();
    }

    /**
     * Returns the passes of the filter for GPU backends (ADR-0135, REQ-FILTER-007), read once at the registration. A
     * filter with passes has neither a fragment shader nor a vertex shader of its own, and all its passes have one
     * format ({@link FilterPass#check(CustomFilter)}); its parameters are set in every pass. Without passes, the
     * fragment shader is the only pass, of the output size, reading its source nearest-neighbor.
     *
     * @return The passes, in their order (never {@code null}, no {@code null} element); none by default.
     */
    default List<FilterPass> getPasses()
    {
        return Collections.emptyList();
    }

    /**
     * Returns the implementation for CPU backends.
     *
     * @return The CPU implementation, {@code null} (the default) if the filter has none.
     */
    default CpuFilter getCpuFilter()
    {
        return null;
    }
}
