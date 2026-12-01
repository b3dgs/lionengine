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

import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.ShortBuffer;

import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * Sprite pass of the OpenGL renderer: draws the entries of a command buffer on the logical frame, a render target of
 * the logical frame size cleared to opaque black (ADR-0026, ADR-0114, REQ-SPRITE-008, REQ-SPRITE-010).
 *
 * <p>
 * The entries are drawn by ascending layer, then submission order, as quads of {@link GlQuads}, in batches of at most
 * {@link #BATCH_QUADS} quads that share a texture and a viewport; each viewport clips its entries with the scissor
 * test. The source color is blended over the frame with its opacity, and the frame keeps an opaque alpha. An entry
 * whose texture is not alive, or whose source rectangle has no part inside its texture, draws nothing. The program, the
 * buffers and the target are made at the first frame of each context. A frame allocates nothing. Thread: the thread of
 * the context.
 * </p>
 */
final class GlSprites
{
    /** Maximum number of quads drawn by one call. */
    static final int BATCH_QUADS = 1024;
    /** Indices of a quad: two triangles. */
    private static final int INDICES_PER_QUAD = 6;
    /** Bytes of a {@code float}. */
    private static final int FLOAT_BYTES = 4;
    /** Bytes of a {@code short}. */
    private static final int SHORT_BYTES = 2;
    /** Components of a position or a texture coordinate. */
    private static final int PAIR = 2;
    /** Components of a color. */
    private static final int COLOR_COMPONENTS = 4;
    /** Index of the color attribute. */
    private static final int COLOR_ATTRIBUTE = 2;
    /** Bytes of a vertex. */
    private static final int STRIDE = GlQuads.FLOATS_PER_VERTEX * FLOAT_BYTES;
    /** Byte offset of the texture coordinate in a vertex. */
    private static final int TEX_COORD_OFFSET = PAIR * FLOAT_BYTES;
    /** Byte offset of the color in a vertex. */
    private static final int COLOR_OFFSET = 2 * PAIR * FLOAT_BYTES;
    /** Corners of the second triangle of a quad, after the first two corners of the first. */
    private static final int[] CORNERS =
    {
        0, 1, 2, 2, 3, 0
    };
    /** No texture handle. */
    private static final int NO_TEXTURE = 0;

    /**
     * Creates the indices of the quads.
     *
     * @return The indices, two triangles per quad, from position {@code 0}.
     */
    private static ShortBuffer createIndices()
    {
        final ShortBuffer indices = ByteBuffer.allocateDirect(BATCH_QUADS * INDICES_PER_QUAD * SHORT_BYTES)
                                              .order(ByteOrder.nativeOrder())
                                              .asShortBuffer();
        for (int quad = 0; quad < BATCH_QUADS; quad++)
        {
            for (int i = 0; i < INDICES_PER_QUAD; i++)
            {
                indices.put(quad * INDICES_PER_QUAD + i, (short) (quad * GlQuads.VERTICES_PER_QUAD + CORNERS[i]));
            }
        }
        return indices;
    }

    /** Quads of the batch being written. */
    private final GlQuads quads = new GlQuads(BATCH_QUADS);
    /** Logical frame. */
    private final GlTarget frame = new GlTarget();
    /** Vertex values sent to the vertex buffer. */
    private final FloatBuffer vertices = ByteBuffer.allocateDirect(BATCH_QUADS * GlQuads.FLOATS_PER_QUAD * FLOAT_BYTES)
                                                   .order(ByteOrder.nativeOrder())
                                                   .asFloatBuffer();
    /** The same values, through the {@link Buffer} methods only (ADR-0044: the covariant overrides need API 34). */
    private final Buffer verticesView = vertices;
    /** Indices of the quads. */
    private final ShortBuffer indices = createIndices();
    /** Scratch array of names. */
    private final int[] names = new int[1];
    /** Logical frame width in pixels. */
    private final int width;
    /** Logical frame height in pixels. */
    private final int height;
    /** Source of the vertex shader, with its header. */
    private final String vertex;
    /** Source of the fragment shader, with its header. */
    private final String fragment;
    /** Generation of the context the objects were made in, {@code 0} before. */
    private int generation;
    /** Sprite program. */
    private int program;
    /** Location of the frame uniform. */
    private int frameLocation;
    /** Location of the texture uniform. */
    private int textureLocation;
    /** Vertex buffer. */
    private int vertexBuffer;
    /** Index buffer. */
    private int indexBuffer;
    /** Texture handle of the batch, {@link #NO_TEXTURE} at the start of a frame. */
    private int texture;
    /** Whether the texture of the batch can be drawn. */
    private boolean drawable;
    /** Left edge of the viewport of the batch. */
    private int viewportX;
    /** Top edge of the viewport of the batch. */
    private int viewportY;
    /** Width of the viewport of the batch, {@code -1} at the start of a frame. */
    private int viewportWidth;
    /** Height of the viewport of the batch. */
    private int viewportHeight;

    /**
     * Creates the pass of a logical frame.
     *
     * @param width The logical frame width in pixels.
     * @param height The logical frame height in pixels.
     * @param version The shading language version of the contexts, {@value GlShaders#ES_100} or
     *            {@value GlShaders#DESKTOP_120}.
     */
    GlSprites(int width, int height, int version)
    {
        this.width = width;
        this.height = height;
        vertex = GlShaders.vertexHeader(version) + GlShaders.SPRITE_VERTEX;
        fragment = GlShaders.fragmentHeader(version) + GlShaders.SPRITE_FRAGMENT;
    }

    /**
     * Draws the entries of a buffer on the cleared logical frame.
     *
     * @param gl The binding.
     * @param commands The render commands.
     * @param textures The textures.
     * @param current The generation of the current context (positive).
     */
    void draw(Gl gl, CommandBuffer commands, GlTextures textures, int current)
    {
        prepare(gl, current);
        begin(gl);
        texture = NO_TEXTURE;
        drawable = false;
        viewportWidth = -1;
        final int size = commands.size();
        for (int rank = 0; rank < size; rank++)
        {
            add(gl, commands, commands.getEntry(rank), textures, current);
        }
        flush(gl);
        gl.glDisable(GlValues.SCISSOR_TEST);
        gl.glDisable(GlValues.BLEND);
    }

    /**
     * Clears the frame and sets the state of the sprite program: blending, program, uniforms, buffers.
     *
     * @param gl The binding.
     */
    private void begin(Gl gl)
    {
        frame.bind(gl);
        gl.glDisable(GlValues.SCISSOR_TEST);
        gl.glDisable(GlValues.DEPTH_TEST);
        gl.glDisable(GlValues.CULL_FACE);
        gl.glClearColor(0.0F, 0.0F, 0.0F, 1.0F);
        gl.glClear(GlValues.COLOR_BUFFER_BIT);
        gl.glEnable(GlValues.BLEND);
        gl.glBlendFuncSeparate(GlValues.SRC_ALPHA,
                               GlValues.ONE_MINUS_SRC_ALPHA,
                               GlValues.ONE,
                               GlValues.ONE_MINUS_SRC_ALPHA);
        gl.glUseProgram(program);
        gl.glUniform2f(frameLocation, (float) (2.0 / width), (float) (2.0 / height));
        gl.glUniform1i(textureLocation, 0);
        gl.glActiveTexture(GlValues.TEXTURE0);
        bindBuffers(gl);
    }

    /**
     * Adds an entry to the batch, drawing the batch first when the entry needs another texture or viewport, or when
     * it is full.
     *
     * @param gl The binding.
     * @param commands The render commands.
     * @param entry The entry index.
     * @param textures The textures.
     * @param current The generation of the current context.
     */
    private void add(Gl gl, CommandBuffer commands, int entry, GlTextures textures, int current)
    {
        final int handle = commands.getTexture(entry);
        if (handle != texture)
        {
            flush(gl);
            texture = handle;
            drawable = textures.bind(gl, handle, current);
        }
        if (drawable)
        {
            clip(gl, commands, entry);
            if (quads.add(commands, entry, textures.getWidth(handle), textures.getHeight(handle)) && quads.isFull())
            {
                flush(gl);
            }
        }
    }

    /**
     * Clips the following quads to the viewport of an entry, unless it is the viewport of the batch.
     *
     * @param gl The binding.
     * @param commands The render commands.
     * @param entry The entry index.
     */
    private void clip(Gl gl, CommandBuffer commands, int entry)
    {
        final int x = commands.getViewportX(entry);
        final int y = commands.getViewportY(entry);
        final int viewWidth = commands.getViewportWidth(entry);
        final int viewHeight = commands.getViewportHeight(entry);
        if (x != viewportX || y != viewportY || viewWidth != viewportWidth || viewHeight != viewportHeight)
        {
            flush(gl);
            viewportX = x;
            viewportY = y;
            viewportWidth = viewWidth;
            viewportHeight = viewHeight;
            final int left = Math.max(x, 0);
            final int right = Math.min(x + viewWidth, width);
            final int top = Math.max(y, 0);
            final int bottom = Math.min(y + viewHeight, height);
            gl.glEnable(GlValues.SCISSOR_TEST);
            gl.glScissor(left, height - Math.max(bottom, top), Math.max(right - left, 0), Math.max(bottom - top, 0));
        }
    }

    /**
     * Draws the quads of the batch and empties it.
     *
     * @param gl The binding.
     */
    private void flush(Gl gl)
    {
        final int size = quads.size();
        if (size > 0)
        {
            final int count = size * GlQuads.FLOATS_PER_QUAD;
            verticesView.clear();
            vertices.put(quads.getVertices(), 0, count);
            verticesView.position(0);
            gl.glBufferSubData(GlValues.ARRAY_BUFFER, 0, count * FLOAT_BYTES, vertices);
            gl.glDrawElements(GlValues.TRIANGLES, size * INDICES_PER_QUAD, GlValues.UNSIGNED_SHORT, 0);
            quads.clear();
        }
    }

    /**
     * Binds the vertex and index buffers and describes the vertex attributes.
     *
     * @param gl The binding.
     */
    private void bindBuffers(Gl gl)
    {
        gl.glBindBuffer(GlValues.ARRAY_BUFFER, vertexBuffer);
        gl.glBindBuffer(GlValues.ELEMENT_ARRAY_BUFFER, indexBuffer);
        gl.glEnableVertexAttribArray(0);
        gl.glVertexAttribPointer(0, PAIR, GlValues.FLOAT, false, STRIDE, 0);
        gl.glEnableVertexAttribArray(1);
        gl.glVertexAttribPointer(1, PAIR, GlValues.FLOAT, false, STRIDE, TEX_COORD_OFFSET);
        gl.glEnableVertexAttribArray(COLOR_ATTRIBUTE);
        gl.glVertexAttribPointer(COLOR_ATTRIBUTE, COLOR_COMPONENTS, GlValues.FLOAT, false, STRIDE, COLOR_OFFSET);
    }

    /**
     * Makes the program, the buffers and the target in a new context; the objects of an older context are gone with
     * it.
     *
     * @param gl The binding.
     * @param current The generation of the current context.
     */
    private void prepare(Gl gl, int current)
    {
        frame.ensure(gl, width, height, current);
        if (generation != current)
        {
            program = GlPrograms.link(gl, vertex, fragment, GlShaders.SPRITE_ATTRIBUTES);
            generation = current;
            frameLocation = gl.glGetUniformLocation(program, GlShaders.FRAME);
            textureLocation = gl.glGetUniformLocation(program, GlShaders.TEXTURE);
            gl.glGenBuffers(1, names, 0);
            vertexBuffer = names[0];
            gl.glBindBuffer(GlValues.ARRAY_BUFFER, vertexBuffer);
            gl.glBufferData(GlValues.ARRAY_BUFFER, vertices.capacity() * FLOAT_BYTES, null, GlValues.DYNAMIC_DRAW);
            gl.glGenBuffers(1, names, 0);
            indexBuffer = names[0];
            gl.glBindBuffer(GlValues.ELEMENT_ARRAY_BUFFER, indexBuffer);
            gl.glBufferData(GlValues.ELEMENT_ARRAY_BUFFER,
                            indices.capacity() * SHORT_BYTES,
                            indices,
                            GlValues.STATIC_DRAW);
        }
    }

    /**
     * Returns the logical frame, drawn by the last {@link #draw(Gl, CommandBuffer, GlTextures, int)}.
     *
     * @return The target of the logical frame.
     */
    GlTarget getFrame()
    {
        return frame;
    }
}
