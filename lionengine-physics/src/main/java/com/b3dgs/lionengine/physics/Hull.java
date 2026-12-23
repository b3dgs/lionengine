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

package com.b3dgs.lionengine.physics;

import com.b3dgs.lionengine.Angles;

/**
 * The vertices and edge normals of a convex shape, in its own coordinates and placed in the world (REQ-PHYS-003,
 * ADR-0221, ADR-0224).
 *
 * <p>
 * Shared by {@link OrientedBox} and {@link ConvexPolygon} so that one separating-axis and clipping code serves every
 * pair of them ({@link HullCollider}). The vertices are in counter-clockwise order, X right and Y up; edge {@code i}
 * goes from vertex {@code i} to vertex {@code i + 1} (the last one to the first), and its normal is the unit vector out
 * of the shape, perpendicular to it. The local values are set once by the owner, already checked; {@link #place(double,
 * double, double)} writes the world values and the bounding box, by the sine and cosine of {@link Angles}, the same on
 * every platform (ADR-0476). Allocates nothing after its creation.
 * </p>
 */
final class Hull
{
    /** Most vertices of a hull. */
    static final int MAX_VERTICES = 8;

    /** World vertex horizontal coordinates, in meters. */
    final double[] x = new double[MAX_VERTICES];
    /** World vertex vertical coordinates, in meters. */
    final double[] y = new double[MAX_VERTICES];
    /** World edge normal horizontal components. */
    final double[] normalX = new double[MAX_VERTICES];
    /** World edge normal vertical components. */
    final double[] normalY = new double[MAX_VERTICES];

    /** Local vertex horizontal coordinates, in meters. */
    private final double[] localX = new double[MAX_VERTICES];
    /** Local vertex vertical coordinates, in meters. */
    private final double[] localY = new double[MAX_VERTICES];
    /** Local edge normal horizontal components. */
    private final double[] localNormalX = new double[MAX_VERTICES];
    /** Local edge normal vertical components. */
    private final double[] localNormalY = new double[MAX_VERTICES];
    /** Vertex count. */
    private int count;
    /** Bounding box left, in meters. */
    private double minX;
    /** Bounding box right, in meters. */
    private double maxX;
    /** Bounding box bottom, in meters. */
    private double minY;
    /** Bounding box top, in meters. */
    private double maxY;

    /**
     * Creates an empty hull.
     */
    Hull()
    {
        super();
    }

    /**
     * Sets the local vertices, already checked as a strictly convex counter-clockwise polygon, and their normals.
     *
     * @param coordinates The coordinates, {@code x0, y0, x1, y1, ...}, in meters.
     * @param vertices The vertex count, from {@code 3} to {@link #MAX_VERTICES}.
     */
    void setLocal(double[] coordinates, int vertices)
    {
        count = vertices;
        for (int i = 0; i < vertices; i++)
        {
            localX[i] = coordinates[i * 2];
            localY[i] = coordinates[i * 2 + 1];
        }
        computeNormals();
    }

    /**
     * Sets the local vertices of a box centered on the origin, from its bottom-left corner counter-clockwise.
     *
     * @param halfWidth The half width, in meters, positive.
     * @param halfHeight The half height, in meters, positive.
     */
    void setBox(double halfWidth, double halfHeight)
    {
        count = OrientedBox.VERTICES;
        localX[0] = -halfWidth;
        localY[0] = -halfHeight;
        localX[1] = halfWidth;
        localY[1] = -halfHeight;
        localX[2] = halfWidth;
        localY[2] = halfHeight;
        localX[OrientedBox.VERTICES - 1] = -halfWidth;
        localY[OrientedBox.VERTICES - 1] = halfHeight;
        computeNormals();
    }

    /**
     * Copies another hull, local and world values.
     *
     * @param other The hull copied.
     */
    void set(Hull other)
    {
        count = other.count;
        System.arraycopy(other.localX, 0, localX, 0, count);
        System.arraycopy(other.localY, 0, localY, 0, count);
        System.arraycopy(other.localNormalX, 0, localNormalX, 0, count);
        System.arraycopy(other.localNormalY, 0, localNormalY, 0, count);
        System.arraycopy(other.x, 0, x, 0, count);
        System.arraycopy(other.y, 0, y, 0, count);
        System.arraycopy(other.normalX, 0, normalX, 0, count);
        System.arraycopy(other.normalY, 0, normalY, 0, count);
        minX = other.minX;
        maxX = other.maxX;
        minY = other.minY;
        maxY = other.maxY;
    }

    /**
     * Places the hull in the world: rotates its local values, then translates the vertices.
     *
     * @param px The world position of the local origin, horizontal, in meters.
     * @param py The world position of the local origin, vertical, in meters.
     * @param angle The angle, in degrees, counter-clockwise from {@code +X}.
     */
    void place(double px, double py, double angle)
    {
        final double cos = Angles.cos(angle);
        final double sin = Angles.sin(angle);
        minX = Double.POSITIVE_INFINITY;
        maxX = Double.NEGATIVE_INFINITY;
        minY = Double.POSITIVE_INFINITY;
        maxY = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < count; i++)
        {
            final double vx = px + cos * localX[i] - sin * localY[i];
            final double vy = py + sin * localX[i] + cos * localY[i];
            x[i] = vx;
            y[i] = vy;
            normalX[i] = cos * localNormalX[i] - sin * localNormalY[i];
            normalY[i] = sin * localNormalX[i] + cos * localNormalY[i];
            minX = Math.min(minX, vx);
            maxX = Math.max(maxX, vx);
            minY = Math.min(minY, vy);
            maxY = Math.max(maxY, vy);
        }
    }

    /**
     * Returns the vertex count.
     *
     * @return The vertex count.
     */
    int getCount()
    {
        return count;
    }

    /**
     * Returns the world horizontal coordinate of a vertex.
     *
     * @param index The vertex index.
     * @return The vertex X, in meters.
     * @throws IllegalArgumentException If the index is outside {@code [0, getCount())}.
     */
    double getVertexX(int index)
    {
        checkVertex(index);
        return x[index];
    }

    /**
     * Returns the world vertical coordinate of a vertex.
     *
     * @param index The vertex index.
     * @return The vertex Y, in meters.
     * @throws IllegalArgumentException If the index is outside {@code [0, getCount())}.
     */
    double getVertexY(int index)
    {
        checkVertex(index);
        return y[index];
    }

    /**
     * Returns the bounding box left.
     *
     * @return The smallest world vertex X, in meters.
     */
    double getMinX()
    {
        return minX;
    }

    /**
     * Returns the bounding box right.
     *
     * @return The largest world vertex X, in meters.
     */
    double getMaxX()
    {
        return maxX;
    }

    /**
     * Returns the bounding box bottom.
     *
     * @return The smallest world vertex Y, in meters.
     */
    double getMinY()
    {
        return minY;
    }

    /**
     * Returns the bounding box top.
     *
     * @return The largest world vertex Y, in meters.
     */
    double getMaxY()
    {
        return maxY;
    }

    /**
     * Checks a vertex index.
     *
     * @param index The index.
     * @throws IllegalArgumentException If the index is outside {@code [0, getCount())}.
     */
    private void checkVertex(int index)
    {
        if (index < 0 || index >= count)
        {
            throw new IllegalArgumentException("Vertex outside [0, " + count + "): " + index);
        }
    }

    /**
     * Computes the local edge normals from the local vertices.
     */
    private void computeNormals()
    {
        for (int i = 0; i < count; i++)
        {
            final int next = i + 1 < count ? i + 1 : 0;
            final double ex = localX[next] - localX[i];
            final double ey = localY[next] - localY[i];
            final double length = Math.sqrt(ex * ex + ey * ey);
            localNormalX[i] = ey / length;
            localNormalY[i] = -ex / length;
        }
    }
}
