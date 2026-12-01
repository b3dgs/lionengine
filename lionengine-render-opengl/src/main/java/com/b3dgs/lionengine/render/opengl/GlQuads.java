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

import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * Vertices of the entries of a command buffer, as drawn by the sprite program (ADR-0026, ADR-0114,
 * REQ-SPRITE-010).
 *
 * <p>
 * Each entry is a quad of four vertices: top-left, top-right, bottom-right and bottom-left of its source rectangle,
 * limited to the part inside its texture. Each vertex holds {@link #FLOATS_PER_VERTEX} values: its position in
 * logical-frame pixels (X right, Y down), its texture coordinate (from the top-left corner of the texture), and its
 * color, the tint's red, green and blue in {@code [0, 1]} and the opacity (the alpha of the tint times the alpha of the
 * entry). The position is that of the AWT renderer: the pivot at the entry's position offset by its viewport, rotated
 * counter-clockwise on screen, scaled. The array is filled from the start and reused; nothing is allocated after the
 * creation. Thread: the runtime thread.
 * </p>
 */
final class GlQuads
{
    /** Values of a vertex: position, texture coordinate, color. */
    static final int FLOATS_PER_VERTEX = 8;
    /** Vertices of a quad. */
    static final int VERTICES_PER_QUAD = 4;
    /** Values of a quad. */
    static final int FLOATS_PER_QUAD = FLOATS_PER_VERTEX * VERTICES_PER_QUAD;
    /** Offset of the texture coordinate in a vertex. */
    private static final int TEX_COORD = 2;
    /** Offset of the red value in a vertex. */
    private static final int RED = 4;
    /** Offset of the green value in a vertex. */
    private static final int GREEN = 5;
    /** Offset of the blue value in a vertex. */
    private static final int BLUE = 6;
    /** Offset of the opacity in a vertex. */
    private static final int OPACITY = 7;
    /** Shift of the alpha channel of a tint. */
    private static final int ALPHA_SHIFT = 24;
    /** Shift of the red channel of a tint. */
    private static final int RED_SHIFT = 16;
    /** Shift of the green channel of a tint. */
    private static final int GREEN_SHIFT = 8;
    /** Mask of a channel. */
    private static final int CHANNEL = 0xFF;
    /** Maximum value of a channel. */
    private static final double CHANNEL_MAX = 255.0;
    /** Rank of the top-right vertex. */
    private static final int TOP_RIGHT = 1;
    /** Rank of the bottom-right vertex. */
    private static final int BOTTOM_RIGHT = 2;
    /** Rank of the bottom-left vertex. */
    private static final int BOTTOM_LEFT = 3;

    /** Vertex values of the quads. */
    private final float[] vertices;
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

    /**
     * Creates the quads.
     *
     * @param capacity The maximum number of quads (positive).
     */
    GlQuads(int capacity)
    {
        this.capacity = capacity;
        vertices = new float[capacity * FLOATS_PER_QUAD];
    }

    /**
     * Adds the quad of an entry, unless its source rectangle has no part inside its texture.
     *
     * @param commands The render commands.
     * @param entry The entry index.
     * @param textureWidth The width of its texture in pixels.
     * @param textureHeight The height of its texture in pixels.
     * @return {@code true} if a quad was added.
     */
    boolean add(CommandBuffer commands, int entry, int textureWidth, int textureHeight)
    {
        final int sourceX = commands.getSourceX(entry);
        final int sourceY = commands.getSourceY(entry);
        final int left = Math.max(sourceX, 0);
        final int top = Math.max(sourceY, 0);
        final int right = Math.min(sourceX + commands.getSourceWidth(entry), textureWidth);
        final int bottom = Math.min(sourceY + commands.getSourceHeight(entry), textureHeight);
        final boolean inside = left < right && top < bottom;
        if (inside)
        {
            place(commands, entry);
            final double scaleX = commands.getScaleX(entry);
            final double scaleY = commands.getScaleY(entry);
            final double pivotX = sourceX + (double) commands.getPivotX(entry);
            final double pivotY = sourceY + (double) commands.getPivotY(entry);
            final double x0 = (left - pivotX) * scaleX;
            final double x1 = (right - pivotX) * scaleX;
            final double y0 = (top - pivotY) * scaleY;
            final double y1 = (bottom - pivotY) * scaleY;
            final float s0 = (float) (left / (double) textureWidth);
            final float s1 = (float) (right / (double) textureWidth);
            final float t0 = (float) (top / (double) textureHeight);
            final float t1 = (float) (bottom / (double) textureHeight);
            final int base = size * FLOATS_PER_QUAD;
            vertex(base, x0, y0, s0, t0);
            vertex(base + TOP_RIGHT * FLOATS_PER_VERTEX, x1, y0, s1, t0);
            vertex(base + BOTTOM_RIGHT * FLOATS_PER_VERTEX, x1, y1, s1, t1);
            vertex(base + BOTTOM_LEFT * FLOATS_PER_VERTEX, x0, y1, s0, t1);
            color(base, commands.getTint(entry), commands.getAlpha(entry));
            size++;
        }
        return inside;
    }

    /**
     * Reads the rotation and the pivot position of an entry. An entry with no rotation takes the cosine 1 and the
     * sine 0 without any trigonometric call.
     *
     * @param commands The render commands.
     * @param entry The entry index.
     */
    private void place(CommandBuffer commands, int entry)
    {
        final float rotation = commands.getRotation(entry);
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
        originX = commands.getViewportX(entry) + (double) commands.getX(entry);
        originY = commands.getViewportY(entry) + (double) commands.getY(entry);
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
        vertices[offset] = (float) (originX + cos * x + sin * y);
        vertices[offset + 1] = (float) (originY - sin * x + cos * y);
        vertices[offset + TEX_COORD] = s;
        vertices[offset + TEX_COORD + 1] = t;
    }

    /**
     * Writes the color of the four vertices of a quad.
     *
     * @param base The offset of the quad.
     * @param tint The tint, {@code 0xAARRGGBB}.
     * @param alpha The alpha of the entry.
     */
    private void color(int base, int tint, float alpha)
    {
        final float red = (float) (((tint >> RED_SHIFT) & CHANNEL) / CHANNEL_MAX);
        final float green = (float) (((tint >> GREEN_SHIFT) & CHANNEL) / CHANNEL_MAX);
        final float blue = (float) ((tint & CHANNEL) / CHANNEL_MAX);
        final float opacity = (float) ((tint >>> ALPHA_SHIFT) / CHANNEL_MAX * alpha);
        for (int i = 0; i < VERTICES_PER_QUAD; i++)
        {
            final int offset = base + i * FLOATS_PER_VERTEX;
            vertices[offset + RED] = red;
            vertices[offset + GREEN] = green;
            vertices[offset + BLUE] = blue;
            vertices[offset + OPACITY] = opacity;
        }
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
     * Returns the vertex values, {@link #size()} quads of {@link #FLOATS_PER_QUAD} values from the start.
     *
     * @return The values, not copied.
     */
    float[] getVertices()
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
