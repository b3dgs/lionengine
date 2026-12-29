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

import com.b3dgs.lionengine.render.LightShadows;

/**
 * Sources of the shaders of the shadows of the lights, without header, in the feature set of {@link GlShaders}
 * (ADR-0603, REQ-SPRITE-023).
 */
final class GlShadowShaders
{
    /** Attributes of the shadow program, by index. */
    static final String[] ATTRIBUTES =
    {
        GlShaders.POSITION, "a_edge", "a_size"
    };
    /** Uniform of the fragment stage: the place of the light on the target in pixels, from its bottom-left corner. */
    static final String LIGHT = "u_light";
    /** Uniform of the fragment stage: one over the radius of the light in pixels. */
    static final String SCALE = "u_scale";
    /** Varyings of the program: the ends of the edge and the size of the light, in radius units. */
    private static final String VARYINGS = "varying vec4 v_edge;\nvarying float v_size;\n";
    /** Body of the vertex shader: positions in pixels of the logical frame, Y down, as in the light programs. */
    static final String VERTEX = """
                                 attribute vec2 a_position;
                                 attribute vec4 a_edge;
                                 attribute float a_size;
                                 uniform vec2 u_frame;
                                 """
                                 + VARYINGS
                                 + """
                                   void main()
                                   {
                                       v_edge = a_edge;
                                       v_size = a_size;
                                       gl_Position = vec4(a_position.x * u_frame.x - 1.0,
                                                          1.0 - a_position.y * u_frame.y, 0.0, 1.0);
                                   }
                                   """;
    /**
     * Body of the fragment shader: the part of the source of the light that the edge hides, in the alpha, computed as
     * {@link LightShadows#getHidden(double, double)}. The place of the pixel comes from the fragment coordinates and
     * not from a varying: it is then the same, bit for bit, for two edges that share an end, whose parts add up to the
     * whole light without a seam.
     */
    static final String FRAGMENT = VARYINGS
                                   + "uniform vec2 u_light;\nuniform float u_scale;\nconst float MAX_DEPTH = "
                                   + LightShadows.MAX_DEPTH
                                   + ";\n"
                                   + """
                                     void main()
                                     {
                                         vec2 place = (gl_FragCoord.xy - u_light) * vec2(u_scale, -u_scale);
                                         float span = max(length(place), 0.00001);
                                         vec2 ray = place / span;
                                         vec2 depth = vec2(dot(v_edge.xy, ray), dot(v_edge.zw, ray));
                                         vec2 side = ray.x * v_edge.yw - ray.y * v_edge.xz;
                                         float run = depth.y - depth.x;
                                         run = abs(run) < 0.000001 ? 0.000001 : run;
                                         float far = span * MAX_DEPTH;
                                         vec2 cut = clamp(vec2(-depth.x, far - depth.x) / run, 0.0, 1.0);
                                         vec2 reached = min(depth.x + run * cut, far);
                                         vec2 shown = (side.x + (side.y - side.x) * cut) * span / (span - reached);
                                         vec2 seen = clamp(shown, -v_size, v_size);
                                         gl_FragColor = vec4(0.0, 0.0, 0.0, abs(seen.x - seen.y) / (2.0 * v_size));
                                     }
                                     """;

    /**
     * Private constructor.
     */
    private GlShadowShaders()
    {
        throw new AssertionError();
    }
}
