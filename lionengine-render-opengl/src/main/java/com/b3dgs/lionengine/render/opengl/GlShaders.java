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
 * Sources of the shaders of the renderer, GLSL ES 1.00 (ADR-0033, ADR-0114).
 *
 * <p>
 * The sprite program draws the entries on the logical frame: positions in logical-frame pixels, Y down, turned into
 * clip coordinates by the uniform {@code u_frame} ({@code 2 / width}, {@code 2 / height}); the texel is multiplied by
 * the color of the vertex (tint and opacity). The present program draws a texture over the whole viewport: the
 * vertices are in clip coordinates and the texture coordinate {@code (0, 0)} is the bottom-left corner of the image.
 * Custom filter shaders are fragment shaders of the present program's vertex shader: they read the varying
 * {@code v_texCoord} and may declare the uniforms {@link #SOURCE}, {@link #SOURCE_SIZE}, {@link #OUTPUT_SIZE} and
 * {@link #TIME}.
 * </p>
 */
final class GlShaders
{
    /** Header of every vertex shader. */
    static final String VERTEX_HEADER = "#version 100\n";
    /** Header of every fragment shader: the highest precision the device has. */
    static final String FRAGMENT_HEADER = VERTEX_HEADER
                                          + "#ifdef GL_FRAGMENT_PRECISION_HIGH\n"
                                          + "precision highp float;\n"
                                          + "#else\n"
                                          + "precision mediump float;\n"
                                          + "#endif\n";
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
    /** Vertex shader of the sprite program. */
    static final String SPRITE_VERTEX = VERTEX_HEADER
                                        + ATTRIBUTES
                                        + "attribute vec4 a_color;\nuniform vec2 u_frame;\n"
                                        + VARYING_TEX_COORD
                                        + VARYING_COLOR
                                        + MAIN
                                        + COPY_TEX_COORD
                                        + "    v_color = a_color;\n"
                                        + "    gl_Position = vec4(a_position.x * u_frame.x - 1.0, "
                                        + "1.0 - a_position.y * u_frame.y, 0.0, 1.0);\n"
                                        + END;
    /** Fragment shader of the sprite program. */
    static final String SPRITE_FRAGMENT = FRAGMENT_HEADER
                                          + UNIFORM_TEXTURE
                                          + VARYING_TEX_COORD
                                          + VARYING_COLOR
                                          + MAIN
                                          + "    gl_FragColor = texture2D(u_texture, v_texCoord) * v_color;\n"
                                          + END;
    /** Vertex shader of the present program and of the filters. */
    static final String PRESENT_VERTEX = VERTEX_HEADER
                                         + ATTRIBUTES
                                         + VARYING_TEX_COORD
                                         + MAIN
                                         + COPY_TEX_COORD
                                         + "    gl_Position = vec4(a_position, 0.0, 1.0);\n"
                                         + END;
    /** Fragment shader of the present program: the presented frame is opaque. */
    static final String PRESENT_FRAGMENT = FRAGMENT_HEADER
                                           + UNIFORM_TEXTURE
                                           + VARYING_TEX_COORD
                                           + MAIN
                                           + "    gl_FragColor = vec4(texture2D(u_texture, v_texCoord).rgb, 1.0);\n"
                                           + END;

    /**
     * Private constructor.
     */
    private GlShaders()
    {
        throw new AssertionError();
    }
}
