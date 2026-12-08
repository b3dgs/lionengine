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
import java.nio.IntBuffer;
import java.nio.ShortBuffer;
import java.util.Arrays;

import com.b3dgs.lionengine.render.RenderCommand;

/**
 * Quads of the normal pass of the OpenGL renderer: the vertices of the quads of {@link GlQuads}, each completed with
 * its texture coordinate in the normal map and the matrix of the normals of its entry (ADR-0209, REQ-SPRITE-017).
 *
 * <p>
 * Each vertex holds {@value #WORDS_PER_VERTEX} words: the position, the texture coordinate and the packed color of
 * {@link GlQuads}, then the texture coordinate in the normal map, the source rectangle clipped to the texture of the
 * entry divided by the size of the normal map, and the matrix turning the {@code x} and {@code y} of a normal of the
 * map into the frame, {@code y} up, by rows: {@code (fx cos, -fy sin, fx sin, fy cos)}, {@code fx} and {@code fy} being
 * {@code -1} on an axis of negative scale and {@code 1} otherwise, and the rotation counter-clockwise on screen. A
 * frame allocates nothing. Thread: the thread of the context.
 * </p>
 */
final class GlNormalQuads
{
    /** Maximum number of quads of a batch. */
    static final int BATCH_QUADS = 256;
    /** Words of a vertex. */
    static final int WORDS_PER_VERTEX = 11;
    /** Bytes of a vertex. */
    static final int VERTEX_BYTES = WORDS_PER_VERTEX * Integer.BYTES;
    /** Index of the texture coordinate in the normal map in a vertex. */
    static final int NORMAL_COORD = GlQuads.WORDS_PER_VERTEX;
    /** Index of the matrix of the normals in a vertex. */
    static final int BASIS = NORMAL_COORD + 2;
    /** Indices of a quad: two triangles. */
    static final int INDICES_PER_QUAD = 6;
    /** Words of a quad. */
    private static final int WORDS_PER_QUAD = WORDS_PER_VERTEX * GlQuads.VERTICES_PER_QUAD;
    /** Corners of the two triangles of a quad. */
    private static final int[] CORNERS =
    {
        0, 1, 2, 2, 3, 0
    };
    /** Index of the second row of the matrix. */
    private static final int SECOND_ROW = 2;
    /** Index of the last value of the matrix. */
    private static final int LAST = 3;

    /**
     * Creates the indices of the quads of a batch.
     *
     * @return The indices, two triangles per quad, from position {@code 0}.
     */
    static ShortBuffer createIndices()
    {
        final ShortBuffer indices = ByteBuffer.allocateDirect(BATCH_QUADS * INDICES_PER_QUAD * Short.BYTES)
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

    /** Quad of the entry being added. */
    private final GlQuads quad = new GlQuads(1);
    /** Matrix of the normals of the entry being added. */
    private final float[] axes = new float[GlQuads.VERTICES_PER_QUAD];
    /** Vertex words of the batch, in the byte order of {@link GlQuads}. */
    private final IntBuffer words = ByteBuffer.allocateDirect(BATCH_QUADS * WORDS_PER_QUAD * Integer.BYTES)
                                              .order(ByteOrder.nativeOrder())
                                              .asIntBuffer();
    /** Number of quads of the batch. */
    private int size;

    /**
     * Creates an empty batch.
     */
    GlNormalQuads()
    {
        super();
    }

    /**
     * Adds the quad of an entry, unless its source rectangle has no part inside its texture.
     *
     * @param command The entry.
     * @param textureWidth The width of its texture.
     * @param textureHeight The height of its texture.
     * @param normalWidth The width of its normal map, positive ({@code 1} without one).
     * @param normalHeight The height of its normal map, positive ({@code 1} without one).
     * @return {@code true} if added.
     */
    boolean add(RenderCommand command, int textureWidth, int textureHeight, int normalWidth, int normalHeight)
    {
        final boolean inside = quad.add(command, textureWidth, textureHeight);
        if (inside)
        {
            final int sourceX = command.getSourceX();
            final int sourceY = command.getSourceY();
            final int left = Math.max(sourceX, 0);
            final int top = Math.max(sourceY, 0);
            final int right = Math.min(sourceX + command.getSourceWidth(), textureWidth);
            final int bottom = Math.min(sourceY + command.getSourceHeight(), textureHeight);
            final float s0 = (float) (left / (double) normalWidth);
            final float s1 = (float) (right / (double) normalWidth);
            final float t0 = (float) (top / (double) normalHeight);
            final float t1 = (float) (bottom / (double) normalHeight);
            basis(command);
            final int[] vertices = quad.getVertices();
            final int base = size * WORDS_PER_QUAD;
            for (int vertex = 0; vertex < GlQuads.VERTICES_PER_QUAD; vertex++)
            {
                final int offset = base + vertex * WORDS_PER_VERTEX;
                copy(vertices, vertex, offset);
                final boolean rightSide = vertex == 1 || vertex == 2;
                final boolean bottomSide = vertex >= 2;
                words.put(offset + NORMAL_COORD, Float.floatToRawIntBits(rightSide ? s1 : s0));
                words.put(offset + NORMAL_COORD + 1, Float.floatToRawIntBits(bottomSide ? t1 : t0));
            }
            quad.clear();
            size++;
        }
        return inside;
    }

    /**
     * Sets the texture and the opacity of the strips added from now on ({@link #addStrip(int, int, int, double,
     * double, int)}): those of an entry given a line table, which has no normal map (ADR-0256, ADR-0259).
     *
     * @param textureWidth The width of their texture in texels.
     * @param textureHeight The height of their texture in texels.
     * @param tint Their tint, {@code 0xAARRGGBB}.
     * @param alpha Their alpha, {@code [0, 1]}.
     */
    void strips(int textureWidth, int textureHeight, int tint, float alpha)
    {
        quad.strips(textureWidth, textureHeight, false, tint, alpha);
    }

    /**
     * Adds a strip of an entry given a line table: its coverage is read as for a quad, and it has no normal.
     *
     * @param line The line of the frame, from its top.
     * @param left The column of its first pixel.
     * @param right The column after its last pixel.
     * @param from The texture coordinate at its left edge, in texels from the left of the texture.
     * @param to The texture coordinate at its right edge, in texels from the left of the texture.
     * @param row The row of the texture, from its top.
     */
    void addStrip(int line, int left, int right, double from, double to, int row)
    {
        quad.addStrip(line, left, right, from, to, row);
        Arrays.fill(axes, 0.0F);
        final int[] vertices = quad.getVertices();
        final int base = size * WORDS_PER_QUAD;
        for (int vertex = 0; vertex < GlQuads.VERTICES_PER_QUAD; vertex++)
        {
            final int offset = base + vertex * WORDS_PER_VERTEX;
            copy(vertices, vertex, offset);
            words.put(offset + NORMAL_COORD, 0);
            words.put(offset + NORMAL_COORD + 1, 0);
        }
        quad.clear();
        size++;
    }

    /**
     * Writes the words of a vertex of the quad and the matrix of the normals of its entry.
     *
     * @param vertices The words of the quad.
     * @param vertex The vertex, in {@code [0, 4)}.
     * @param offset The offset of the vertex in the batch, in words.
     */
    private void copy(int[] vertices, int vertex, int offset)
    {
        for (int word = 0; word < GlQuads.WORDS_PER_VERTEX; word++)
        {
            words.put(offset + word, vertices[vertex * GlQuads.WORDS_PER_VERTEX + word]);
        }
        for (int value = 0; value < axes.length; value++)
        {
            words.put(offset + BASIS + value, Float.floatToRawIntBits(axes[value]));
        }
    }

    /**
     * Computes the matrix of the normals of an entry.
     *
     * @param command The entry.
     */
    private void basis(RenderCommand command)
    {
        final double radians = Math.toRadians(command.getRotation());
        final double cos = Math.cos(radians);
        final double sin = Math.sin(radians);
        final double flipX = command.getScaleX() < 0.0F ? -1.0 : 1.0;
        final double flipY = command.getScaleY() < 0.0F ? -1.0 : 1.0;
        axes[0] = (float) (flipX * cos);
        axes[1] = (float) (-flipY * sin);
        axes[SECOND_ROW] = (float) (flipX * sin);
        axes[LAST] = (float) (flipY * cos);
    }

    /**
     * Returns the number of quads of the batch.
     *
     * @return The number of quads.
     */
    int size()
    {
        return size;
    }

    /**
     * Tells whether the batch is full.
     *
     * @return {@code true} if it holds {@link #BATCH_QUADS} quads.
     */
    boolean isFull()
    {
        return size == BATCH_QUADS;
    }

    /**
     * Returns the vertex words of the batch, from position {@code 0}.
     *
     * @return The words, {@link #WORDS_PER_VERTEX} per vertex, four vertices per quad.
     */
    IntBuffer getWords()
    {
        return words;
    }

    /**
     * Empties the batch.
     */
    void clear()
    {
        size = 0;
    }
}
