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

/**
 * Draws a texture over a viewport of the bound framebuffer: the present program, its quad, and the programs of the
 * custom filters, which share its vertex shader and its quad (ADR-0062, ADR-0064, ADR-0114, REQ-FILTER-002).
 *
 * <p>
 * The quad covers the whole viewport; its texture coordinate {@code (0, 0)} is the bottom-left corner of the texture,
 * so a render target is drawn upright. The present program draws the texture opaque, sampled with nearest-neighbor or
 * bilinear filtering. Its objects are made at the first draw of each context. Thread: the thread of the context.
 * </p>
 */
final class GlPresenter
{
    /** Bytes of a {@code float}. */
    private static final int FLOAT_BYTES = 4;
    /** Components of a position or a texture coordinate. */
    private static final int PAIR = 2;
    /** Bytes of a vertex of the quad: position and texture coordinate. */
    private static final int STRIDE = 2 * PAIR * FLOAT_BYTES;
    /** Vertices of the quad, a triangle strip. */
    private static final int VERTICES = 4;
    /** Index of the color attribute of the sprite program, unused here. */
    private static final int COLOR_ATTRIBUTE = 2;
    /** Quad over the whole viewport: clip position, then texture coordinate, by vertex. */
    private static final float[] QUAD =
    {
        -1.0F, -1.0F, 0.0F, 0.0F, 1.0F, -1.0F, 1.0F, 0.0F, -1.0F, 1.0F, 0.0F, 1.0F, 1.0F, 1.0F, 1.0F, 1.0F
    };

    /** Values of the quad. */
    private final FloatBuffer quadValues = ByteBuffer.allocateDirect(QUAD.length * FLOAT_BYTES)
                                               .order(ByteOrder.nativeOrder())
                                               .asFloatBuffer();
    /** Scratch array of names. */
    private final int[] names = new int[1];
    /** Generation of the context the objects were made in, {@code 0} before. */
    private int generation;
    /** Present program. */
    private int program;
    /** Location of the texture uniform of the present program. */
    private int textureLocation;
    /** Vertex buffer of the quad. */
    private int quadBuffer;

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
        for (int i = 0; i < QUAD.length; i++)
        {
            quadValues.put(i, QUAD[i]);
        }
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
     * Draws the quad with the program in use, the texture bound to unit {@code 0}.
     *
     * @param gl The binding.
     * @param texture The texture name.
     * @param filter The sampling, {@link GlValues#NEAREST} or {@link GlValues#LINEAR}.
     */
    void drawQuad(Gl gl, int texture, int filter)
    {
        gl.glActiveTexture(GlValues.TEXTURE0);
        gl.glBindTexture(GlValues.TEXTURE_2D, texture);
        gl.glTexParameteri(GlValues.TEXTURE_2D, GlValues.TEXTURE_MIN_FILTER, filter);
        gl.glTexParameteri(GlValues.TEXTURE_2D, GlValues.TEXTURE_MAG_FILTER, filter);
        gl.glBindBuffer(GlValues.ARRAY_BUFFER, quadBuffer);
        gl.glEnableVertexAttribArray(0);
        gl.glVertexAttribPointer(0, PAIR, GlValues.FLOAT, false, STRIDE, 0);
        gl.glEnableVertexAttribArray(1);
        gl.glVertexAttribPointer(1, PAIR, GlValues.FLOAT, false, STRIDE, PAIR * FLOAT_BYTES);
        gl.glDisableVertexAttribArray(COLOR_ATTRIBUTE);
        gl.glDrawArrays(GlValues.TRIANGLE_STRIP, 0, VERTICES);
    }
}
