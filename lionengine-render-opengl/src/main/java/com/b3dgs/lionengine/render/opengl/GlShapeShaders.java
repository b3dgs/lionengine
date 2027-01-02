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

import java.util.List;

import com.b3dgs.lionengine.render.FilterParameter;

/**
 * Sources of the shape programs, which draw the triangles of the entries with a mesh or a material (ADR-0581,
 * ADR-0582): the vertex shader, and around the function {@code shade} of the game, the functions it may call and the
 * {@code main} that applies the tint and the opacity. The program of an entry with a raster reads each texel with the
 * color of its slot on the line of the fragment (ADR-0618), as the raster program does (ADR-0248).
 *
 * <p>
 * A fragment reads a texel at its center, computed from a whole number, so that no rounding of the device reaches the
 * neighbor of the picture in an atlas; the source rectangle, the same at the three vertices, is rounded back to whole
 * numbers after its interpolation. In a smooth texture it reads the point itself, kept half a texel inside the
 * rectangle so that no neighbor of the picture is mixed, and the color, premultiplied in the texture, is divided by its
 * alpha: a shader of a game gets a straight color from any texture (ADR-0643).
 * </p>
 */
final class GlShapeShaders
{
    /** Vertex attribute: the source rectangle of the entry in texels, left, top, width and height. */
    static final String RECTANGLE = "a_rect";
    /** Uniform: the texture unit of the second texture of the material. */
    static final String DETAIL = "u_detail";
    /**
     * Uniform: {@code 1} when the material has a second texture, {@code 2} when it has one whose colors are
     * premultiplied, {@code 0} otherwise.
     */
    static final String DETAILED = "u_detailed";
    /** Uniform: {@code 1} when the picture repeats beyond its rectangle, {@code 0} when its edge does. */
    static final String REPEAT = "u_repeat";
    /**
     * Uniform of the entries with a raster: the place of the first texel of their texture in the texture of the index
     * map, in texels.
     */
    static final String MAP_SHIFT = "u_mapShift";
    /** Uniform: {@code 1} when the texels of the picture are mixed (ADR-0643), {@code 0} to read the nearest one. */
    static final String SMOOTH = "u_smooth";
    /** Attributes, by index. */
    static final String[] ATTRIBUTES =
    {
        GlShaders.POSITION, GlShaders.TEX_COORD, GlShaders.COLOR, RECTANGLE
    };
    /** Body of the vertex shader: the place in frame pixels, the point of the picture, the color, the rectangle. */
    static final String VERTEX = """
            attribute vec2 a_position;
            attribute vec2 a_texCoord;
            attribute vec4 a_color;
            attribute vec4 a_rect;
            uniform vec2 u_frame;
            varying vec2 v_texCoord;
            varying vec4 v_color;
            varying vec4 v_rect;
            void main()
            {
                v_texCoord = a_texCoord;
                v_color = a_color;
                v_rect = a_rect;
                gl_Position = vec4(a_position.x * u_frame.x - 1.0, 1.0 - a_position.y * u_frame.y, 0.0, 1.0);
            }
            """;
    /** Function of an entry without material: its picture unchanged. */
    static final String PLAIN = """
            vec4 shade(vec2 pixel, vec4 color)
            {
                return color;
            }
            """;
    /** End of a program that draws colors, premultiplied as those of the sprite program (ADR-0196). */
    static final String COLORS = """
            void main()
            {
                vec4 color = u_shape();
                gl_FragColor = vec4(color.rgb * color.a, color.a);
            }
            """;
    /**
     * End of the program of the normal image: a pixel covered by at least half has no normal, the others are left as
     * they are.
     */
    static final String HOLES = """
            void main()
            {
                if (u_shape().a < 0.5)
                {
                    discard;
                }
                gl_FragColor = vec4(0.0);
            }
            """;
    /** Texture of the entries. */
    private static final String PICTURE = """
            uniform sampler2D u_texture;
            uniform vec2 u_texel;
            uniform float u_premultiplied;
            vec4 u_straight(vec4 color, float premultiplied)
            {
                return vec4(color.rgb / mix(1.0, max(color.a, 0.00390625), premultiplied), color.a);
            }
            """;
    /** Function that reads the texel of the texture around a center. */
    private static final String READ = """
            vec4 u_read(vec2 center)
            {
                return u_straight(texture2D(u_texture, center * u_texel), u_premultiplied);
            }
            """;
    /**
     * The same function with a raster: the slot of the texel is the column of the line palette, the line of the
     * fragment its row, and the alpha of the palette tells whether the color is replaced (ADR-0248).
     */
    private static final String READ_RASTER = """
            uniform sampler2D u_indexMap;
            uniform sampler2D u_palette;
            uniform vec2 u_mapShift;
            uniform vec2 u_mapTexel;
            uniform vec2 u_line;
            vec4 u_read(vec2 center)
            {
                vec4 color = u_straight(texture2D(u_texture, center * u_texel), u_premultiplied);
                float slot = texture2D(u_indexMap, (center + u_mapShift) * u_mapTexel).r;
                float line = (u_line.x - gl_FragCoord.y) * u_line.y;
                vec4 replaced = texture2D(u_palette, vec2(slot, line));
                return vec4(mix(color.rgb, replaced.rgb, replaced.a), color.a);
            }
            """;
    /** Uniforms, varyings and functions before the function of the game, after the one that reads a texel. */
    private static final String BEFORE = """
            uniform sampler2D u_detail;
            uniform float u_repeat;
            uniform float u_detailed;
            uniform float u_smooth;
            varying vec2 v_texCoord;
            varying vec4 v_color;
            varying vec4 v_rect;
            vec4 u_rectangle()
            {
                return floor(v_rect + 0.5);
            }
            vec2 pictureSize()
            {
                return u_rectangle().zw;
            }
            vec4 texel(vec2 pixel)
            {
                vec4 inside = u_rectangle();
                vec2 cell = floor(pixel);
                vec2 kept = clamp(cell, vec2(0.0), inside.zw - 1.0);
                float shown = kept == cell ? 1.0 : 0.0;
                if (u_repeat > 0.5)
                {
                    kept = floor(mod(cell + 0.5, inside.zw));
                    shown = 1.0;
                }
                if (u_smooth > 0.5)
                {
                    vec2 place = u_repeat > 0.5 ? mod(pixel, inside.zw) : pixel;
                    kept = clamp(place - 0.5, vec2(0.0), inside.zw - 1.0);
                }
                return u_read(inside.xy + kept + 0.5) * shown;
            }
            vec4 detail(vec2 coord)
            {
                vec4 color = u_straight(texture2D(u_detail, fract(coord)), step(1.5, u_detailed));
                return mix(vec4(1.0), color, min(u_detailed, 1.0));
            }
            """;
    /** Function called by the {@code main}: the color of the fragment, straight alpha. */
    private static final String AFTER = """
            vec4 u_shape()
            {
                vec2 size = pictureSize();
                vec2 last = size - 0.00390625;
                vec2 pixel = clamp(v_texCoord, vec2(0.0), last);
                if (u_repeat > 0.5)
                {
                    pixel = min(mod(v_texCoord, size), last);
                }
                return clamp(shade(pixel, texel(pixel)), 0.0, 1.0) * v_color;
            }
            """;
    /** Makes the lines of the file of the game numbered from one in the errors of a driver. */
    private static final String FIRST_LINE = "#line 0\n";

    /**
     * Returns the source of a fragment shader.
     *
     * @param version The shading language version.
     * @param parameters The parameters of the shader.
     * @param shade The source that defines the function {@code shade}.
     * @param end The end of the source, {@link #COLORS} or {@link #HOLES}.
     * @param rastered {@code true} for the entries with a raster.
     * @return The source.
     */
    static String fragment(int version, List<FilterParameter> parameters, String shade, String end, boolean rastered)
    {
        final String header = rastered ? GlShaders.rasterFragmentHeader(version) : GlShaders.fragmentHeader(version);
        final StringBuilder source = new StringBuilder(header).append(PICTURE)
                                                              .append(rastered ? READ_RASTER : READ)
                                                              .append(BEFORE);
        for (final FilterParameter parameter : parameters)
        {
            source.append("uniform float ").append(parameter.name()).append(";\n");
        }
        return source.append(FIRST_LINE).append(shade).append('\n').append(AFTER).append(end).toString();
    }

    /**
     * Private constructor.
     */
    private GlShapeShaders()
    {
        throw new AssertionError();
    }
}
