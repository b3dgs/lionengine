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

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Checks;

/**
 * Cuts an outline into convex polygons (REQ-PHYS-004, ADR-0590).
 *
 * <p>
 * The straight vertices are left out, the outline is cut into triangles ear by ear, always taking the ear whose
 * smallest angle is the widest, the first one on a tie, then two parts that share an edge are joined while the result
 * is strictly convex and has at most {@link ConvexPolygon#MAX_VERTICES} vertices. Every choice follows the order of the
 * vertices, so the same outline always gives the same parts. The work grows with the cube of the vertices, done when a
 * shape is made and never in a step.
 * </p>
 */
final class OutlineCutter
{
    /** No index found. */
    private static final int NONE = -1;
    /** The sine of the turn under which a vertex is on the line of its neighbours. */
    private static final double STRAIGHT = 1.0E-9;

    /**
     * Cuts an outline.
     *
     * @param coordinates The vertices, {@code x0, y0, x1, y1, ...}, counter-clockwise.
     * @return The coordinates of the convex parts, each strictly convex and counter-clockwise, at least one.
     * @throws IllegalArgumentException If the outline is refused by {@link CompoundShape#addOutline(double[])}.
     */
    static List<double[]> cut(double[] coordinates)
    {
        check(coordinates);
        checkCrossings(coordinates);
        final List<Integer> ring = new ArrayList<>();
        for (int i = 0; i < coordinates.length / 2; i++)
        {
            ring.add(Integer.valueOf(i));
        }
        removeStraight(coordinates, ring);
        if (area(coordinates, ring) <= 0.0)
        {
            throw new IllegalArgumentException("Outline is clockwise or without area");
        }
        final List<List<Integer>> parts = triangulate(coordinates, ring);
        join(coordinates, parts);
        final List<double[]> result = new ArrayList<>(parts.size());
        for (final List<Integer> part : parts)
        {
            result.add(toCoordinates(coordinates, part));
        }
        return result;
    }

    /**
     * Checks the number and the values of the coordinates.
     *
     * @param coordinates The coordinates.
     * @throws IllegalArgumentException If they are {@code null}, odd in number, fewer than six or not finite.
     */
    private static void check(double[] coordinates)
    {
        Checks.notNull(coordinates, "Outline coordinates");
        final int length = coordinates.length;
        if (length % 2 != 0 || length < ConvexPolygon.MIN_VERTICES * 2)
        {
            throw new IllegalArgumentException("Outline needs 3 vertices or more as x, y pairs: " + length + " values");
        }
        for (int i = 0; i < length; i++)
        {
            if (!Double.isFinite(coordinates[i]))
            {
                throw new IllegalArgumentException("Outline coordinate " + i + " is not finite: " + coordinates[i]);
            }
        }
    }

    /**
     * Checks that no edge meets another one it does not follow, and that no edge turns back over the one before.
     *
     * @param c The coordinates.
     * @throws IllegalArgumentException If the outline crosses or touches itself.
     */
    private static void checkCrossings(double[] c)
    {
        final int count = c.length / 2;
        for (int i = 0; i < count; i++)
        {
            for (int j = i + 1; j < count; j++)
            {
                if (isRefused(c, i, j, count))
                {
                    throw new IllegalArgumentException("Outline crosses or touches itself at edges " + i + " and " + j);
                }
            }
        }
    }

    /**
     * Tells whether two edges cannot be in the same outline.
     *
     * @param c The coordinates.
     * @param i The start of the first edge.
     * @param j The start of the second edge, greater.
     * @param count The number of vertices.
     * @return {@code true} if they meet without following each other, or if one goes back over the other.
     */
    private static boolean isRefused(double[] c, int i, int j, int count)
    {
        final int end = (j + 1) % count;
        final boolean refused;
        if (j == i + 1)
        {
            refused = isFolded(c, i, j, end);
        }
        else if (end == i)
        {
            refused = isFolded(c, j, i, i + 1);
        }
        else
        {
            refused = isMet(c, i, i + 1, j, end);
        }
        return refused;
    }

    /**
     * Tells whether an edge has no length or goes back over the one before it.
     *
     * @param c The coordinates.
     * @param a The start of the first edge.
     * @param b The end of the first edge, start of the second one.
     * @param d The end of the second edge.
     * @return {@code true} if the two edges overlap or one has no length.
     */
    private static boolean isFolded(double[] c, int a, int b, int d)
    {
        final double firstX = c[b * 2] - c[a * 2];
        final double firstY = c[b * 2 + 1] - c[a * 2 + 1];
        final double secondX = c[d * 2] - c[b * 2];
        final double secondY = c[d * 2 + 1] - c[b * 2 + 1];
        final double along = firstX * secondX + firstY * secondY;
        return isStraight(c, a, b, d) && along <= 0.0;
    }

    /**
     * Tells whether two edges without common vertex meet.
     *
     * @param c The coordinates.
     * @param a The start of the first edge.
     * @param b The end of the first edge.
     * @param d The start of the second edge.
     * @param e The end of the second edge.
     * @return {@code true} if they cross or touch.
     */
    private static boolean isMet(double[] c, int a, int b, int d, int e)
    {
        final double sideD = Math.signum(cross(c, a, b, d));
        final double sideE = Math.signum(cross(c, a, b, e));
        final double sideA = Math.signum(cross(c, d, e, a));
        final double sideB = Math.signum(cross(c, d, e, b));
        final boolean apart = sideD * sideE > 0.0 || sideA * sideB > 0.0;
        return !apart && isNear(c, 0, a, b, d, e) && isNear(c, 1, a, b, d, e);
    }

    /**
     * Tells whether the extents of two edges along an axis meet.
     *
     * @param c The coordinates.
     * @param axis {@code 0} for X, {@code 1} for Y.
     * @param a The start of the first edge.
     * @param b The end of the first edge.
     * @param d The start of the second edge.
     * @param e The end of the second edge.
     * @return {@code true} if the extents overlap or touch.
     */
    private static boolean isNear(double[] c, int axis, int a, int b, int d, int e)
    {
        final double firstA = c[a * 2 + axis];
        final double firstB = c[b * 2 + axis];
        final double secondD = c[d * 2 + axis];
        final double secondE = c[e * 2 + axis];
        return Math.max(firstA, firstB) >= Math.min(secondD, secondE)
               && Math.max(secondD, secondE) >= Math.min(firstA, firstB);
    }

    /**
     * Leaves out the vertices on the straight line between their neighbours.
     *
     * @param c The coordinates.
     * @param ring The vertex indices of the outline.
     */
    private static void removeStraight(double[] c, List<Integer> ring)
    {
        int i = 0;
        while (i < ring.size() && ring.size() >= ConvexPolygon.MIN_VERTICES)
        {
            if (isStraight(c, at(ring, i - 1), at(ring, i), at(ring, i + 1)))
            {
                ring.remove(i);
            }
            else
            {
                i++;
            }
        }
    }

    /**
     * Cuts an outline into triangles.
     *
     * @param c The coordinates.
     * @param ring The vertex indices of the outline, without straight vertex; emptied.
     * @return The triangles, as vertex indices.
     * @throws IllegalArgumentException If the outline has no ear left.
     */
    private static List<List<Integer>> triangulate(double[] c, List<Integer> ring)
    {
        final List<List<Integer>> parts = new ArrayList<>();
        while (ring.size() >= ConvexPolygon.MIN_VERTICES)
        {
            final int ear = findEar(c, ring);
            if (ear == NONE)
            {
                throw new IllegalArgumentException("Outline is too thin to be cut into parts");
            }
            final List<Integer> triangle = new ArrayList<>();
            triangle.add(ring.get(Math.floorMod(ear - 1, ring.size())));
            triangle.add(ring.get(ear));
            triangle.add(ring.get((ear + 1) % ring.size()));
            parts.add(triangle);
            ring.remove(ear);
        }
        return parts;
    }

    /**
     * Finds the ear whose smallest angle is the widest.
     *
     * @param c The coordinates.
     * @param ring The vertex indices left.
     * @return The place of the ear in the ring, {@link #NONE} if there is none.
     */
    private static int findEar(double[] c, List<Integer> ring)
    {
        double best = 0.0;
        int found = NONE;
        for (int i = 0; i < ring.size(); i++)
        {
            final int a = at(ring, i - 1);
            final int b = at(ring, i);
            final int d = at(ring, i + 1);
            final double width = getWidth(c, a, b, d);
            if (width > best && isFree(c, ring, a, b, d))
            {
                best = width;
                found = i;
            }
        }
        return found;
    }

    /**
     * Measures how far a triangle is from a line.
     *
     * @param c The coordinates.
     * @param a The first vertex.
     * @param b The second vertex.
     * @param d The third vertex.
     * @return Twice the area over the square of the longest side; {@code 0} or less for a triangle that is no part.
     */
    private static double getWidth(double[] c, int a, int b, int d)
    {
        final double longest = Math.max(squared(c, a, b), Math.max(squared(c, b, d), squared(c, d, a)));
        final double width = cross(c, a, b, d) / longest;
        return width > STRAIGHT ? width : 0.0;
    }

    /**
     * Tells whether a triangle holds no other vertex of the ring, its sides included.
     *
     * @param c The coordinates.
     * @param ring The vertex indices left.
     * @param a The first vertex.
     * @param b The second vertex.
     * @param d The third vertex.
     * @return {@code true} if every other vertex is outside.
     */
    private static boolean isFree(double[] c, List<Integer> ring, int a, int b, int d)
    {
        for (final Integer vertex : ring)
        {
            final int v = vertex.intValue();
            final boolean corner = v == a || v == b || v == d;
            if (!corner && cross(c, a, b, v) >= 0.0 && cross(c, b, d, v) >= 0.0 && cross(c, d, a, v) >= 0.0)
            {
                return false;
            }
        }
        return true;
    }

    /**
     * Joins the parts that share an edge while the result is a convex polygon.
     *
     * @param c The coordinates.
     * @param parts The parts, changed.
     */
    private static void join(double[] c, List<List<Integer>> parts)
    {
        int i = 0;
        while (i < parts.size())
        {
            final int other = findJoined(c, parts, i);
            if (other == NONE)
            {
                i++;
            }
            else
            {
                parts.set(i, merge(parts.get(i), parts.get(other)));
                parts.remove(other);
            }
        }
    }

    /**
     * Finds the first later part a part can be joined with.
     *
     * @param c The coordinates.
     * @param parts The parts.
     * @param index The part index.
     * @return The index of the other part, {@link #NONE} if there is none.
     */
    private static int findJoined(double[] c, List<List<Integer>> parts, int index)
    {
        int found = NONE;
        for (int j = index + 1; j < parts.size() && found == NONE; j++)
        {
            final List<Integer> merged = merge(parts.get(index), parts.get(j));
            if (!merged.isEmpty() && merged.size() <= ConvexPolygon.MAX_VERTICES && isConvex(c, merged))
            {
                found = j;
            }
        }
        return found;
    }

    /**
     * Joins two parts along their common edge.
     *
     * @param first The first part.
     * @param second The second part.
     * @return The vertices of both, empty when they share no edge.
     */
    private static List<Integer> merge(List<Integer> first, List<Integer> second)
    {
        final List<Integer> merged = new ArrayList<>();
        for (int i = 0; i < first.size() && merged.isEmpty(); i++)
        {
            final int start = at(first, i);
            final int end = at(first, i + 1);
            final int back = second.indexOf(Integer.valueOf(end));
            if (back != NONE && at(second, back + 1) == start)
            {
                for (int k = 1; k <= first.size(); k++)
                {
                    merged.add(Integer.valueOf(at(first, i + k)));
                }
                for (int k = 2; k < second.size(); k++)
                {
                    merged.add(Integer.valueOf(at(second, back + k)));
                }
            }
        }
        return merged;
    }

    /**
     * Tells whether a part is strictly convex.
     *
     * @param c The coordinates.
     * @param part The vertex indices.
     * @return {@code true} if every vertex turns left.
     */
    private static boolean isConvex(double[] c, List<Integer> part)
    {
        boolean convex = true;
        for (int i = 0; i < part.size() && convex; i++)
        {
            final int a = at(part, i - 1);
            final int b = at(part, i);
            final int d = at(part, i + 1);
            convex = !isStraight(c, a, b, d) && cross(c, a, b, d) > 0.0;
        }
        return convex;
    }

    /**
     * Tells whether three vertices are on one line, or two of them at one place.
     *
     * @param c The coordinates.
     * @param a The first vertex.
     * @param b The second vertex.
     * @param d The third vertex.
     * @return {@code true} if the sine of the turn at the second one is nearly {@code 0}.
     */
    private static boolean isStraight(double[] c, int a, int b, int d)
    {
        final double lengths = Math.sqrt(squared(c, a, b) * squared(c, b, d));
        return Math.abs(cross(c, a, b, d)) <= STRAIGHT * lengths;
    }

    /**
     * Returns twice the signed area of a part.
     *
     * @param c The coordinates.
     * @param part The vertex indices.
     * @return Twice the area, positive counter-clockwise.
     */
    private static double area(double[] c, List<Integer> part)
    {
        double area = 0.0;
        for (int i = 1; i < part.size() - 1; i++)
        {
            area += cross(c, at(part, 0), at(part, i), at(part, i + 1));
        }
        return area;
    }

    /**
     * Returns the vertices of a part.
     *
     * @param c The coordinates.
     * @param part The vertex indices.
     * @return The coordinates of the part.
     */
    private static double[] toCoordinates(double[] c, List<Integer> part)
    {
        final double[] coordinates = new double[part.size() * 2];
        for (int i = 0; i < part.size(); i++)
        {
            coordinates[i * 2] = c[at(part, i) * 2];
            coordinates[i * 2 + 1] = c[at(part, i) * 2 + 1];
        }
        return coordinates;
    }

    /**
     * Returns a vertex of a closed list.
     *
     * @param ring The vertex indices.
     * @param place The place, from {@code -1}, past the end going back to the start.
     * @return The vertex index.
     */
    private static int at(List<Integer> ring, int place)
    {
        return ring.get(Math.floorMod(place, ring.size())).intValue();
    }

    /**
     * Returns the squared distance of two vertices.
     *
     * @param c The coordinates.
     * @param a The first vertex.
     * @param b The second vertex.
     * @return The squared distance.
     */
    private static double squared(double[] c, int a, int b)
    {
        final double dx = c[b * 2] - c[a * 2];
        final double dy = c[b * 2 + 1] - c[a * 2 + 1];
        return dx * dx + dy * dy;
    }

    /**
     * Returns the cross product of the edges of three vertices.
     *
     * @param c The coordinates.
     * @param a The first vertex.
     * @param b The second vertex.
     * @param d The third vertex.
     * @return Twice the area of their triangle, positive counter-clockwise.
     */
    private static double cross(double[] c, int a, int b, int d)
    {
        return (c[b * 2] - c[a * 2]) * (c[d * 2 + 1] - c[a * 2 + 1])
               - (c[b * 2 + 1] - c[a * 2 + 1]) * (c[d * 2] - c[a * 2]);
    }

    /**
     * Private constructor.
     */
    private OutlineCutter()
    {
        throw new UnsupportedOperationException();
    }
}
