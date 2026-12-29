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
package com.b3dgs.lionengine.render;

import java.util.Arrays;

import com.b3dgs.lionengine.Checks;

/**
 * Triangles of an entry on the drawing target, for the render backends (ADR-0581, ADR-0582, REQ-SPRITE-020,
 * REQ-SPRITE-021): the ones of its mesh, or two for its rectangle, placed with its pivot, its scale, its rotation and
 * its viewport, and colored with its tint and its opacity. Every backend draws a mesh, or an entry with a material,
 * from the same numbers.
 *
 * <p>
 * A pixel is covered by a triangle that holds its center. Allocates only to hold a mesh larger than all the previous
 * ones.
 * </p>
 *
 * @since 11.0.0
 */
public final class EntryTriangles
{
    /** Vertices of a rectangle. */
    private static final int RECTANGLE = 4;
    /** Triangles of a rectangle. */
    private static final int RECTANGLE_TRIANGLES = 2;
    /** Vertices of the two triangles of a rectangle: from the top-left one, clockwise. */
    private static final int[] RECTANGLE_CORNERS =
    {
        0, 1, 2, 2, 3, 0
    };
    /** Bottom-right vertex of a rectangle. */
    private static final int BOTTOM_RIGHT = 2;
    /** Largest value of a channel. */
    private static final int CHANNEL = 0xFF;
    /** Bits of a channel. */
    private static final int CHANNEL_BITS = 8;
    /** Position of the alpha channel. */
    private static final int ALPHA_SHIFT = 24;
    /** Position of the red channel. */
    private static final int RED_SHIFT = 16;
    /** Half a step, to round. */
    private static final double HALF = 0.5;

    /** Horizontal places of the vertices. */
    private float[] placesX = new float[RECTANGLE];
    /** Vertical places of the vertices. */
    private float[] placesY = new float[RECTANGLE];
    /** Horizontal points of the picture. */
    private float[] picturesX = new float[RECTANGLE];
    /** Vertical points of the picture. */
    private float[] picturesY = new float[RECTANGLE];
    /** Colors of the vertices. */
    private int[] colors = new int[RECTANGLE];
    /** Mesh of the entry, {@code null} for its rectangle. */
    private Mesh mesh;
    /** Number of triangles. */
    private int triangles;
    /** Horizontal place of the pivot. */
    private double originX;
    /** Vertical place of the pivot. */
    private double originY;
    /** Horizontal pivot in the source rectangle. */
    private double pivotX;
    /** Vertical pivot in the source rectangle. */
    private double pivotY;
    /** Horizontal scale and zoom. */
    private double scaleX;
    /** Vertical scale and zoom. */
    private double scaleY;
    /** Cosine of the rotation. */
    private double cos;
    /** Sine of the rotation. */
    private double sin;
    /** Tint of the entry. */
    private int tint;
    /** Opacity of the entry. */
    private double alpha;

    /**
     * Creates a holder without triangle.
     */
    public EntryTriangles()
    {
        super();
    }

    /**
     * Reads the triangles of an entry. The rectangle of an entry without mesh is the part of its source rectangle that
     * is inside the texture.
     *
     * @param command The entry (never {@code null}).
     * @param textureWidth The width of its texture in pixels.
     * @param textureHeight The height of its texture in pixels.
     * @throws IllegalArgumentException If {@code command} is {@code null}.
     */
    public void read(RenderCommand command, int textureWidth, int textureHeight)
    {
        Checks.notNull(command, "Command");
        place(command);
        mesh = command.getMesh();
        if (mesh == null)
        {
            readRectangle(command, textureWidth, textureHeight);
        }
        else
        {
            readMesh();
        }
    }

    /**
     * Reads where the entry is drawn, its tint and its opacity.
     *
     * @param command The entry.
     */
    private void place(RenderCommand command)
    {
        final double zoom = command.getViewportZoom();
        final double rotation = command.getPlacedRotation();
        final boolean turned = Double.compare(Math.abs(rotation), 0.0) != 0;
        final double radians = Math.toRadians(rotation);
        cos = turned ? Math.cos(radians) : 1.0;
        sin = turned ? Math.sin(radians) : 0.0;
        originX = command.getPlacedX();
        originY = command.getPlacedY();
        pivotX = command.getPivotX();
        pivotY = command.getPivotY();
        scaleX = command.getScaleX() * zoom;
        scaleY = command.getScaleY() * zoom;
        tint = command.getTint();
        alpha = command.getAlpha();
    }

    /**
     * Makes the two triangles of the source rectangle, none when it is outside the texture.
     *
     * @param command The entry.
     * @param textureWidth The width of its texture in pixels.
     * @param textureHeight The height of its texture in pixels.
     */
    private void readRectangle(RenderCommand command, int textureWidth, int textureHeight)
    {
        final int x = command.getSourceX();
        final int y = command.getSourceY();
        final int left = Math.max(-x, 0);
        final int top = Math.max(-y, 0);
        final int right = Math.min(command.getSourceWidth(), textureWidth - x);
        final int bottom = Math.min(command.getSourceHeight(), textureHeight - y);
        triangles = left < right && top < bottom ? RECTANGLE_TRIANGLES : 0;
        corner(0, left, top);
        corner(1, right, top);
        corner(BOTTOM_RIGHT, right, bottom);
        corner(BOTTOM_RIGHT + 1, left, bottom);
        Arrays.fill(colors, 0, RECTANGLE, color(CommandBuffer.NO_TINT));
    }

    /**
     * Places a corner of the rectangle, which shows the point of the picture it stands on.
     *
     * @param index The index of the vertex.
     * @param x The horizontal position in the source rectangle.
     * @param y The vertical position in the source rectangle.
     */
    private void corner(int index, int x, int y)
    {
        vertex(index, x, y, (float) x, (float) y);
    }

    /**
     * Places the vertices of the mesh.
     */
    private void readMesh()
    {
        final int count = mesh.getVertexCount();
        if (count > colors.length)
        {
            placesX = new float[count];
            placesY = new float[count];
            picturesX = new float[count];
            picturesY = new float[count];
            colors = new int[count];
        }
        for (int i = 0; i < count; i++)
        {
            vertex(i, mesh.getX(i), mesh.getY(i), mesh.getU(i), mesh.getV(i));
            colors[i] = color(mesh.getColor(i));
        }
        triangles = mesh.getTriangleCount();
    }

    /**
     * Places a vertex.
     *
     * @param index The index of the vertex.
     * @param x The horizontal place, in pixels from the left edge of the source rectangle.
     * @param y The vertical place, in pixels from the top edge of the source rectangle.
     * @param u The horizontal point of the picture.
     * @param v The vertical point of the picture.
     */
    private void vertex(int index, double x, double y, float u, float v)
    {
        final double fromX = (x - pivotX) * scaleX;
        final double fromY = (y - pivotY) * scaleY;
        placesX[index] = (float) (originX + cos * fromX + sin * fromY);
        placesY[index] = (float) (originY - sin * fromX + cos * fromY);
        picturesX[index] = u;
        picturesY[index] = v;
    }

    /**
     * Multiplies the color of a vertex by the tint and the opacity of the entry.
     *
     * @param argb The color of the vertex.
     * @return The color.
     */
    private int color(int argb)
    {
        final double opacity = (argb >>> ALPHA_SHIFT) * (tint >>> ALPHA_SHIFT) * alpha / CHANNEL;
        int result = (int) (opacity + HALF) << ALPHA_SHIFT;
        for (int shift = 0; shift <= RED_SHIFT; shift += CHANNEL_BITS)
        {
            final int product = (argb >> shift & CHANNEL) * (tint >> shift & CHANNEL);
            result |= (product * 2 + CHANNEL) / (CHANNEL * 2) << shift;
        }
        return result;
    }

    /**
     * Returns the number of triangles, to be drawn in their order.
     *
     * @return The number of triangles, {@code 0} for an entry that draws nothing.
     */
    public int getTriangleCount()
    {
        return triangles;
    }

    /**
     * Returns a vertex of a triangle.
     *
     * @param triangle The index of the triangle, in {@code [0, getTriangleCount())}.
     * @param corner The corner, {@code 0} to {@code 2}.
     * @return The index of the vertex.
     */
    public int getVertex(int triangle, int corner)
    {
        return mesh == null ? RECTANGLE_CORNERS[triangle * Mesh.CORNERS + corner] : mesh.getVertex(triangle, corner);
    }

    /**
     * Returns the horizontal place of a vertex.
     *
     * @param vertex The index of the vertex.
     * @return The place on the drawing target, in pixels from its left edge.
     */
    public float getX(int vertex)
    {
        return placesX[vertex];
    }

    /**
     * Returns the vertical place of a vertex.
     *
     * @param vertex The index of the vertex.
     * @return The place on the drawing target, in pixels from its top edge.
     */
    public float getY(int vertex)
    {
        return placesY[vertex];
    }

    /**
     * Returns the horizontal point of the picture a vertex shows.
     *
     * @param vertex The index of the vertex.
     * @return The point in texels from the left edge of the source rectangle.
     */
    public float getU(int vertex)
    {
        return picturesX[vertex];
    }

    /**
     * Returns the vertical point of the picture a vertex shows.
     *
     * @param vertex The index of the vertex.
     * @return The point in texels from the top edge of the source rectangle.
     */
    public float getV(int vertex)
    {
        return picturesY[vertex];
    }

    /**
     * Returns the color a vertex multiplies the picture by.
     *
     * @param vertex The index of the vertex.
     * @return The color with the tint and the opacity of the entry, packed {@code 0xAARRGGBB}, straight alpha.
     */
    public int getColor(int vertex)
    {
        return colors[vertex];
    }
}
