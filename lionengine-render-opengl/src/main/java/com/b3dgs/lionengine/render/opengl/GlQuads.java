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
import java.nio.ShortBuffer;

import com.b3dgs.lionengine.render.RenderCommand;

/**
 * Vertices of the entries of a command buffer, as drawn by the sprite program (ADR-0026, ADR-0114,
 * REQ-SPRITE-010, REQ-PERF-002).
 *
 * <p>
 * Each entry is a quad of four vertices: top-left, top-right, bottom-right and bottom-left of its source rectangle,
 * limited to the part inside its texture. Each vertex holds {@link #WORDS_PER_VERTEX} 32-bit words,
 * {@link #VERTEX_BYTES} bytes: its position in logical-frame pixels (X right, Y down) and its texture coordinate (from
 * the top-left corner of the texture), four {@code float} values stored by their bits, then its color, four unsigned
 * bytes in the order red, green, blue, opacity in memory (read normalized by the sprite program): the tint's red, green
 * and blue, and the opacity, the alpha of the tint times the alpha of the entry rounded to the nearest of the 256
 * steps. The color word is written in the native byte order, the order of the buffer the words are copied into. The
 * position is that of the AWT renderer: the pivot at the entry's position offset by its viewport, rotated
 * counter-clockwise on screen, scaled, the position and the scale multiplied by the zoom of the viewport from its
 * top-left corner (ADR-0351), computed in {@code double} before the cast to {@code float}, so that the shared corners
 * of two entries placed side by side get the same bits. The array is filled from the start and reused; nothing is
 * allocated after the creation. Thread: the runtime thread.
 * </p>
 */
final class GlQuads
{
    /** Words of a vertex: position, texture coordinate, color. */
    static final int WORDS_PER_VERTEX = 5;
    /** Bytes of a vertex. */
    static final int VERTEX_BYTES = WORDS_PER_VERTEX * Integer.BYTES;
    /** Vertices of a quad. */
    static final int VERTICES_PER_QUAD = 4;
    /** Indices of a quad: two triangles. */
    static final int INDICES_PER_QUAD = 6;
    /** Words of a quad. */
    static final int WORDS_PER_QUAD = WORDS_PER_VERTEX * VERTICES_PER_QUAD;
    /** Offset of the texture coordinate in a vertex. */
    static final int TEX_COORD = 2;
    /** Offset of the color in a vertex. */
    static final int COLOR = 4;
    /** Shift of the alpha channel of a tint, and of the highest byte of a word. */
    private static final int ALPHA_SHIFT = 24;
    /** Shift of the red channel of a tint, and of the second byte of a word. */
    private static final int RED_SHIFT = 16;
    /** Shift of the green channel of a tint, and of the third byte of a word. */
    private static final int GREEN_SHIFT = 8;
    /** Mask of a channel. */
    private static final int CHANNEL = 0xFF;
    /** Half a step of a channel, added before a truncation to round to the nearest step. */
    private static final double HALF_STEP = 0.5;
    /** Rank of the top-right vertex. */
    private static final int TOP_RIGHT = 1;
    /** Rank of the bottom-right vertex. */
    private static final int BOTTOM_RIGHT = 2;
    /** Rank of the bottom-left vertex. */
    private static final int BOTTOM_LEFT = 3;
    /** Vertices of the two triangles of a quad. */
    private static final int[] CORNERS =
    {
        0, TOP_RIGHT, BOTTOM_RIGHT, BOTTOM_RIGHT, BOTTOM_LEFT, 0
    };

    /**
     * Creates the indices of quads whose vertices follow each other, for the index buffer of a pass.
     *
     * @param quads The number of quads (positive).
     * @return The indices, two triangles per quad, from position {@code 0}, in a direct buffer.
     */
    static ShortBuffer createIndices(int quads)
    {
        final ShortBuffer indices = ByteBuffer.allocateDirect(quads * INDICES_PER_QUAD * Short.BYTES)
                                              .order(ByteOrder.nativeOrder())
                                              .asShortBuffer();
        for (int quad = 0; quad < quads; quad++)
        {
            for (int i = 0; i < INDICES_PER_QUAD; i++)
            {
                indices.put(quad * INDICES_PER_QUAD + i, (short) (quad * VERTICES_PER_QUAD + CORNERS[i]));
            }
        }
        return indices;
    }

    /**
     * Returns the word whose four bytes, stored in a byte order, are red, green, blue and opacity in memory order.
     *
     * @param red The red, {@code [0, 255]}.
     * @param green The green, {@code [0, 255]}.
     * @param blue The blue, {@code [0, 255]}.
     * @param opacity The opacity, {@code [0, 255]}.
     * @param order The byte order the word is stored in.
     * @return The word.
     */
    static int pack(int red, int green, int blue, int opacity, ByteOrder order)
    {
        final int word;
        if (order == ByteOrder.LITTLE_ENDIAN)
        {
            word = opacity << ALPHA_SHIFT | blue << RED_SHIFT | green << GREEN_SHIFT | red;
        }
        else
        {
            word = red << ALPHA_SHIFT | green << RED_SHIFT | blue << GREEN_SHIFT | opacity;
        }
        return word;
    }

    /** Byte order of the color words. */
    private final ByteOrder order = ByteOrder.nativeOrder();
    /** Vertex words of the quads. */
    private final int[] vertices;
    /** Maximum number of quads. */
    private final int capacity;
    /** Number of quads. */
    private int size;
    /** Cosine of the rotation of the entry being added. */
    private double cos;
    /** Sine of the rotation of the entry being added. */
    private double sin;
    /** Abscissa of the pivot of the entry being added, in logical-frame pixels. */
    private double originX;
    /** Ordinate of the pivot of the entry being added, in logical-frame pixels. */
    private double originY;
    /** Width of the texture of the strips being added, in texels. */
    private double stripWidth;
    /** Height of the texture of the strips being added, in texels. */
    private double stripHeight;
    /** Whether the row {@code 0} of the texture of the strips being added is its bottom: a render target. */
    private boolean stripBottomUp;
    /** Color word of the strips being added. */
    private int stripColor;

    /**
     * Creates the quads.
     *
     * @param capacity The maximum number of quads (positive).
     */
    GlQuads(int capacity)
    {
        this.capacity = capacity;
        vertices = new int[capacity * WORDS_PER_QUAD];
    }

    /**
     * Adds the quad of an entry, unless its source rectangle has no part inside its texture.
     *
     * @param command The entry read from the render commands.
     * @param textureWidth The width of its texture in pixels.
     * @param textureHeight The height of its texture in pixels.
     * @return {@code true} if a quad was added.
     */
    boolean add(RenderCommand command, int textureWidth, int textureHeight)
    {
        final int sourceX = command.getSourceX();
        final int sourceY = command.getSourceY();
        final int left = Math.max(sourceX, 0);
        final int top = Math.max(sourceY, 0);
        final int right = Math.min(sourceX + command.getSourceWidth(), textureWidth);
        final int bottom = Math.min(sourceY + command.getSourceHeight(), textureHeight);
        final boolean inside = left < right && top < bottom;
        if (inside)
        {
            place(command);
            final double zoom = command.getViewportZoom();
            final double scaleX = command.getScaleX() * zoom;
            final double scaleY = command.getScaleY() * zoom;
            final double pivotX = sourceX + (double) command.getPivotX();
            final double pivotY = sourceY + (double) command.getPivotY();
            final double x0 = (left - pivotX) * scaleX;
            final double x1 = (right - pivotX) * scaleX;
            final double y0 = (top - pivotY) * scaleY;
            final double y1 = (bottom - pivotY) * scaleY;
            final float s0 = (float) (left / (double) textureWidth);
            final float s1 = (float) (right / (double) textureWidth);
            final float t0 = (float) (top / (double) textureHeight);
            final float t1 = (float) (bottom / (double) textureHeight);
            final int base = size * WORDS_PER_QUAD;
            vertex(base, x0, y0, s0, t0);
            vertex(base + TOP_RIGHT * WORDS_PER_VERTEX, x1, y0, s1, t0);
            vertex(base + BOTTOM_RIGHT * WORDS_PER_VERTEX, x1, y1, s1, t1);
            vertex(base + BOTTOM_LEFT * WORDS_PER_VERTEX, x0, y1, s0, t1);
            color(base, command.getTint(), command.getAlpha());
            size++;
        }
        return inside;
    }

    /**
     * Sets the texture and the color of the strips added from now on ({@link #addStrip(int, int, int, double,
     * double, int)}).
     *
     * @param textureWidth The width of their texture in texels.
     * @param textureHeight The height of their texture in texels.
     * @param bottomUp {@code true} if the row {@code 0} of the texture is its bottom, as the texture of a render
     *            target; {@code false} if it is its top, as the texture of an image.
     * @param tint Their tint, {@code 0xAARRGGBB}.
     * @param alpha Their alpha, {@code [0, 1]}.
     */
    void strips(int textureWidth, int textureHeight, boolean bottomUp, int tint, float alpha)
    {
        stripWidth = textureWidth;
        stripHeight = textureHeight;
        stripBottomUp = bottomUp;
        stripColor = word(tint, alpha);
    }

    /**
     * Adds a strip: the pixels of one line of the frame, their texture coordinate interpolated from its left edge to
     * its right edge along one row of the texture, read at the center of that row (ADR-0256, ADR-0260).
     *
     * @param line The line of the frame, from its top.
     * @param left The column of its first pixel.
     * @param right The column after its last pixel.
     * @param from The texture coordinate at its left edge, in texels from the left of the texture.
     * @param to The texture coordinate at its right edge, in texels from the left of the texture.
     * @param row The row of the texture, from the top of the image it holds.
     */
    void addStrip(int line, int left, int right, double from, double to, int row)
    {
        final double center = (row + HALF_STEP) / stripHeight;
        final int t = Float.floatToRawIntBits((float) (stripBottomUp ? 1.0 - center : center));
        final int s0 = Float.floatToRawIntBits((float) (from / stripWidth));
        final int s1 = Float.floatToRawIntBits((float) (to / stripWidth));
        final int base = size * WORDS_PER_QUAD;
        for (int vertex = 0; vertex < VERTICES_PER_QUAD; vertex++)
        {
            final int offset = base + vertex * WORDS_PER_VERTEX;
            final boolean rightSide = vertex == TOP_RIGHT || vertex == BOTTOM_RIGHT;
            vertices[offset] = Float.floatToRawIntBits((float) (rightSide ? right : left));
            vertices[offset + 1] = Float.floatToRawIntBits((float) (vertex >= BOTTOM_RIGHT ? line + 1 : line));
            vertices[offset + TEX_COORD] = rightSide ? s1 : s0;
            vertices[offset + TEX_COORD + 1] = t;
            vertices[offset + COLOR] = stripColor;
        }
        size++;
    }

    /**
     * Reads the rotation and the pivot position of an entry, the position multiplied by the zoom of its viewport. An
     * entry with no rotation takes the cosine 1 and the sine 0 without any trigonometric call.
     *
     * @param command The entry read from the render commands.
     */
    private void place(RenderCommand command)
    {
        final float rotation = command.getRotation();
        if (Float.compare(rotation, 0.0F) == 0)
        {
            cos = 1.0;
            sin = 0.0;
        }
        else
        {
            final double radians = Math.toRadians(rotation);
            cos = Math.cos(radians);
            sin = Math.sin(radians);
        }
        final double zoom = command.getViewportZoom();
        originX = command.getViewportX() + command.getX() * zoom;
        originY = command.getViewportY() + command.getY() * zoom;
    }

    /**
     * Writes the position and the texture coordinate of a vertex.
     *
     * @param offset The offset of the vertex.
     * @param x The abscissa from the pivot, scaled, before the rotation.
     * @param y The ordinate from the pivot, scaled, before the rotation.
     * @param s The horizontal texture coordinate.
     * @param t The vertical texture coordinate, from the top.
     */
    private void vertex(int offset, double x, double y, float s, float t)
    {
        vertices[offset] = Float.floatToRawIntBits((float) (originX + cos * x + sin * y));
        vertices[offset + 1] = Float.floatToRawIntBits((float) (originY - sin * x + cos * y));
        vertices[offset + TEX_COORD] = Float.floatToRawIntBits(s);
        vertices[offset + TEX_COORD + 1] = Float.floatToRawIntBits(t);
    }

    /**
     * Writes the color of the four vertices of a quad.
     *
     * @param base The offset of the quad.
     * @param tint The tint, {@code 0xAARRGGBB}.
     * @param alpha The alpha of the entry, {@code [0, 1]}.
     */
    private void color(int base, int tint, float alpha)
    {
        final int color = word(tint, alpha);
        for (int i = 0; i < VERTICES_PER_QUAD; i++)
        {
            vertices[base + i * WORDS_PER_VERTEX + COLOR] = color;
        }
    }

    /**
     * Returns the color word of a tint and an alpha.
     *
     * @param tint The tint, {@code 0xAARRGGBB}.
     * @param alpha The alpha of the entry, {@code [0, 1]}.
     * @return The word: the red, the green and the blue of the tint, then the opacity, in memory order.
     */
    private int word(int tint, float alpha)
    {
        final int opacity = (int) ((tint >>> ALPHA_SHIFT) * (double) alpha + HALF_STEP);
        return pack((tint >> RED_SHIFT) & CHANNEL, (tint >> GREEN_SHIFT) & CHANNEL, tint & CHANNEL, opacity, order);
    }

    /**
     * Returns the number of quads.
     *
     * @return The number of quads added since the last clear.
     */
    int size()
    {
        return size;
    }

    /**
     * Tells whether no more quad can be added.
     *
     * @return {@code true} if the capacity is reached.
     */
    boolean isFull()
    {
        return size == capacity;
    }

    /**
     * Returns the vertex words, {@link #size()} quads of {@link #WORDS_PER_QUAD} words from the start.
     *
     * @return The words, not copied.
     */
    int[] getVertices()
    {
        return vertices;
    }

    /**
     * Removes the quads.
     */
    void clear()
    {
        size = 0;
    }
}
