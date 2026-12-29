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
 * Triangles an entry is drawn through instead of its rectangle, given with {@link CommandBuffer#mesh(Mesh, WrapMode)}:
 * a flag that waves, a rope, a deformed body, a shadow laid on the ground (ADR-0582, REQ-SPRITE-021).
 *
 * <p>
 * Each vertex has a place, in pixels from the top-left corner of the source rectangle of the entry, {@code y} down,
 * before the pivot, the scale and the rotation of the entry; a point of the picture it shows, in texels from the same
 * corner; and a color which multiplies the picture, {@link CommandBuffer#NO_TINT} by default. A triangle joins three
 * vertices, in any order, and mixes their points of the picture and their colors across it. The triangles are drawn in
 * the order added, each over the previous ones; two triangles sharing an edge leave no gap and no pixel drawn twice
 * between them.
 * </p>
 *
 * <p>
 * The buffer refers to the mesh until its next {@link CommandBuffer#clear()}: two different shapes in one frame are two
 * meshes, while the same mesh can be given to many entries. The arrays grow when needed: a mesh of a stable size
 * allocates nothing. Runtime thread.
 * </p>
 *
 * @since 11.0.0
 */
public final class Mesh
{
    /** Vertices of a triangle. */
    public static final int CORNERS = 3;
    /** Triangles of a cell of a grid. */
    private static final int CELL_TRIANGLES = 2;
    /** Name of a place, for the message of a refusal. */
    private static final String NAME_PLACE = "Position";
    /** Name of a point of the picture, for the message of a refusal. */
    private static final String NAME_PICTURE = "Point of the picture";
    /** Middle of the message of an index refused. */
    private static final String OUTSIDE = " outside [0, ";
    /** Growth factor of the arrays. */
    private static final int GROWTH = 2;

    /** Horizontal places. */
    private float[] placesX;
    /** Vertical places. */
    private float[] placesY;
    /** Horizontal points of the picture. */
    private float[] picturesX;
    /** Vertical points of the picture. */
    private float[] picturesY;
    /** Colors. */
    private int[] colors;
    /** Number of vertices. */
    private int vertexCount;
    /** Vertices of the triangles, three by three. */
    private int[] indices;
    /** Number of triangles. */
    private int triangleCount;

    /**
     * Creates a rectangle cut in cells, at rest: drawn as it is, it shows the picture unchanged. The vertex of the
     * column {@code c} and the row {@code r} is {@code r * (columns + 1) + c}, to be moved with
     * {@link #setPosition(int, double, double)}.
     *
     * @param columns The number of cells across (positive).
     * @param rows The number of cells down (positive).
     * @param width The width in pixels (positive).
     * @param height The height in pixels (positive).
     * @return The mesh.
     * @throws IllegalArgumentException If a value is not positive.
     */
    public static Mesh grid(int columns, int rows, int width, int height)
    {
        Checks.positive(columns, rows, "Cells");
        Checks.positive(width, height, "Size");

        final Mesh mesh = new Mesh((columns + 1) * (rows + 1), columns * rows * CELL_TRIANGLES);
        for (int row = 0; row <= rows; row++)
        {
            final double y = (double) height * row / rows;
            for (int column = 0; column <= columns; column++)
            {
                final double x = (double) width * column / columns;
                mesh.addVertex(x, y, x, y);
            }
        }
        for (int cell = 0; cell < columns * rows; cell++)
        {
            final int first = cell + cell / columns;
            final int below = first + columns + 1;
            mesh.addTriangle(first, first + 1, below + 1);
            mesh.addTriangle(first, below + 1, below);
        }
        return mesh;
    }

    /**
     * Creates an empty mesh.
     *
     * @param vertices The number of vertices held without growing (positive).
     * @param triangles The number of triangles held without growing (positive).
     * @throws IllegalArgumentException If a value is not positive.
     */
    public Mesh(int vertices, int triangles)
    {
        super();

        Checks.positive(vertices, "Vertices");
        Checks.positive(triangles, "Triangles");
        placesX = new float[vertices];
        placesY = new float[vertices];
        picturesX = new float[vertices];
        picturesY = new float[vertices];
        colors = new int[vertices];
        indices = new int[triangles * CORNERS];
    }

    /**
     * Removes every vertex and triangle. The capacity is kept.
     */
    public void clear()
    {
        vertexCount = 0;
        triangleCount = 0;
    }

    /**
     * Adds a vertex without color.
     *
     * @param x The horizontal place in pixels (finite).
     * @param y The vertical place in pixels (finite).
     * @param u The horizontal point of the picture in texels (finite).
     * @param v The vertical point of the picture in texels (finite).
     * @return The index of the vertex, {@code 0} for the first one.
     * @throws IllegalArgumentException If a value is not finite; nothing is added.
     */
    public int addVertex(double x, double y, double u, double v)
    {
        Checks.finite(x, y, NAME_PLACE);
        Checks.finite(u, v, NAME_PICTURE);
        if (vertexCount == colors.length)
        {
            final int capacity = vertexCount * GROWTH;
            placesX = Arrays.copyOf(placesX, capacity);
            placesY = Arrays.copyOf(placesY, capacity);
            picturesX = Arrays.copyOf(picturesX, capacity);
            picturesY = Arrays.copyOf(picturesY, capacity);
            colors = Arrays.copyOf(colors, capacity);
        }
        final int vertex = vertexCount;
        placesX[vertex] = (float) x;
        placesY[vertex] = (float) y;
        picturesX[vertex] = (float) u;
        picturesY[vertex] = (float) v;
        colors[vertex] = CommandBuffer.NO_TINT;
        vertexCount++;
        return vertex;
    }

    /**
     * Adds a triangle. A triangle without area draws nothing.
     *
     * @param first The index of its first vertex.
     * @param second The index of its second vertex.
     * @param third The index of its third vertex.
     * @throws IndexOutOfBoundsException If a vertex does not exist; nothing is added.
     */
    public void addTriangle(int first, int second, int third)
    {
        check(first);
        check(second);
        check(third);
        final int start = triangleCount * CORNERS;
        if (start == indices.length)
        {
            indices = Arrays.copyOf(indices, start * GROWTH);
        }
        indices[start] = first;
        indices[start + 1] = second;
        indices[start + 2] = third;
        triangleCount++;
    }

    /**
     * Moves a vertex.
     *
     * @param vertex The index of the vertex.
     * @param x The horizontal place in pixels (finite).
     * @param y The vertical place in pixels (finite).
     * @throws IllegalArgumentException If a value is not finite; nothing is changed.
     * @throws IndexOutOfBoundsException If the vertex does not exist.
     */
    public void setPosition(int vertex, double x, double y)
    {
        check(vertex);
        Checks.finite(x, y, NAME_PLACE);
        placesX[vertex] = (float) x;
        placesY[vertex] = (float) y;
    }

    /**
     * Changes the point of the picture a vertex shows.
     *
     * @param vertex The index of the vertex.
     * @param u The horizontal point of the picture in texels (finite).
     * @param v The vertical point of the picture in texels (finite).
     * @throws IllegalArgumentException If a value is not finite; nothing is changed.
     * @throws IndexOutOfBoundsException If the vertex does not exist.
     */
    public void setPicture(int vertex, double u, double v)
    {
        check(vertex);
        Checks.finite(u, v, NAME_PICTURE);
        picturesX[vertex] = (float) u;
        picturesY[vertex] = (float) v;
    }

    /**
     * Changes the color of a vertex.
     *
     * @param vertex The index of the vertex.
     * @param argb The color multiplied with the picture, packed {@code 0xAARRGGBB}, {@link CommandBuffer#NO_TINT} for
     *            none.
     * @throws IndexOutOfBoundsException If the vertex does not exist.
     */
    public void setColor(int vertex, int argb)
    {
        check(vertex);
        colors[vertex] = argb;
    }

    /**
     * Returns the number of vertices.
     *
     * @return The number of vertices.
     */
    public int getVertexCount()
    {
        return vertexCount;
    }

    /**
     * Returns the horizontal place of a vertex.
     *
     * @param vertex The index of the vertex.
     * @return The place in pixels from the left edge of the source rectangle.
     * @throws IndexOutOfBoundsException If the vertex does not exist.
     */
    public float getX(int vertex)
    {
        check(vertex);
        return placesX[vertex];
    }

    /**
     * Returns the vertical place of a vertex.
     *
     * @param vertex The index of the vertex.
     * @return The place in pixels from the top edge of the source rectangle.
     * @throws IndexOutOfBoundsException If the vertex does not exist.
     */
    public float getY(int vertex)
    {
        check(vertex);
        return placesY[vertex];
    }

    /**
     * Returns the horizontal point of the picture a vertex shows.
     *
     * @param vertex The index of the vertex.
     * @return The point in texels from the left edge of the source rectangle.
     * @throws IndexOutOfBoundsException If the vertex does not exist.
     */
    public float getU(int vertex)
    {
        check(vertex);
        return picturesX[vertex];
    }

    /**
     * Returns the vertical point of the picture a vertex shows.
     *
     * @param vertex The index of the vertex.
     * @return The point in texels from the top edge of the source rectangle.
     * @throws IndexOutOfBoundsException If the vertex does not exist.
     */
    public float getV(int vertex)
    {
        check(vertex);
        return picturesY[vertex];
    }

    /**
     * Returns the color of a vertex.
     *
     * @param vertex The index of the vertex.
     * @return The color, packed {@code 0xAARRGGBB}.
     * @throws IndexOutOfBoundsException If the vertex does not exist.
     */
    public int getColor(int vertex)
    {
        check(vertex);
        return colors[vertex];
    }

    /**
     * Returns the number of triangles.
     *
     * @return The number of triangles.
     */
    public int getTriangleCount()
    {
        return triangleCount;
    }

    /**
     * Returns a vertex of a triangle.
     *
     * @param triangle The index of the triangle, in the order added.
     * @param corner The corner, {@code 0} to {@code 2}.
     * @return The index of the vertex.
     * @throws IndexOutOfBoundsException If the triangle or the corner does not exist.
     */
    public int getVertex(int triangle, int corner)
    {
        if (triangle < 0 || triangle >= triangleCount || corner < 0 || corner >= CORNERS)
        {
            throw new IndexOutOfBoundsException("Corner " + corner
                                                + " of the triangle "
                                                + triangle
                                                + OUTSIDE
                                                + triangleCount
                                                + ')');
        }
        return indices[triangle * CORNERS + corner];
    }

    /**
     * Checks that a vertex exists.
     *
     * @param vertex The index of the vertex.
     * @throws IndexOutOfBoundsException If it does not exist.
     */
    private void check(int vertex)
    {
        if (vertex < 0 || vertex >= vertexCount)
        {
            throw new IndexOutOfBoundsException("Vertex " + vertex + OUTSIDE + vertexCount + ')');
        }
    }
}
