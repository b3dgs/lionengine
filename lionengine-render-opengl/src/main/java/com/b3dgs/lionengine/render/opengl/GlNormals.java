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
import java.nio.ShortBuffer;

import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.LitEntries;
import com.b3dgs.lionengine.render.RenderCommand;

/**
 * Normal pass of the OpenGL renderer: the normals the entries with a normal map write for the lighting stages after
 * them, drawn by a second draw of the entries into a normal target of the logical size (ADR-0209, REQ-SPRITE-017).
 *
 * <p>
 * The pass runs only in a frame that has a lighting stage and an entry with a normal map at a layer up to the one of
 * its last lighting stage; otherwise no target is drawn and the lightings use a diffuse factor of {@code 1}. Before
 * each lighting stage, {@link #update(Gl, CommandBuffer, GlTextures, int, int)} draws the {@link BlendMode#NORMAL}
 * entries presented since the last update, the target being cleared to no normal (all zero) while no entry is drawn in
 * it: each entry is a quad of {@link GlNormalQuads}, clipped to its viewport with the scissor test, drawn without
 * blending by the normal program, which reads the coverage from the texture of the entry on unit {@code 0} and the
 * normal from its normal map on unit {@code 1}; an entry without a normal map alive writes no normal. The quads are
 * drawn in batches of at most {@link GlNormalQuads#BATCH_QUADS} that share a texture, a normal map and a viewport.
 * These draws are not counted as draw calls of the entries. The program, the buffers and the target are made at the
 * first update of each context. A frame allocates nothing. Thread: the thread of the context.
 * </p>
 */
final class GlNormals implements GlStrips
{
    /** No texture name. */
    static final int NONE = 0;

    /** Number of buffers of the pass. */
    private static final int BUFFER_COUNT = 2;
    /** Index of the vertex buffer name. */
    private static final int VERTEX_BUFFER = 0;
    /** Index of the index buffer name. */
    private static final int INDEX_BUFFER = 1;
    /** Index of the location of the frame uniform. */
    private static final int FRAME = 0;
    /** Index of the location of the texture uniform. */
    private static final int TEXTURE_UNIFORM = 1;
    /** Index of the location of the normal map uniform. */
    private static final int NORMAL_MAP = 2;
    /** Index of the location of the mapped uniform. */
    private static final int MAPPED_UNIFORM = 3;
    /** Value of the mapped uniform for a smooth normal map. */
    private static final float PREMULTIPLIED_MAP = 2.0F;
    /** Index of the color attribute. */
    private static final int COLOR_ATTRIBUTE = 2;
    /** Index of the normal coordinate attribute. */
    private static final int NORMAL_COORD_ATTRIBUTE = 3;
    /** Index of the basis attribute. */
    private static final int BASIS_ATTRIBUTE = 4;
    /** Components of a position or a texture coordinate. */
    private static final int PAIR = 2;
    /** Components of a color or of a basis. */
    private static final int QUADRUPLE = 4;
    /** Bytes of the vertices of a full batch. */
    private static final int BATCH_BYTES = GlNormalQuads.BATCH_QUADS
                                           * GlQuads.VERTICES_PER_QUAD
                                           * GlNormalQuads.VERTEX_BYTES;
    /** Byte offset of the color in a vertex. */
    private static final int COLOR_OFFSET = GlQuads.COLOR * Integer.BYTES;

    /** Quads of the batch being written. */
    private final GlNormalQuads quads = new GlNormalQuads();
    /** Normal target. */
    private final GlTarget target = new GlTarget();
    /** Entry being drawn. */
    private final RenderCommand command = new RenderCommand();
    /** Names of the vertex buffer, at {@link #VERTEX_BUFFER}, and of the index buffer, at {@link #INDEX_BUFFER}. */
    private final int[] buffers = new int[BUFFER_COUNT];
    /** Uniform locations, by index. */
    private final int[] locations = new int[MAPPED_UNIFORM + 1];
    /** Scissor test, on the viewport of the batch. */
    private final GlScissor scissor = new GlScissor();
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
    /** Normal program. */
    private int program;
    /** Entries of the frame that write normals, none when its lighting stages read no normal. */
    private final LitEntries lit = new LitEntries();
    /** Rank of the next entry to draw. */
    private int next;
    /** Texture handle of the batch. */
    private int texture;
    /** Normal map handle of the batch. */
    private int normalMap;
    /** Whether the texture of the batch is bound. */
    private boolean drawable;
    /** Whether the normal map of the batch is bound. */
    private boolean mapped;
    /** Cutter of the entries given a line table into strips. */
    private final GlLines lines = new GlLines();
    /** Programs of the meshes. */
    private final GlShapePrograms programs;
    /** Triangles of the entries with a mesh, which have no normal (ADR-0582). */
    private final GlTriangles triangles = new GlTriangles();
    /** Whether the state of the binding is the one of the triangles. */
    private boolean shaped;
    /** Binding of the update being run, for the strips; {@code null} between two updates. */
    private Gl binding;

    /**
     * Creates the pass.
     *
     * @param programs The programs of the meshes.
     * @param width The logical frame width in pixels.
     * @param height The logical frame height in pixels.
     * @param version The shading language version of the contexts, {@value GlShaders#ES_100} or
     *            {@value GlShaders#DESKTOP_120}.
     */
    GlNormals(GlShapePrograms programs, int width, int height, int version)
    {
        this.programs = programs;
        this.width = width;
        this.height = height;
        vertex = GlShaders.vertexHeader(version) + GlShaders.NORMAL_VERTEX;
        fragment = GlShaders.fragmentHeader(version) + GlShaders.NORMAL_FRAGMENT;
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
    }

    /**
     * Starts a frame: the normals are drawn when it has a lighting stage and an entry with a normal map at a layer up
     * to the one of its last lighting stage, other than an entry given a line table, which does not use its normal
     * map (ADR-0256).
     *
     * @param commands The render commands of the frame.
     */
    void begin(CommandBuffer commands)
    {
        lit.read(commands);
        next = 0;
    }

    /**
     * Draws the normals of the entries presented since the last update, before a lighting stage. The state of the
     * binding changes when the normals are drawn in this frame: the target stays bound, blending off.
     *
     * @param gl The binding.
     * @param commands The render commands of the frame.
     * @param textures The textures.
     * @param rank The rank of the first entry presented after the stage, the number of entries after the last one.
     * @param current The generation of the current context.
     * @return The texture name of the normal image, {@link #NONE} when the normals are not drawn in this frame.
     */
    int update(Gl gl, CommandBuffer commands, GlTextures textures, int rank, int current)
    {
        if (lit.isEmpty())
        {
            return NONE;
        }
        prepare(gl, current);
        target.ensure(gl, width, height, current);
        target.bind(gl);
        gl.glDisable(GlValues.BLEND);
        if (next == 0)
        {
            gl.glDisable(GlValues.SCISSOR_TEST);
            gl.glClearColor(0.0F, 0.0F, 0.0F, 0.0F);
            gl.glClear(GlValues.COLOR_BUFFER_BIT);
        }
        begin(gl);
        binding = gl;
        for (; next < rank; next++)
        {
            commands.read(next, command);
            if (lit.contains(command))
            {
                add(gl, textures, current);
            }
        }
        change(gl, false, current);
        flush(gl);
        binding = null;
        gl.glDisableVertexAttribArray(NORMAL_COORD_ATTRIBUTE);
        gl.glDisableVertexAttribArray(BASIS_ATTRIBUTE);
        gl.glActiveTexture(GlValues.TEXTURE0);
        return target.getTexture();
    }

    /**
     * Sets the state of the normal program: program, uniforms, buffers; no texture and no viewport for the batch.
     *
     * @param gl The binding.
     */
    private void begin(Gl gl)
    {
        gl.glUseProgram(program);
        gl.glUniform2f(locations[FRAME], (float) (2.0 / width), (float) (2.0 / height));
        gl.glUniform1i(locations[TEXTURE_UNIFORM], 0);
        gl.glUniform1i(locations[NORMAL_MAP], 1);
        gl.glBindBuffer(GlValues.ARRAY_BUFFER, buffers[VERTEX_BUFFER]);
        gl.glBindBuffer(GlValues.ELEMENT_ARRAY_BUFFER, buffers[INDEX_BUFFER]);
        final int stride = GlNormalQuads.VERTEX_BYTES;
        gl.glEnableVertexAttribArray(0);
        gl.glVertexAttribPointer(0, PAIR, GlValues.FLOAT, false, stride, 0);
        gl.glEnableVertexAttribArray(1);
        gl.glVertexAttribPointer(1, PAIR, GlValues.FLOAT, false, stride, GlQuads.TEX_COORD * Integer.BYTES);
        gl.glEnableVertexAttribArray(COLOR_ATTRIBUTE);
        gl.glVertexAttribPointer(COLOR_ATTRIBUTE, QUADRUPLE, GlValues.UNSIGNED_BYTE, true, stride, COLOR_OFFSET);
        gl.glEnableVertexAttribArray(NORMAL_COORD_ATTRIBUTE);
        gl.glVertexAttribPointer(NORMAL_COORD_ATTRIBUTE,
                                 PAIR,
                                 GlValues.FLOAT,
                                 false,
                                 stride,
                                 GlNormalQuads.NORMAL_COORD * Integer.BYTES);
        gl.glEnableVertexAttribArray(BASIS_ATTRIBUTE);
        gl.glVertexAttribPointer(BASIS_ATTRIBUTE,
                                 QUADRUPLE,
                                 GlValues.FLOAT,
                                 false,
                                 stride,
                                 GlNormalQuads.BASIS * Integer.BYTES);
        texture = CommandBuffer.NO_NORMAL_MAP;
        normalMap = CommandBuffer.NO_NORMAL_MAP;
        drawable = false;
        mapped = false;
        scissor.forget();
    }

    /**
     * Adds the entry read to its batch: the triangles of a mesh, or a rectangle.
     *
     * @param gl The binding.
     * @param textures The textures.
     * @param current The generation of the current context.
     */
    private void add(Gl gl, GlTextures textures, int current)
    {
        final boolean lined = command.getLineTable() != null;
        change(gl, !lined && command.getMesh() != null, current);
        if (shaped)
        {
            triangles.select(gl, command, programs.getHoles(gl, current), textures, current);
            if (triangles.isDrawable())
            {
                clip(gl);
                triangles.add(gl, command, textures);
            }
        }
        else
        {
            addRectangle(gl, textures, current, lined);
        }
    }

    /**
     * Sets the state of the triangles or the one of the rectangles, drawing the batch of the other first.
     *
     * @param gl The binding.
     * @param triangle {@code true} for the triangles.
     * @param current The generation of the current context.
     */
    private void change(Gl gl, boolean triangle, int current)
    {
        if (triangle != shaped)
        {
            flush(gl);
            shaped = triangle;
            if (triangle)
            {
                gl.glDisableVertexAttribArray(BASIS_ATTRIBUTE);
                triangles.begin(gl, width, height, current);
            }
            else
            {
                begin(gl);
            }
        }
    }

    /**
     * Adds the entry read, drawn as a rectangle or as lines, to the batch, drawing the batch first when the entry needs
     * another texture, normal map or viewport, or when it is full.
     *
     * @param gl The binding.
     * @param textures The textures.
     * @param current The generation of the current context.
     * @param lined {@code true} if the entry is given a line table.
     */
    private void addRectangle(Gl gl, GlTextures textures, int current, boolean lined)
    {
        final int handle = command.getTexture();
        final int map = lined ? CommandBuffer.NO_NORMAL_MAP : command.getNormalMap();
        if (handle != texture || map != normalMap)
        {
            flush(gl);
            texture = handle;
            normalMap = map;
            gl.glActiveTexture(GlValues.TEXTURE1);
            mapped = map != CommandBuffer.NO_NORMAL_MAP && textures.bind(gl, map, current);
            gl.glActiveTexture(GlValues.TEXTURE0);
            drawable = textures.bind(gl, handle, current);
            final float single = mapped ? 1.0F : 0.0F;
            gl.glUniform1f(locations[MAPPED_UNIFORM], mapped && textures.isSmooth(map) ? PREMULTIPLIED_MAP : single);
        }
        if (drawable)
        {
            clip(gl);
            addQuads(gl, textures, lined);
        }
    }

    /**
     * Adds the quads of the entry read to the batch: its rectangle with its normal map, or the strips of its lines,
     * without normal, when it is given a line table (ADR-0259, decision 6), and draws the batch when it is full.
     *
     * @param gl The binding.
     * @param textures The textures.
     * @param lined {@code true} if the entry is given a line table.
     */
    private void addQuads(Gl gl, GlTextures textures, boolean lined)
    {
        final int textureWidth = textures.getWidth(texture);
        final int textureHeight = textures.getHeight(texture);
        if (lined)
        {
            quads.strips(textureWidth, textureHeight, command.getTint(), command.getAlpha());
            lines.entry(command, textureWidth, textureHeight, width, height, this);
        }
        else
        {
            final int normalWidth = mapped ? textures.getWidth(normalMap) : 1;
            final int normalHeight = mapped ? textures.getHeight(normalMap) : 1;
            if (quads.add(command, textureWidth, textureHeight, normalWidth, normalHeight) && quads.isFull())
            {
                flush(gl);
            }
        }
    }

    /**
     * Adds a strip of the entry given a line table being cut to the batch, and draws the batch when it is full.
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
     * Clips the following quads to the viewport of the entry read, unless it is the viewport of the batch.
     *
     * @param gl The binding.
     */
    private void clip(Gl gl)
    {
        if (!scissor.isCurrent(command))
        {
            flush(gl);
            scissor.set(gl, command, width, height);
        }
    }

    /**
     * Draws the quads of the batch and empties it, the vertex buffer given a new storage first, so that the writes
     * never wait for the draws that read the previous one.
     *
     * @param gl The binding.
     */
    private void flush(Gl gl)
    {
        if (shaped)
        {
            triangles.flush(gl);
        }
        final int size = quads.size();
        if (size > 0)
        {
            final Buffer words = quads.getWords();
            words.position(0);
            gl.glBufferData(GlValues.ARRAY_BUFFER, BATCH_BYTES, null, GlValues.DYNAMIC_DRAW);
            gl.glBufferSubData(GlValues.ARRAY_BUFFER,
                               0,
                               size * GlQuads.VERTICES_PER_QUAD * GlNormalQuads.VERTEX_BYTES,
                               words);
            gl.glDrawElements(GlValues.TRIANGLES, size * GlQuads.INDICES_PER_QUAD, GlValues.UNSIGNED_SHORT, 0);
            quads.clear();
        }
    }

    /**
     * Makes the program and the buffers in a new context; the objects of an older context are gone with it.
     *
     * @param gl The binding.
     * @param current The generation of the current context.
     */
    private void prepare(Gl gl, int current)
    {
        if (generation != current)
        {
            program = GlPrograms.link(gl, vertex, fragment, GlShaders.NORMAL_ATTRIBUTES);
            generation = current;
            locations[FRAME] = gl.glGetUniformLocation(program, GlShaders.FRAME);
            locations[TEXTURE_UNIFORM] = gl.glGetUniformLocation(program, GlShaders.TEXTURE);
            locations[NORMAL_MAP] = gl.glGetUniformLocation(program, GlShaders.NORMAL_MAP);
            locations[MAPPED_UNIFORM] = gl.glGetUniformLocation(program, GlShaders.MAPPED);
            gl.glGenBuffers(BUFFER_COUNT, buffers, 0);
            gl.glBindBuffer(GlValues.ELEMENT_ARRAY_BUFFER, buffers[INDEX_BUFFER]);
            final ShortBuffer indices = GlQuads.createIndices(GlNormalQuads.BATCH_QUADS);
            gl.glBufferData(GlValues.ELEMENT_ARRAY_BUFFER,
                            indices.capacity() * Short.BYTES,
                            indices,
                            GlValues.STATIC_DRAW);
        }
    }
}
