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
import java.nio.IntBuffer;
import java.nio.ShortBuffer;

import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.RenderStage;

/**
 * Sprite pass of the OpenGL renderer: draws the entries of a command buffer on the logical frame, a render target of
 * the logical frame size cleared to opaque black (ADR-0026, ADR-0114, ADR-0196, REQ-SPRITE-008, REQ-SPRITE-010,
 * REQ-SPRITE-014, REQ-PERF-002).
 *
 * <p>
 * The entries are drawn by ascending layer, then submission order, as quads of {@link GlQuads}, in batches of at most
 * {@link #BATCH_QUADS} quads that share a texture, a raster, a viewport and a blend mode; each viewport clips its
 * entries with the scissor test. A batch whose raster applies is drawn by the raster program
 * ({@link GlRasterProgram}, ADR-0248), the others by the sprite program. An entry given a line table is drawn by the
 * sprite program as strips of one pixel row ({@link GlLines}, ADR-0260), in the batch of the entries of its texture,
 * without its raster: a plane is one draw call when its strips fit a batch. The effect, line-scroll and lighting
 * stages of the buffer run between the entries of two layers ({@link GlStages}, ADR-0209): the batch is drawn first,
 * and the state of the sprite program is set again after a stage that ran; the lines of a line scroll are drawn
 * here, as strips read from a copy of the frame. The fragment
 * shader gives the source color premultiplied by its opacity, and each blend mode is one blend function, set when the
 * mode changes: {@link BlendMode#NORMAL} {@code (ONE, ONE_MINUS_SRC_ALPHA)}, {@link BlendMode#ADDITIVE} {@code (ONE,
 * ONE)}, {@link BlendMode#MULTIPLY} {@code (DST_COLOR, ONE_MINUS_SRC_ALPHA)}; the frame keeps an opaque alpha. An entry
 * whose texture is not alive, or whose source rectangle has no part inside its texture, draws nothing. The program, the
 * buffers and the target are made at the first frame of each context. A frame allocates nothing. Thread: the thread of
 * the context.
 * </p>
 *
 * <p>
 * The vertex buffer holds {@link #FRAME_QUADS} quads. Its storage is orphaned (given again without data) once at the
 * start of each frame, so that the driver never waits for the draws of the previous frame, and each batch is written
 * after the previous one, at its own offset, then drawn from there through the offset of its first index. A frame of
 * more quads orphans it again when it is full and goes on from the start.
 * </p>
 */
final class GlSprites implements GlStrips, GlScroller
{
    /** Maximum number of quads drawn by one call. */
    static final int BATCH_QUADS = 1024;
    /** Quads of the vertex buffer, written by the batches of a frame between two orphanings. */
    static final int FRAME_QUADS = 4 * BATCH_QUADS;
    /** Indices of a quad: two triangles. */
    private static final int INDICES_PER_QUAD = 6;
    /** Bytes of a {@code float}. */
    private static final int FLOAT_BYTES = 4;
    /** Bytes of the vertices of a quad. */
    private static final int QUAD_BYTES = GlQuads.VERTEX_BYTES * GlQuads.VERTICES_PER_QUAD;
    /** Bytes of the vertex buffer. */
    private static final int VERTEX_BUFFER_BYTES = FRAME_QUADS * QUAD_BYTES;
    /** Bytes of a {@code short}. */
    private static final int SHORT_BYTES = 2;
    /** Bytes of the indices of a quad. */
    private static final int QUAD_INDEX_BYTES = INDICES_PER_QUAD * SHORT_BYTES;
    /** Components of a position or a texture coordinate. */
    private static final int PAIR = 2;
    /** Components of a color. */
    private static final int COLOR_COMPONENTS = 4;
    /** Index of the color attribute. */
    private static final int COLOR_ATTRIBUTE = 2;
    /** Byte offset of the texture coordinate in a vertex. */
    private static final int TEX_COORD_OFFSET = GlQuads.TEX_COORD * FLOAT_BYTES;
    /** Byte offset of the color in a vertex. */
    private static final int COLOR_OFFSET = GlQuads.COLOR * FLOAT_BYTES;
    /** Corners of the second triangle of a quad, after the first two corners of the first. */
    private static final int[] CORNERS =
    {
        0, 1, 2, 2, 3, 0
    };
    /** No texture handle. */
    private static final int NO_TEXTURE = 0;
    /** Number of buffers of the pass. */
    private static final int BUFFER_COUNT = 2;
    /** Index of the vertex buffer name. */
    private static final int VERTEX_BUFFER = 0;
    /** Index of the index buffer name. */
    private static final int INDEX_BUFFER = 1;
    /** Values of {@link #box}: x, y, width, height. */
    private static final int BOX_VALUES = 4;
    /** Index of the width of the viewport in {@link #box}. */
    private static final int BOX_WIDTH = 2;
    /** Index of the height of the viewport in {@link #box}. */
    private static final int BOX_HEIGHT = 3;

    /**
     * Sets the blend function of a mode: the source premultiplied by the shader, the frame alpha kept opaque.
     *
     * @param gl The binding.
     * @param mode The blend mode.
     */
    private static void blendFunction(Gl gl, BlendMode mode)
    {
        switch (mode)
        {
            case ADDITIVE -> gl.glBlendFuncSeparate(GlValues.ONE, GlValues.ONE, GlValues.ZERO, GlValues.ONE);
            case MULTIPLY -> gl.glBlendFuncSeparate(GlValues.DST_COLOR,
                                                    GlValues.ONE_MINUS_SRC_ALPHA,
                                                    GlValues.ZERO,
                                                    GlValues.ONE);
            default -> gl.glBlendFuncSeparate(GlValues.ONE,
                                              GlValues.ONE_MINUS_SRC_ALPHA,
                                              GlValues.ONE,
                                              GlValues.ONE_MINUS_SRC_ALPHA);
        }
    }

    /**
     * Creates the indices of the quads.
     *
     * @return The indices, two triangles per quad for each quad of the vertex buffer, from position {@code 0}.
     */
    private static ShortBuffer createIndices()
    {
        final ShortBuffer indices = ByteBuffer.allocateDirect(FRAME_QUADS * INDICES_PER_QUAD * SHORT_BYTES)
                                              .order(ByteOrder.nativeOrder())
                                              .asShortBuffer();
        for (int quad = 0; quad < FRAME_QUADS; quad++)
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
    /** Entry being drawn, read from the render commands with one check per entry. */
    private final RenderCommand command = new RenderCommand();
    /** Logical frame. */
    private final GlTarget frame = new GlTarget();
    /** Program of the batches whose raster applies. */
    private final GlRasterProgram raster;
    /** Vertex words of a batch sent to the vertex buffer, in the byte order of {@link GlQuads}. */
    private final IntBuffer vertices = ByteBuffer.allocateDirect(BATCH_QUADS * QUAD_BYTES)
                                                 .order(ByteOrder.nativeOrder())
                                                 .asIntBuffer();
    /** The same values, through the {@link Buffer} methods only (ADR-0044: the covariant overrides need API 34). */
    private final Buffer verticesView = vertices;
    /** Indices of the quads. */
    private final ShortBuffer indices = createIndices();
    /** Names of the vertex buffer, at {@link #VERTEX_BUFFER}, and of the index buffer, at {@link #INDEX_BUFFER}. */
    private final int[] buffers = new int[BUFFER_COUNT];
    /** Logical frame width in pixels. */
    private int width;
    /** Logical frame height in pixels. */
    private int height;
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
    /** Quads written in the vertex buffer since it was last orphaned. */
    private int written;
    /** Texture handle of the batch, {@link #NO_TEXTURE} at the start of a frame. */
    private int texture;
    /** Blend mode of the batch, {@link BlendMode#NORMAL} at the start of a frame. */
    private BlendMode blend = BlendMode.NORMAL;
    /** Whether the texture of the batch can be drawn. */
    private boolean drawable;
    /** Draw calls of the last frame. */
    private int drawCalls;
    /** Viewport of the batch: x, y, width, height; width {@code -1} at the start of a frame. */
    private final int[] box = new int[BOX_VALUES];
    /** Cutter of the entries given a line table and of the line-scroll stages into strips. */
    private final GlLines lines = new GlLines();
    /** Binding of the frame being drawn, for the strips; {@code null} between two frames. */
    private Gl binding;
    /** Columns of the guard band of the frame being drawn on each side, {@code 0} for none (ADR-0452). */
    private int guard;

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
        raster = new GlRasterProgram(width, height, version);
        vertex = GlShaders.vertexHeader(version) + GlShaders.SPRITE_VERTEX;
        fragment = GlShaders.fragmentHeader(version) + GlShaders.SPRITE_FRAGMENT;
    }

    /**
     * Follows a switch of the logical frame size (ADR-0451); the objects of the context sized by it are made again at
     * their next use.
     *
     * @param frameWidth The logical frame width in pixels.
     * @param frameHeight The logical frame height in pixels.
     */
    void resize(int frameWidth, int frameHeight)
    {
        width = frameWidth;
        height = frameHeight;
        raster.resize(frameWidth, frameHeight);
    }

    /**
     * Draws the entries of a buffer on the cleared logical frame, and runs its stages between the entries of two
     * layers.
     *
     * @param gl The binding.
     * @param commands The render commands.
     * @param textures The textures.
     * @param current The generation of the current context (positive).
     * @param stages The stages of the buffer, their chain begun.
     */
    void draw(Gl gl, CommandBuffer commands, GlTextures textures, int current, GlStages stages)
    {
        prepare(gl, current);
        begin(gl);
        binding = gl;
        texture = NO_TEXTURE;
        raster.reset();
        textures.getRasters().forget();
        drawable = false;
        box[BOX_WIDTH] = -1;
        drawCalls = 0;
        guard = commands.getGuardBand().getColumns();
        stages.begin(commands, textures, current);
        final int size = commands.size();
        for (int rank = 0; rank < size; rank++)
        {
            commands.read(rank, command);
            if (stages.isDue(command.getLayer()))
            {
                flush(gl);
                if (stages.run(gl, commands, frame, command.getLayer(), rank, this))
                {
                    restore(gl);
                    raster.reset();
                    textures.getRasters().forget();
                }
            }
            add(gl, textures, current);
        }
        flush(gl);
        stages.run(gl, commands, frame, GlStages.LAST, size, this);
        gl.glDisable(GlValues.SCISSOR_TEST);
        gl.glDisable(GlValues.BLEND);
        binding = null;
    }

    /**
     * Draws the lines of a line-scroll stage that change on the frame, each as strips read from a copy of the frame
     * before the stage (ADR-0245, ADR-0256, ADR-0260, REQ-RASTER-002): with the sprite program and its buffers,
     * without blending nor scissor test, as the copy left them. The strips lie inside the viewport of the stage;
     * their draws are not counted as draw calls of the entries. The caller sets the state of the sprite pass again
     * afterwards.
     */
    @Override
    public void scroll(Gl gl, RenderStage stage, int copy)
    {
        final int calls = drawCalls;
        frame.bind(gl);
        gl.glUseProgram(program);
        bindBuffers(gl);
        GlPresenter.bind(gl, GlValues.TEXTURE0, copy, GlValues.NEAREST);
        quads.strips(width, height, true, CommandBuffer.NO_TINT, 1.0F);
        lines.scroll(stage, guard, width, height, this);
        flush(gl);
        drawCalls = calls;
    }

    /**
     * Adds a strip of the entry or of the stage being cut to the batch, and draws the batch when it is full.
     */
    @Override
    public void strip(int line, int left, int right, double from, double to, int row)
    {
        quads.addStrip(line, left, right, from, to, row);
        if (quads.isFull())
        {
            flush(binding);
        }
    }

    /**
     * Sets the state of the sprite program again after a stage: the frame, blending with the function of the batch,
     * the program, the buffers and the texture unit; the next entry binds its texture and its viewport again.
     *
     * @param gl The binding.
     */
    private void restore(Gl gl)
    {
        frame.bind(gl);
        gl.glDisable(GlValues.SCISSOR_TEST);
        gl.glEnable(GlValues.BLEND);
        blendFunction(gl, blend);
        gl.glUseProgram(program);
        gl.glActiveTexture(GlValues.TEXTURE0);
        bindBuffers(gl);
        texture = NO_TEXTURE;
        drawable = false;
        box[BOX_WIDTH] = -1;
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
        blend = BlendMode.NORMAL;
        blendFunction(gl, blend);
        gl.glUseProgram(program);
        gl.glUniform2f(frameLocation, (float) (2.0 / width), (float) (2.0 / height));
        gl.glUniform1i(textureLocation, 0);
        gl.glActiveTexture(GlValues.TEXTURE0);
        bindBuffers(gl);
        orphan(gl);
    }

    /**
     * Gives the vertex buffer a new storage without data, so that the following writes never wait for the draws that
     * read the previous one, and writes the next batch from its start.
     *
     * @param gl The binding.
     */
    private void orphan(Gl gl)
    {
        gl.glBufferData(GlValues.ARRAY_BUFFER, VERTEX_BUFFER_BYTES, null, GlValues.DYNAMIC_DRAW);
        written = 0;
    }

    /**
     * Adds the entry read to the batch, drawing the batch first when the entry needs another blend mode, texture,
     * raster or viewport, or when it is full.
     *
     * @param gl The binding.
     * @param textures The textures.
     * @param current The generation of the current context.
     */
    private void add(Gl gl, GlTextures textures, int current)
    {
        final BlendMode mode = command.getBlend();
        if (mode != blend)
        {
            flush(gl);
            blend = mode;
            blendFunction(gl, mode);
        }
        final boolean lined = command.getLineTable() != null;
        final int handle = command.getTexture();
        final int map = lined ? CommandBuffer.NO_RASTER : command.getIndexMap();
        final int palette = lined ? CommandBuffer.NO_RASTER : command.getLinePalette();
        if (handle != texture || !raster.isBatch(map, palette))
        {
            flush(gl);
            texture = handle;
            drawable = textures.bind(gl, handle, current);
            if (raster.select(gl, textures, drawable, handle, map, palette, current))
            {
                gl.glUseProgram(program);
            }
        }
        if (drawable)
        {
            clip(gl);
            addQuads(gl, textures.getWidth(handle), textures.getHeight(handle), lined);
        }
    }

    /**
     * Adds the quads of the entry read to the batch: its rectangle, or the strips of its lines when it is given a
     * line table (ADR-0256, ADR-0260, REQ-FLOOR-002), and draws the batch when it is full.
     *
     * @param gl The binding.
     * @param textureWidth The width of its texture in texels.
     * @param textureHeight The height of its texture in texels.
     * @param lined {@code true} if the entry is given a line table.
     */
    private void addQuads(Gl gl, int textureWidth, int textureHeight, boolean lined)
    {
        if (lined)
        {
            quads.strips(textureWidth, textureHeight, false, command.getTint(), command.getAlpha());
            lines.entry(command, textureWidth, textureHeight, width, height, this);
        }
        else if (quads.add(command, textureWidth, textureHeight) && quads.isFull())
        {
            flush(gl);
        }
    }

    /**
     * Clips the following quads to the viewport of the entry read, unless it is the viewport of the batch.
     *
     * @param gl The binding.
     */
    private void clip(Gl gl)
    {
        final int x = command.getViewportX();
        final int y = command.getViewportY();
        final int viewWidth = command.getViewportWidth();
        final int viewHeight = command.getViewportHeight();
        if (x != box[0] || y != box[1] || viewWidth != box[BOX_WIDTH] || viewHeight != box[BOX_HEIGHT])
        {
            flush(gl);
            box[0] = x;
            box[1] = y;
            box[BOX_WIDTH] = viewWidth;
            box[BOX_HEIGHT] = viewHeight;
            final int left = Math.max(x, 0);
            final int right = Math.min(x + viewWidth, width);
            final int top = Math.max(y, 0);
            final int bottom = Math.min(y + viewHeight, height);
            gl.glEnable(GlValues.SCISSOR_TEST);
            gl.glScissor(left, height - Math.max(bottom, top), Math.max(right - left, 0), Math.max(bottom - top, 0));
        }
    }

    /**
     * Writes the quads of the batch after those already written in the vertex buffer, orphaning it first when they do
     * not fit, draws them from there and empties the batch.
     *
     * @param gl The binding.
     */
    private void flush(Gl gl)
    {
        final int size = quads.size();
        if (size > 0)
        {
            if (written + size > FRAME_QUADS)
            {
                orphan(gl);
            }
            final int count = size * GlQuads.WORDS_PER_QUAD;
            verticesView.clear();
            vertices.put(quads.getVertices(), 0, count);
            verticesView.position(0);
            gl.glBufferSubData(GlValues.ARRAY_BUFFER, written * QUAD_BYTES, size * QUAD_BYTES, vertices);
            gl.glDrawElements(GlValues.TRIANGLES,
                              size * INDICES_PER_QUAD,
                              GlValues.UNSIGNED_SHORT,
                              written * QUAD_INDEX_BYTES);
            written += size;
            drawCalls++;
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
        gl.glBindBuffer(GlValues.ARRAY_BUFFER, buffers[VERTEX_BUFFER]);
        gl.glBindBuffer(GlValues.ELEMENT_ARRAY_BUFFER, buffers[INDEX_BUFFER]);
        gl.glEnableVertexAttribArray(0);
        gl.glVertexAttribPointer(0, PAIR, GlValues.FLOAT, false, GlQuads.VERTEX_BYTES, 0);
        gl.glEnableVertexAttribArray(1);
        gl.glVertexAttribPointer(1, PAIR, GlValues.FLOAT, false, GlQuads.VERTEX_BYTES, TEX_COORD_OFFSET);
        gl.glEnableVertexAttribArray(COLOR_ATTRIBUTE);
        gl.glVertexAttribPointer(COLOR_ATTRIBUTE,
                                 COLOR_COMPONENTS,
                                 GlValues.UNSIGNED_BYTE,
                                 true,
                                 GlQuads.VERTEX_BYTES,
                                 COLOR_OFFSET);
    }

    /**
     * Makes the program, the buffers and the target in a new context; the objects of an older context are gone with
     * it. The storage of the vertex buffer is given by the orphaning of each frame.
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
            gl.glGenBuffers(BUFFER_COUNT, buffers, 0);
            gl.glBindBuffer(GlValues.ELEMENT_ARRAY_BUFFER, buffers[INDEX_BUFFER]);
            gl.glBufferData(GlValues.ELEMENT_ARRAY_BUFFER,
                            indices.capacity() * SHORT_BYTES,
                            indices,
                            GlValues.STATIC_DRAW);
        }
    }

    /**
     * Returns the draw calls of the last {@link #draw(Gl, CommandBuffer, GlTextures, int)}: one per batch drawn.
     *
     * @return The draw calls, {@code 0} before the first frame.
     */
    int getDrawCalls()
    {
        return drawCalls;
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
