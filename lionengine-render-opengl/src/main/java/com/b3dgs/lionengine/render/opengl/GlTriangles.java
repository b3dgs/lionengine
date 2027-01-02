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

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.EntryTriangles;
import com.b3dgs.lionengine.render.Material;
import com.b3dgs.lionengine.render.Mesh;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.WrapMode;

/**
 * Triangles of the entries with a mesh or a material, gathered by program, texture, raster, material and wrap mode
 * (ADR-0581, ADR-0582, ADR-0618). The pass that owns it keeps the blending and the scissor test: it flushes the
 * triangles before it changes them.
 */
final class GlTriangles
{
    /** Triangles of a batch. */
    static final int BATCH_TRIANGLES = 512;
    /** Words of a vertex: place, point of the picture, color, source rectangle. */
    static final int WORDS_PER_VERTEX = 9;
    /** Bytes of a vertex. */
    private static final int VERTEX_BYTES = WORDS_PER_VERTEX * Integer.BYTES;
    /** Words of a triangle. */
    private static final int WORDS_PER_TRIANGLE = WORDS_PER_VERTEX * Mesh.CORNERS;
    /** Bytes of the vertex buffer. */
    private static final int BUFFER_BYTES = BATCH_TRIANGLES * WORDS_PER_TRIANGLE * Integer.BYTES;
    /** Offset of the point of the picture in a vertex, in words. */
    private static final int PICTURE = 2;
    /** Offset of the color in a vertex, in words. */
    private static final int COLOR = 4;
    /** Offset of the source rectangle in a vertex, in words. */
    private static final int RECTANGLE = 5;
    /** Values of a rectangle, and channels of a color. */
    private static final int QUADRUPLE = 4;
    /** Values of a place. */
    private static final int PAIR = 2;
    /** Index of the color attribute. */
    private static final int COLOR_ATTRIBUTE = 2;
    /** Index of the source rectangle attribute, which only this pass enables. */
    private static final int RECTANGLE_ATTRIBUTE = 3;
    /** Mask of a channel. */
    private static final int CHANNEL = 0xFF;
    /** Position of the red channel. */
    private static final int RED_SHIFT = 16;
    /** Position of the green channel. */
    private static final int GREEN_SHIFT = 8;
    /** Position of the alpha channel. */
    private static final int ALPHA_SHIFT = 24;

    /** Triangles of the entry being added. */
    private final EntryTriangles triangles = new EntryTriangles();
    /** Vertices of the batch. */
    private final int[] words = new int[BATCH_TRIANGLES * WORDS_PER_TRIANGLE];
    /** Vertices handed to the binding. */
    private final IntBuffer upload = ByteBuffer.allocateDirect(BUFFER_BYTES)
                                               .order(ByteOrder.nativeOrder())
                                               .asIntBuffer();
    /** The same buffer, as the type whose methods Android 8 has. */
    private final Buffer uploadView = upload;
    /** Source rectangle of the entry being added, as the bits of its values. */
    private final int[] source = new int[QUADRUPLE];
    /** Byte order of the colors. */
    private final ByteOrder order = ByteOrder.nativeOrder();
    /** Name of the vertex buffer. */
    private final int[] buffer = new int[1];
    /** Generation of the context the buffer was made for. */
    private int generation;
    /** Triangles in the batch. */
    private int size;
    /** Width of the drawing target in pixels. */
    private int width;
    /** Height of the drawing target in pixels. */
    private int height;
    /** Program of the batch, {@code null} before the first entry. */
    private GlShapeProgram program;
    /** Texture of the batch. */
    private int texture;
    /** Second texture of the batch. */
    private int detail;
    /** Number of the material of the batch. */
    private int material;
    /** Index map of the batch, {@link CommandBuffer#NO_RASTER} for a program without raster. */
    private int indexMap;
    /** Line palette of the batch, {@link CommandBuffer#NO_RASTER} for a program without raster. */
    private int linePalette;
    /** Whether the pictures of the batch repeat. */
    private boolean repeated;
    /** Whether the texture of the batch can be drawn. */
    private boolean drawable;

    /**
     * Creates an empty batch.
     */
    GlTriangles()
    {
        super();
    }

    /**
     * Sets the buffer and the attributes of the triangles.
     *
     * @param gl The binding.
     * @param targetWidth The width of the drawing target in pixels.
     * @param targetHeight The height of the drawing target in pixels.
     * @param current The generation of the current context.
     */
    void begin(Gl gl, int targetWidth, int targetHeight, int current)
    {
        width = targetWidth;
        height = targetHeight;
        program = null;
        size = 0;
        if (generation != current)
        {
            gl.glGenBuffers(1, buffer, 0);
            generation = current;
        }
        gl.glBindBuffer(GlValues.ARRAY_BUFFER, buffer[0]);
        gl.glEnableVertexAttribArray(0);
        gl.glVertexAttribPointer(0, PAIR, GlValues.FLOAT, false, VERTEX_BYTES, 0);
        gl.glEnableVertexAttribArray(1);
        gl.glVertexAttribPointer(1, PAIR, GlValues.FLOAT, false, VERTEX_BYTES, PICTURE * Integer.BYTES);
        gl.glEnableVertexAttribArray(COLOR_ATTRIBUTE);
        gl.glVertexAttribPointer(COLOR_ATTRIBUTE,
                                 QUADRUPLE,
                                 GlValues.UNSIGNED_BYTE,
                                 true,
                                 VERTEX_BYTES,
                                 COLOR * Integer.BYTES);
        gl.glEnableVertexAttribArray(RECTANGLE_ATTRIBUTE);
        gl.glVertexAttribPointer(RECTANGLE_ATTRIBUTE,
                                 QUADRUPLE,
                                 GlValues.FLOAT,
                                 false,
                                 VERTEX_BYTES,
                                 RECTANGLE * Integer.BYTES);
    }

    /**
     * Disables the attribute the other passes do not know. The batch is flushed before.
     *
     * @param gl The binding.
     */
    static void end(Gl gl)
    {
        gl.glDisableVertexAttribArray(RECTANGLE_ATTRIBUTE);
    }

    /**
     * Chooses the program, the textures and the material of an entry, and tells whether it can be drawn.
     *
     * @param gl The binding.
     * @param command The entry.
     * @param chosen The program to draw it with, made on the current context.
     * @param textures The textures.
     * @param current The generation of the current context.
     * @return The number of draw calls made to draw the previous batch.
     */
    int select(Gl gl, RenderCommand command, GlShapeProgram chosen, GlTextures textures, int current)
    {
        final boolean repeat = command.getMeshWrap() == WrapMode.REPEAT;
        final int map = chosen.isRastered() ? command.getIndexMap() : CommandBuffer.NO_RASTER;
        final int palette = chosen.isRastered() ? command.getLinePalette() : CommandBuffer.NO_RASTER;
        final boolean same = isSame(command, chosen, repeat);
        int calls = 0;
        if (!same || map != indexMap || palette != linePalette)
        {
            calls = flush(gl);
            if (chosen != program)
            {
                chosen.use(gl, width, height);
                program = chosen;
            }
            texture = command.getTexture();
            detail = command.getDetail();
            material = command.getMaterial();
            indexMap = map;
            linePalette = palette;
            repeated = repeat;
            bind(gl, command, textures, current);
        }
        return calls;
    }

    /**
     * Tells whether an entry is drawn as the batch, its raster aside.
     *
     * @param command The entry.
     * @param chosen The program to draw it with.
     * @param repeat Whether its picture repeats.
     * @return {@code true} if its program, its material, its textures and its wrap mode are those of the batch.
     */
    private boolean isSame(RenderCommand command, GlShapeProgram chosen, boolean repeat)
    {
        final boolean valued = chosen.getParameterCount() == 0 || command.getMaterial() == material;
        final boolean bound = command.getTexture() == texture && command.getDetail() == detail;
        return chosen == program && valued && bound && repeat == repeated;
    }

    /**
     * Binds the textures of the batch and gives the program its values.
     *
     * @param gl The binding.
     * @param command The entry.
     * @param textures The textures.
     * @param current The generation of the current context.
     */
    private void bind(Gl gl, RenderCommand command, GlTextures textures, int current)
    {
        gl.glActiveTexture(GlValues.TEXTURE3);
        final boolean detailed = detail != Material.NO_DETAIL && textures.bindRepeated(gl, detail, current);
        if (!detailed)
        {
            // A sampler needs a texture, even one whose color is not used.
            bindPicture(gl, textures, current);
        }
        gl.glActiveTexture(GlValues.TEXTURE0);
        drawable = bindPicture(gl, textures, current);
        if (drawable && program.isRastered())
        {
            final GlRasters rasters = textures.getRasters();
            rasters.bind(gl, indexMap, linePalette, current);
            program.setRaster(gl, rasters, indexMap, linePalette, height);
        }
        if (drawable)
        {
            program.set(gl, textures.getWidth(texture), textures.getHeight(texture), repeated);
            program.setSampling(gl, textures.isSmooth(texture), detailed, detailed && textures.isSmooth(detail));
            for (int i = 0; i < program.getParameterCount(); i++)
            {
                program.setValue(gl, i, command.getValue(i));
            }
        }
    }

    /**
     * Binds the texture of the batch to the active unit, read as its program does (ADR-0643).
     *
     * @param gl The binding.
     * @param textures The textures.
     * @param current The generation of the current context.
     * @return {@code true} if it can be drawn.
     */
    private boolean bindPicture(Gl gl, GlTextures textures, int current)
    {
        final boolean bound;
        if (program.isRastered())
        {
            bound = textures.bindNearest(gl, texture, current);
        }
        else if (repeated)
        {
            bound = textures.bindRepeated(gl, texture, current);
        }
        else
        {
            bound = textures.bind(gl, texture, current);
        }
        return bound;
    }

    /**
     * Tells whether the entry selected can be drawn.
     *
     * @return {@code true} if its texture is alive and fits the context.
     */
    boolean isDrawable()
    {
        return drawable;
    }

    /**
     * Adds the triangles of the entry selected.
     *
     * @param gl The binding.
     * @param command The entry.
     * @param textures The textures.
     * @return The number of draw calls made when the batch was full.
     */
    int add(Gl gl, RenderCommand command, GlTextures textures)
    {
        triangles.read(command, textures.getWidth(texture), textures.getHeight(texture));
        source[0] = Float.floatToRawIntBits((float) command.getSourceX());
        source[1] = Float.floatToRawIntBits((float) command.getSourceY());
        source[PAIR] = Float.floatToRawIntBits((float) command.getSourceWidth());
        source[PAIR + 1] = Float.floatToRawIntBits((float) command.getSourceHeight());
        final int count = triangles.getTriangleCount();
        int calls = 0;
        for (int triangle = 0; triangle < count; triangle++)
        {
            if (size == BATCH_TRIANGLES)
            {
                calls += flush(gl);
            }
            for (int corner = 0; corner < Mesh.CORNERS; corner++)
            {
                write(size * WORDS_PER_TRIANGLE + corner * WORDS_PER_VERTEX, triangles.getVertex(triangle, corner));
            }
            size++;
        }
        return calls;
    }

    /**
     * Writes a vertex.
     *
     * @param offset The index of its first word.
     * @param vertex The index of the vertex in the entry.
     */
    private void write(int offset, int vertex)
    {
        words[offset] = Float.floatToRawIntBits(triangles.getX(vertex));
        words[offset + 1] = Float.floatToRawIntBits(triangles.getY(vertex));
        words[offset + PICTURE] = Float.floatToRawIntBits(triangles.getU(vertex));
        words[offset + PICTURE + 1] = Float.floatToRawIntBits(triangles.getV(vertex));
        final int color = triangles.getColor(vertex);
        words[offset + COLOR] = GlQuads.pack(color >> RED_SHIFT & CHANNEL,
                                             color >> GREEN_SHIFT & CHANNEL,
                                             color & CHANNEL,
                                             color >>> ALPHA_SHIFT,
                                             order);
        System.arraycopy(source, 0, words, offset + RECTANGLE, QUADRUPLE);
    }

    /**
     * Draws the batch.
     *
     * @param gl The binding.
     * @return The number of draw calls, {@code 0} for an empty batch.
     */
    int flush(Gl gl)
    {
        if (size == 0)
        {
            return 0;
        }
        final int count = size * WORDS_PER_TRIANGLE;
        uploadView.clear();
        upload.put(words, 0, count);
        uploadView.position(0);
        gl.glBufferData(GlValues.ARRAY_BUFFER, BUFFER_BYTES, null, GlValues.DYNAMIC_DRAW);
        gl.glBufferSubData(GlValues.ARRAY_BUFFER, 0, count * Integer.BYTES, upload);
        gl.glDrawArrays(GlValues.TRIANGLES, 0, size * Mesh.CORNERS);
        size = 0;
        return 1;
    }
}
