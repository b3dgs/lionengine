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

import com.b3dgs.lionengine.render.FilterParameter;

/**
 * Sources of the shaders of the renderer, in the GLSL ES 1.00 feature set that compiles as {@code #version 100}
 * (OpenGL ES 2.0) and as {@code #version 120} (desktop OpenGL 2.1) (ADR-0033, ADR-0114, ADR-0124, ADR-0127,
 * ADR-0131).
 *
 * <p>
 * The bodies carry no header: each program is compiled with the header of the shading language version of its context,
 * {@link #vertexHeader(int)} or {@link #fragmentHeader(int)}, which adds the precision qualifier only for version 100.
 * </p>
 *
 * <p>
 * The sprite program draws the entries on the logical frame: positions in logical-frame pixels, Y down, turned into
 * clip coordinates by the uniform {@code u_frame} ({@code 2 / width}, {@code 2 / height}); the texel is multiplied by
 * the color of the vertex (tint and opacity). The present program draws a texture over the whole viewport: the
 * vertices are in clip coordinates and the texture coordinate {@code (0, 0)} is the bottom-left corner of the image.
 * A filter is a fragment shader, run with the present program's vertex shader, which passes {@code v_texCoord}, or
 * with its own vertex shader, compiled with {@link #filterVertexHeader(int)}. Both stages may declare the uniforms
 * {@link #SOURCE}, {@link #SOURCE_SIZE}, {@link #OUTPUT_SIZE}, {@link #TIME}, {@link #FRAME_COUNT}, {@link #ORIGINAL},
 * {@link #ORIGINAL_SIZE} and one {@code float} per parameter of the filter, named as the parameter (ADR-0131,
 * ADR-0135). The standard CRT post filter is such a
 * shader, {@link #CRT_FRAGMENT}, which also reads the logical frame size {@link #FRAME_SIZE} (ADR-0127) and the
 * parameters of {@link FilterParameter#standard(com.b3dgs.lionengine.render.OutputFilter)}; so is the stand-in of the
 * standard {@code HQ2X} scaling filter, {@link #SCALE2X_FRAGMENT} (ADR-0144).
 * </p>
 */
final class GlShaders
{
    /** Shading language version of OpenGL ES 2.0: GLSL ES 1.00. */
    static final int ES_100 = 100;
    /** Shading language version of desktop OpenGL 2.1: GLSL 1.20. */
    static final int DESKTOP_120 = 120;
    /** Start of the version line of a header. */
    private static final String VERSION = "#version ";
    /**
     * Precision of the fragment shaders of version 100, and of the vertex shaders of the filters: the highest
     * precision of the fragment stage of the device, for the {@code float} and {@code int} types.
     */
    private static final String PRECISION = """
                                            #ifdef GL_FRAGMENT_PRECISION_HIGH
                                            precision highp float;
                                            precision highp int;
                                            #else
                                            precision mediump float;
                                            precision mediump int;
                                            #endif
                                            """;
    /** Vertex attribute of the position. */
    static final String POSITION = "a_position";
    /** Vertex attribute of the texture coordinate. */
    static final String TEX_COORD = "a_texCoord";
    /** Vertex attribute of the color. */
    static final String COLOR = "a_color";
    /** Uniform of the sprite program: {@code 2 / width}, {@code 2 / height} of the logical frame. */
    static final String FRAME = "u_frame";
    /** Uniform of the sprite and present programs: the texture unit. */
    static final String TEXTURE = "u_texture";
    /** Uniform of a filter: the source texture unit. */
    static final String SOURCE = "u_source";
    /** Uniform of a filter: the source size in pixels. */
    static final String SOURCE_SIZE = "u_sourceSize";
    /** Uniform of a filter: the output size in pixels. */
    static final String OUTPUT_SIZE = "u_outputSize";
    /** Uniform of a filter: the presentation time in seconds. */
    static final String TIME = "u_time";
    /**
     * Uniform of a filter: the number of frames the backend presented before this one, {@code 0} at the first, an
     * {@code int} (ADR-0131).
     */
    static final String FRAME_COUNT = "u_frameCount";
    /** Uniform of a filter: the original frame, the input of the filter, on texture unit {@code 1} (ADR-0135). */
    static final String ORIGINAL = "u_original";
    /** Uniform of a filter: the size of the original frame in pixels (ADR-0135). */
    static final String ORIGINAL_SIZE = "u_originalSize";
    /** Uniform of the CRT filter only: the logical frame size in pixels, whose rows the scanlines follow. */
    static final String FRAME_SIZE = "u_frameSize";
    /** Turn in radians, as a literal of the shaders. */
    private static final float TURN = 6.2831855F;
    /** Attributes of the sprite program, by index. */
    static final String[] SPRITE_ATTRIBUTES =
    {
        POSITION, TEX_COORD, COLOR
    };
    /** Attributes of the present program and the filters, by index. */
    static final String[] PRESENT_ATTRIBUTES =
    {
        POSITION, TEX_COORD
    };
    /** Start of the body of a shader. */
    private static final String MAIN = "void main()\n{\n";
    /** End of the body of a shader. */
    private static final String END = "}\n";
    /** Position and texture coordinate attributes of a vertex shader. */
    private static final String ATTRIBUTES = "attribute vec2 a_position;\nattribute vec2 a_texCoord;\n";
    /** Varying texture coordinate. */
    private static final String VARYING_TEX_COORD = "varying vec2 v_texCoord;\n";
    /** Varying color of the sprite program. */
    private static final String VARYING_COLOR = "varying vec4 v_color;\n";
    /** Texture uniform of the sprite and present programs. */
    private static final String UNIFORM_TEXTURE = "uniform sampler2D u_texture;\n";
    /** Copy of the texture coordinate of a vertex shader. */
    private static final String COPY_TEX_COORD = "    v_texCoord = a_texCoord;\n";
    /** Body of the vertex shader of the sprite program. */
    static final String SPRITE_VERTEX = ATTRIBUTES
                                        + "attribute vec4 a_color;\nuniform vec2 u_frame;\n"
                                        + VARYING_TEX_COORD
                                        + VARYING_COLOR
                                        + MAIN
                                        + COPY_TEX_COORD
                                        + "    v_color = a_color;\n"
                                        + "    gl_Position = vec4(a_position.x * u_frame.x - 1.0, "
                                        + "1.0 - a_position.y * u_frame.y, 0.0, 1.0);\n"
                                        + END;
    /** Body of the fragment shader of the sprite program. */
    static final String SPRITE_FRAGMENT = UNIFORM_TEXTURE
                                          + VARYING_TEX_COORD
                                          + VARYING_COLOR
                                          + MAIN
                                          + "    gl_FragColor = texture2D(u_texture, v_texCoord) * v_color;\n"
                                          + END;
    /** Body of the vertex shader of the present program and of the filters. */
    static final String PRESENT_VERTEX = ATTRIBUTES
                                         + VARYING_TEX_COORD
                                         + MAIN
                                         + COPY_TEX_COORD
                                         + "    gl_Position = vec4(a_position, 0.0, 1.0);\n"
                                         + END;
    /**
     * Body of the fragment shader of the standard CRT post filter (ADR-0127, ADR-0131), the same computation as the CPU
     * version of {@code render-awt}: the source, the output of the scaling at the geometry size, is read
     * nearest-neighbor through a barrel curvature ({@link FilterParameter#CRT_CURVATURE}), black outside it; each
     * logical row of the frame, counted from the top, is a scanline bright in its upper half and darker in its lower
     * half ({@link FilterParameter#CRT_SCANLINE}, a sine of the position in the row); a vignette darkens the corners
     * ({@link FilterParameter#CRT_VIGNETTE}); an aperture grille keeps one channel of each device column in turn, red,
     * green then blue from the left, and darkens the other two ({@link FilterParameter#CRT_MASK}). Opaque.
     */
    static final String CRT_FRAGMENT = "uniform sampler2D u_source;\nuniform vec2 u_outputSize;\n"
                                       + "uniform vec2 u_frameSize;\nuniform float scanline;\n"
                                       + "uniform float mask;\nuniform float curvature;\n"
                                       + "uniform float vignette;\n"
                                       + VARYING_TEX_COORD
                                       + MAIN
                                       + "    vec2 centered = v_texCoord * 2.0 - 1.0;\n"
                                       + "    centered *= 1.0 + curvature * centered.yx * centered.yx;\n"
                                       + "    vec2 uv = centered * 0.5 + 0.5;\n"
                                       + "    float row = fract((1.0 - uv.y) * u_frameSize.y);\n"
                                       + "    float scan = 1.0 - scanline * (0.5 - 0.5 * sin("
                                       + TURN
                                       + " * row));\n"
                                       + "    float shade = 1.0 - vignette * 0.5 * dot(centered, centered);\n"
                                       + "    float inside = step(0.0, uv.x) * step(uv.x, 1.0) * step(0.0, uv.y)"
                                       + " * step(uv.y, 1.0);\n"
                                       + "    float column = mod(floor(v_texCoord.x * u_outputSize.x), 3.0);\n"
                                       + "    vec3 phosphor = vec3(step(column, 0.5), step(0.5, column) * step(column,"
                                       + " 1.5), step(1.5, column));\n"
                                       + "    vec3 grille = mix(vec3(1.0 - mask), vec3(1.0), phosphor);\n"
                                       + "    float light = scan * shade * inside;\n"
                                       + "    gl_FragColor = vec4(texture2D(u_source, uv).rgb * light * grille, 1.0);\n"
                                       + END;
    /**
     * Body of the fragment shader of {@code Scale2x} (AdvMAME2x), the stand-in of {@code HQ2X} (ADR-0063, ADR-0144):
     * the source doubled on each axis, each output pixel one quarter of a source pixel {@code E}; when the pixels above
     * and below differ and the pixels left and right differ, a quarter takes the color of its two neighbors on its side
     * if they are equal, otherwise it keeps {@code E}. The neighbors beyond an edge are the edge pixel, the texture
     * being clamped to its edges; the colors are compared without their alpha, the frame being opaque. The same
     * computation as {@code Scale2x} of {@code render-awt}. Opaque.
     */
    static final String SCALE2X_FRAGMENT = "uniform sampler2D u_source;\nuniform vec2 u_sourceSize;\n"
                                           + VARYING_TEX_COORD
                                           + MAIN
                                           + "    vec2 texel = 1.0 / u_sourceSize;\n"
                                           + "    vec2 side = step(0.5, fract(v_texCoord * u_sourceSize)) * 2.0"
                                           + " - 1.0;\n"
                                           + "    vec3 e = texture2D(u_source, v_texCoord).rgb;\n"
                                           + "    vec3 b = texture2D(u_source, v_texCoord + vec2(0.0, texel.y)).rgb;\n"
                                           + "    vec3 h = texture2D(u_source, v_texCoord - vec2(0.0, texel.y)).rgb;\n"
                                           + "    vec3 d = texture2D(u_source, v_texCoord - vec2(texel.x, 0.0)).rgb;\n"
                                           + "    vec3 f = texture2D(u_source, v_texCoord + vec2(texel.x, 0.0)).rgb;\n"
                                           + "    vec3 across = texture2D(u_source, v_texCoord + vec2(side.x * texel.x,"
                                           + " 0.0)).rgb;\n"
                                           + "    vec3 along = texture2D(u_source, v_texCoord + vec2(0.0, side.y *"
                                           + " texel.y)).rgb;\n"
                                           + "    bool corner = b != h && d != f && across == along;\n"
                                           + "    gl_FragColor = vec4(corner ? across : e, 1.0);\n"
                                           + END;
    /** Body of the fragment shader of the present program: the presented frame is opaque. */
    static final String PRESENT_FRAGMENT = UNIFORM_TEXTURE
                                           + VARYING_TEX_COORD
                                           + MAIN
                                           + "    gl_FragColor = vec4(texture2D(u_texture, v_texCoord).rgb, 1.0);\n"
                                           + END;

    /**
     * Tells whether the renderer compiles its shaders for a shading language version.
     *
     * @param version The version, as {@code GlContext.getShadingLanguageVersion()} gives it.
     * @return {@code true} for {@value #ES_100} and {@value #DESKTOP_120}.
     */
    static boolean isSupported(int version)
    {
        return version == ES_100 || version == DESKTOP_120;
    }

    /**
     * Returns the header of a vertex shader: the version line.
     *
     * @param version The shading language version, {@value #ES_100} or {@value #DESKTOP_120}.
     * @return The header.
     */
    static String vertexHeader(int version)
    {
        return VERSION + version + '\n';
    }

    /**
     * Returns the header of a fragment shader: the version line, then for version {@value #ES_100} the highest
     * fragment precision of the device; desktop GLSL 1.20 has no precision qualifier.
     *
     * @param version The shading language version, {@value #ES_100} or {@value #DESKTOP_120}.
     * @return The header.
     */
    static String fragmentHeader(int version)
    {
        if (version == ES_100)
        {
            return vertexHeader(version) + PRECISION;
        }
        return vertexHeader(version);
    }

    /**
     * Returns the header of the vertex shader of a filter: the header of a fragment shader, so that under version
     * {@value #ES_100} both stages have the same default precision and may declare the same uniforms, which GLSL ES
     * 1.00 links only at the same precision (ADR-0131).
     *
     * @param version The shading language version, {@value #ES_100} or {@value #DESKTOP_120}.
     * @return The header.
     */
    static String filterVertexHeader(int version)
    {
        return fragmentHeader(version);
    }

    /**
     * Private constructor.
     */
    private GlShaders()
    {
        throw new AssertionError();
    }
}
