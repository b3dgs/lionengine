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
package com.b3dgs.lionengine.dynamics;

import com.b3dgs.lionengine.physics.Circle;
import com.b3dgs.lionengine.physics.ConvexShape;

/**
 * A lower bound of the signed distance of two placed shapes, by separating axes (REQ-DYN-003, ADR-0231).
 *
 * <p>
 * The separation along a unit axis from {@code A} toward {@code B} is the least projection of {@code B} on it minus
 * the largest projection of {@code A}: it is at most their distance when they are apart, and minus their overlap along
 * the axis when they overlap. Each method returns the largest separation over the axes it tries and writes that axis
 * into {@link #axisX} and {@link #axisY}: the normals of the edges of the boxes and polygons (outward, their vertices
 * counter-clockwise), the line of the centers of two circles, and for a circle and a hull the line from the center to
 * the nearest vertex. Exact for two circles; for a circle and a hull and for two hulls, exact when the nearest features
 * are an edge and a vertex, a lower bound otherwise. Allocates nothing; not thread-safe.
 * </p>
 */
final class Separation
{
    /** Axis of the last separation, horizontal component, unit, from {@code A} toward {@code B}. */
    double axisX;
    /** Axis of the last separation, vertical component. */
    double axisY;

    /**
     * Creates the separation.
     */
    Separation()
    {
        super();
    }

    /**
     * Returns the separation of two circles: the distance of their centers minus their radii.
     *
     * @param a The circle {@code A}.
     * @param b The circle {@code B}.
     * @return The separation, in meters.
     */
    double circles(Circle a, Circle b)
    {
        final double dx = b.getX() - a.getX();
        final double dy = b.getY() - a.getY();
        final double length = Math.sqrt(dx * dx + dy * dy);
        axisX = length > 0.0 ? dx / length : 0.0;
        axisY = length > 0.0 ? dy / length : 1.0;
        return length - a.getRadius() - b.getRadius();
    }

    /**
     * Returns the separation of a circle and a box or a polygon.
     *
     * @param a The circle {@code A}.
     * @param b The hull {@code B}.
     * @return The largest separation over the edge normals of {@code B} and the line from the center of {@code A} to
     *         the nearest vertex of {@code B}, in meters.
     */
    double circleShape(Circle a, ConvexShape b)
    {
        final double x = a.getX();
        final double y = a.getY();
        final int n = b.getVertexCount();
        double best = Double.NEGATIVE_INFINITY;
        int nearest = 0;
        double nearestDistance = Double.POSITIVE_INFINITY;
        for (int i = 0; i < n; i++)
        {
            final int j = (i + 1) % n;
            final double edgeX = b.getVertexX(j) - b.getVertexX(i);
            final double edgeY = b.getVertexY(j) - b.getVertexY(i);
            final double length = Math.sqrt(edgeX * edgeX + edgeY * edgeY);
            final double nx = edgeY / length;
            final double ny = -edgeX / length;
            final double separation = (x - b.getVertexX(i)) * nx + (y - b.getVertexY(i)) * ny - a.getRadius();
            if (separation > best)
            {
                best = separation;
                axisX = -nx;
                axisY = -ny;
            }
            final double dx = b.getVertexX(i) - x;
            final double dy = b.getVertexY(i) - y;
            final double distance = dx * dx + dy * dy;
            if (distance < nearestDistance)
            {
                nearestDistance = distance;
                nearest = i;
            }
        }
        return vertexAxis(a, b, nearest, best);
    }

    /**
     * Returns the separation of a box or a polygon and a circle.
     *
     * @param a The hull {@code A}.
     * @param b The circle {@code B}.
     * @return The separation, in meters, as {@link #circleShape(Circle, ConvexShape)} with the axis reversed.
     */
    double shapeCircle(ConvexShape a, Circle b)
    {
        final double separation = circleShape(b, a);
        axisX = -axisX;
        axisY = -axisY;
        return separation;
    }

    /**
     * Returns the separation of two boxes or polygons.
     *
     * @param a The hull {@code A}.
     * @param b The hull {@code B}.
     * @return The largest separation over the edge normals of both, in meters.
     */
    double shapes(ConvexShape a, ConvexShape b)
    {
        final double best = edges(a, b, 1.0, Double.NEGATIVE_INFINITY);
        return edges(b, a, -1.0, best);
    }

    /**
     * Keeps the separation along the line from the center of a circle to a vertex of a hull when it is larger.
     *
     * @param a The circle {@code A}.
     * @param b The hull {@code B}.
     * @param vertex The vertex of {@code B}.
     * @param best The largest separation so far, its axis written.
     * @return The largest separation.
     */
    private double vertexAxis(Circle a, ConvexShape b, int vertex, double best)
    {
        final double dx = b.getVertexX(vertex) - a.getX();
        final double dy = b.getVertexY(vertex) - a.getY();
        final double length = Math.sqrt(dx * dx + dy * dy);
        double result = best;
        if (length > 0.0)
        {
            final double ux = dx / length;
            final double uy = dy / length;
            double low = Double.POSITIVE_INFINITY;
            for (int j = 0; j < b.getVertexCount(); j++)
            {
                low = Math.min(low, b.getVertexX(j) * ux + b.getVertexY(j) * uy);
            }
            final double separation = low - (a.getX() * ux + a.getY() * uy) - a.getRadius();
            if (separation > best)
            {
                result = separation;
                axisX = ux;
                axisY = uy;
            }
        }
        return result;
    }

    /**
     * Keeps the largest separation along the edge normals of a hull: for each edge, the least distance of the
     * vertices of the other hull in front of it.
     *
     * @param reference The hull whose edges give the axes.
     * @param other The other hull.
     * @param sign {@code 1} when the reference is {@code A}, {@code -1} when it is {@code B}: the factor of the normal
     *            giving the axis from {@code A} toward {@code B}.
     * @param best The largest separation so far, its axis written.
     * @return The largest separation.
     */
    private double edges(ConvexShape reference, ConvexShape other, double sign, double best)
    {
        double result = best;
        final int n = reference.getVertexCount();
        for (int i = 0; i < n; i++)
        {
            final int j = (i + 1) % n;
            final double edgeX = reference.getVertexX(j) - reference.getVertexX(i);
            final double edgeY = reference.getVertexY(j) - reference.getVertexY(i);
            final double length = Math.sqrt(edgeX * edgeX + edgeY * edgeY);
            final double nx = edgeY / length;
            final double ny = -edgeX / length;
            double low = Double.POSITIVE_INFINITY;
            for (int k = 0; k < other.getVertexCount(); k++)
            {
                final double dx = other.getVertexX(k) - reference.getVertexX(i);
                final double dy = other.getVertexY(k) - reference.getVertexY(i);
                low = Math.min(low, dx * nx + dy * ny);
            }
            if (low > result)
            {
                result = low;
                axisX = sign * nx;
                axisY = sign * ny;
            }
        }
        return result;
    }
}
