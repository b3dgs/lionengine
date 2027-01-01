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

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

import com.b3dgs.lionengine.render.RenderStage;

/**
 * Draws a texture over a viewport of the bound framebuffer: the present program, its quads, and the quads of the
 * passes of the filters (ADR-0062, ADR-0064, ADR-0114, ADR-0135, REQ-FILTER-002, REQ-FILTER-007).
 *
 * <p>
 * The quad covers the whole viewport; its texture coordinate {@code (0, 0)} is the bottom-left corner of the texture,
 * so a render target is drawn upright; the flipped quad reads the texture upside down. The present program draws the
 * texture opaque, sampled with nearest-neighbor or bilinear filtering. The passes of the engine format draw the quad
 * with their program; the passes of the libretro format draw the libretro quad: {@code VertexCoord} and
 * {@code TexCoord} from {@code (0, 0)} to {@code (1, 1)} and an opaque white {@code COLOR}, its vertical position
 * flipped for the last pass. Its objects are made at the first draw of each context. Thread: the thread of the
 * context.
 * </p>
 */
final class GlPresenter
{
    /** Bytes of a {@code float}. */
    private static final int FLOAT_BYTES = 4;
    /** Components of a position or a texture coordinate. */
    private static final int PAIR = 2;
    /** Components of a color. */
    private static final int COLOR = 4;
    /** Bytes of a vertex of the quad: position and texture coordinate. */
    private static final int STRIDE = 2 * PAIR * FLOAT_BYTES;
    /** Bytes of a vertex of the libretro quad: position, texture coordinate and color. */
    private static final int LIBRETRO_STRIDE = (2 * PAIR + COLOR) * FLOAT_BYTES;
    /** Vertices of the quad, a triangle strip. */
    private static final int VERTICES = 4;
    /** Index of the color attribute of the sprite program, unused here. */
    private static final int COLOR_ATTRIBUTE = 2;
    /**
     * Quads over the whole viewport: clip position, then texture coordinate, by vertex; the quad, then the flipped
     * quad.
     */
    private static final float[] QUAD =
    {
        -1.0F, -1.0F, 0.0F, 0.0F, 1.0F, -1.0F, 1.0F, 0.0F, -1.0F, 1.0F, 0.0F, 1.0F, 1.0F, 1.0F, 1.0F, 1.0F,
        -1.0F, -1.0F, 0.0F, 1.0F, 1.0F, -1.0F, 1.0F, 1.0F, -1.0F, 1.0F, 0.0F, 0.0F, 1.0F, 1.0F, 1.0F, 0.0F
    };
    /**
     * Libretro quads: {@code VertexCoord}, {@code TexCoord}, {@code COLOR}, by vertex; the quad, then the quad whose
     * vertical position is flipped.
     */
    private static final float[] LIBRETRO_QUAD =
    {
        0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 1.0F, 1.0F, 1.0F, 1.0F, 0.0F, 1.0F, 0.0F, 1.0F, 1.0F, 1.0F, 1.0F,
        0.0F, 1.0F, 0.0F, 1.0F, 1.0F, 1.0F, 1.0F, 1.0F, 1.0F, 1.0F, 1.0F, 1.0F, 1.0F, 1.0F, 1.0F, 1.0F,
        0.0F, 1.0F, 0.0F, 0.0F, 1.0F, 1.0F, 1.0F, 1.0F, 1.0F, 1.0F, 1.0F, 0.0F, 1.0F, 1.0F, 1.0F, 1.0F,
        0.0F, 0.0F, 0.0F, 1.0F, 1.0F, 1.0F, 1.0F, 1.0F, 1.0F, 0.0F, 1.0F, 1.0F, 1.0F, 1.0F, 1.0F, 1.0F
    };

    /**
     * Copies values into a direct buffer in native order.
     *
     * @param values The values.
     * @return The buffer.
     */
    private static FloatBuffer values(float[] values)
    {
        final FloatBuffer buffer = ByteBuffer.allocateDirect(values.length * FLOAT_BYTES)
                                             .order(ByteOrder.nativeOrder())
                                             .asFloatBuffer();
        for (int i = 0; i < values.length; i++)
        {
            buffer.put(i, values[i]);
        }
        return buffer;
    }

    /**
     * Draws a quad of the bound vertex buffer with the program in use.
     *
     * @param gl The binding.
     * @param first The first vertex of the quad.
     */
    private static void strip(Gl gl, int first)
    {
        gl.glEnableVertexAttribArray(0);
        gl.glVertexAttribPointer(0, PAIR, GlValues.FLOAT, false, STRIDE, 0);
        gl.glEnableVertexAttribArray(1);
        gl.glVertexAttribPointer(1, PAIR, GlValues.FLOAT, false, STRIDE, PAIR * FLOAT_BYTES);
        gl.glDisableVertexAttribArray(COLOR_ATTRIBUTE);
        gl.glDrawArrays(GlValues.TRIANGLE_STRIP, first, VERTICES);
    }

    /** Values of the quad of a clip rectangle. */
    private final FloatBuffer clipValues = values(new float[VERTICES * 2 * PAIR]);
    /** Values of the quads. */
    private final FloatBuffer quadValues = values(QUAD);
    /** Values of the libretro quads. */
    private final FloatBuffer libretroValues = values(LIBRETRO_QUAD);
    /** Scratch array of names. */
    private final int[] names = new int[1];
    /** Generation of the context the objects were made in, {@code 0} before. */
    private int generation;
    /** Present program. */
    private int program;
    /** Location of the texture uniform of the present program. */
    private int textureLocation;
    /** Vertex buffer of the quads. */
    private int quadBuffer;
    /** Vertex buffer of the libretro quads. */
    private int libretroBuffer;
    /** Vertex buffer of the quad of a clip rectangle. */
    private int clipBuffer;

    /** Source of the vertex shader, with its header. */
    private final String vertex;
    /** Source of the fragment shader, with its header. */
    private final String fragment;

    /**
     * Creates the presenter; its objects are made at the first draw.
     *
     * @param version The shading language version of the contexts, {@value GlShaders#ES_100} or
     *            {@value GlShaders#DESKTOP_120}.
     */
    GlPresenter(int version)
    {
        vertex = GlShaders.vertexHeader(version) + GlShaders.PRESENT_VERTEX;
        fragment = GlShaders.fragmentHeader(version) + GlShaders.PRESENT_FRAGMENT;
    }

    /**
     * Makes the program and the quad in a new context.
     *
     * @param gl The binding.
     * @param current The generation of the current context.
     */
    void prepare(Gl gl, int current)
    {
        if (generation != current)
        {
            program = GlPrograms.link(gl, vertex, fragment, GlShaders.PRESENT_ATTRIBUTES);
            generation = current;
            textureLocation = gl.glGetUniformLocation(program, GlShaders.TEXTURE);
            gl.glGenBuffers(1, names, 0);
            quadBuffer = names[0];
            gl.glBindBuffer(GlValues.ARRAY_BUFFER, quadBuffer);
            gl.glBufferData(GlValues.ARRAY_BUFFER, QUAD.length * FLOAT_BYTES, quadValues, GlValues.STATIC_DRAW);
            gl.glGenBuffers(1, names, 0);
            libretroBuffer = names[0];
            gl.glBindBuffer(GlValues.ARRAY_BUFFER, libretroBuffer);
            gl.glBufferData(GlValues.ARRAY_BUFFER,
                            LIBRETRO_QUAD.length * FLOAT_BYTES,
                            libretroValues,
                            GlValues.STATIC_DRAW);
            gl.glGenBuffers(1, names, 0);
            clipBuffer = names[0];
        }
    }

    /**
     * Draws a texture opaque over a viewport of the bound framebuffer.
     *
     * @param gl The binding.
     * @param texture The texture name.
     * @param filter The sampling, {@link GlValues#NEAREST} or {@link GlValues#LINEAR}.
     */
    void draw(Gl gl, int texture, int filter)
    {
        gl.glUseProgram(program);
        gl.glUniform1i(textureLocation, 0);
        drawQuad(gl, texture, filter);
    }

    /**
     * Draws the part of a texture inside the viewport of a stage at the same place of the bound target, which has the
     * size of the texture, with nearest-neighbor sampling. The quad has the edges of the viewport clipped to the target
     * and does not rely on the scissor test to cut it: the software renderer of macOS loses a triangle of a quad larger
     * than the scissor rectangle on Apple silicon.
     *
     * @param gl The binding.
     * @param source The texture drawn, of the size of the bound target.
     * @param stage The stage, whose viewport meets the target.
     */
    void drawInside(Gl gl, GlTarget source, RenderStage stage)
    {
        final int width = source.getWidth();
        final int height = source.getHeight();
        final double left = stage.getClipLeft(width) / (double) width;
        final double right = stage.getClipRight(width) / (double) width;
        final double bottom = (height - stage.getClipBottom(height)) / (double) height;
        final double top = (height - stage.getClipTop(height)) / (double) height;
        putCorner(0, left, bottom);
        putCorner(1, right, bottom);
        putCorner(2, left, top);
        putCorner(VERTICES - 1, right, top);

        gl.glUseProgram(program);
        gl.glUniform1i(textureLocation, 0);
        bind(gl, GlValues.TEXTURE0, source.getTexture(), GlValues.NEAREST);
        gl.glBindBuffer(GlValues.ARRAY_BUFFER, clipBuffer);
        gl.glBufferData(GlValues.ARRAY_BUFFER, VERTICES * STRIDE, clipValues, GlValues.DYNAMIC_DRAW);
        strip(gl, 0);
    }

    /**
     * Draws a texture opaque and upside down over a viewport of the bound framebuffer.
     *
     * @param gl The binding.
     * @param texture The texture name.
     * @param filter The sampling, {@link GlValues#NEAREST} or {@link GlValues#LINEAR}.
     */
    void drawFlipped(Gl gl, int texture, int filter)
    {
        gl.glUseProgram(program);
        gl.glUniform1i(textureLocation, 0);
        drawQuadFlipped(gl, texture, filter);
    }

    /**
     * Draws a texture on the whole viewport, its first row at the bottom, with the program in use.
     *
     * @param gl The binding.
     * @param texture The GL texture.
     * @param filter The sampling of the texture.
     */
    void drawQuadFlipped(Gl gl, int texture, int filter)
    {
        bind(gl, GlValues.TEXTURE0, texture, filter);
        quad(gl, VERTICES);
    }

    /**
     * Binds a texture to a unit and sets its sampling; the unit {@code 0} stays active.
     *
     * @param gl The binding.
     * @param unit The unit, {@link GlValues#TEXTURE0} or {@link GlValues#TEXTURE1}.
     * @param texture The texture name.
     * @param filter The sampling, {@link GlValues#NEAREST} or {@link GlValues#LINEAR}.
     */
    static void bind(Gl gl, int unit, int texture, int filter)
    {
        gl.glActiveTexture(unit);
        gl.glBindTexture(GlValues.TEXTURE_2D, texture);
        gl.glTexParameteri(GlValues.TEXTURE_2D, GlValues.TEXTURE_MIN_FILTER, filter);
        gl.glTexParameteri(GlValues.TEXTURE_2D, GlValues.TEXTURE_MAG_FILTER, filter);
        if (unit != GlValues.TEXTURE0)
        {
            gl.glActiveTexture(GlValues.TEXTURE0);
        }
    }

    /**
     * Draws the quad with the program in use, the texture bound to unit {@code 0}.
     *
     * @param gl The binding.
     * @param texture The texture name.
     * @param filter The sampling, {@link GlValues#NEAREST} or {@link GlValues#LINEAR}.
     */
    void drawQuad(Gl gl, int texture, int filter)
    {
        bind(gl, GlValues.TEXTURE0, texture, filter);
        quad(gl, 0);
    }

    /**
     * Draws the quad with the program of a pass of the engine format in use, its textures bound.
     *
     * @param gl The binding.
     */
    void drawPass(Gl gl)
    {
        quad(gl, 0);
    }

    /**
     * Draws the libretro quad with the program of a pass of the libretro format in use, its textures bound; the
     * attributes of the texture coordinates of the original frame and of the previous pass read the texture coordinate.
     *
     * @param gl The binding.
     * @param flipped {@code true} to flip the vertical position, for the last pass drawing into the output.
     */
    void drawLibretro(Gl gl, boolean flipped)
    {
        final int texCoord = PAIR * FLOAT_BYTES;
        gl.glBindBuffer(GlValues.ARRAY_BUFFER, libretroBuffer);
        gl.glEnableVertexAttribArray(0);
        gl.glVertexAttribPointer(0, PAIR, GlValues.FLOAT, false, LIBRETRO_STRIDE, 0);
        gl.glEnableVertexAttribArray(1);
        gl.glVertexAttribPointer(1, PAIR, GlValues.FLOAT, false, LIBRETRO_STRIDE, texCoord);
        gl.glEnableVertexAttribArray(GlLibretroProgram.COLOR_INDEX);
        gl.glVertexAttribPointer(GlLibretroProgram.COLOR_INDEX,
                                 COLOR,
                                 GlValues.FLOAT,
                                 false,
                                 LIBRETRO_STRIDE,
                                 2 * texCoord);
        gl.glEnableVertexAttribArray(GlLibretroProgram.ORIGINAL_INDEX);
        gl.glVertexAttribPointer(GlLibretroProgram.ORIGINAL_INDEX,
                                 PAIR,
                                 GlValues.FLOAT,
                                 false,
                                 LIBRETRO_STRIDE,
                                 texCoord);
        gl.glEnableVertexAttribArray(GlLibretroProgram.PREVIOUS_INDEX);
        gl.glVertexAttribPointer(GlLibretroProgram.PREVIOUS_INDEX,
                                 PAIR,
                                 GlValues.FLOAT,
                                 false,
                                 LIBRETRO_STRIDE,
                                 texCoord);
        gl.glDrawArrays(GlValues.TRIANGLE_STRIP, flipped ? VERTICES : 0, VERTICES);
        gl.glDisableVertexAttribArray(GlLibretroProgram.ORIGINAL_INDEX);
        gl.glDisableVertexAttribArray(GlLibretroProgram.PREVIOUS_INDEX);
    }

    /**
     * Draws one of the quads with the program in use.
     *
     * @param gl The binding.
     * @param first The first vertex of the quad: {@code 0} for the quad, {@link #VERTICES} for the flipped one.
     */
    private void quad(Gl gl, int first)
    {
        gl.glBindBuffer(GlValues.ARRAY_BUFFER, quadBuffer);
        strip(gl, first);
    }

    /**
     * Writes a vertex of the quad of a clip rectangle.
     *
     * @param vertex The index of the vertex.
     * @param x The horizontal texture coordinate, the same part of the width of the target.
     * @param y The vertical texture coordinate, the same part of the height of the target from its bottom.
     */
    private void putCorner(int vertex, double x, double y)
    {
        final int index = vertex * 2 * PAIR;
        clipValues.put(index, (float) (2.0 * x - 1.0));
        clipValues.put(index + 1, (float) (2.0 * y - 1.0));
        clipValues.put(index + PAIR, (float) x);
        clipValues.put(index + PAIR + 1, (float) y);
    }
}
