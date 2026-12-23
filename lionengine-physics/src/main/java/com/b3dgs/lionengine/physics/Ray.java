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

/**
 * Ray tests against boxes, circles and convex shapes, and sweeps of boxes and circles (REQ-PHYS-002, ADR-0210,
 * ADR-0476).
 *
 * <p>
 * A <em>ray</em> starts at an origin {@code (x, y)} and goes along a displacement {@code (dx, dy)}: it covers the
 * points {@code (x + t * dx, y + t * dy)} for {@code t} from {@code 0} to {@code 1}, in meters. A <em>sweep</em> moves
 * a box or a circle along a displacement, from its current place, against a still box or circle: two shapes that both
 * move are swept with the displacement of the first minus that of the second. A test that meets the shape within the
 * displacement returns {@code true} and writes the first contact into a {@link RayHit}: its fraction {@code t}, the
 * point (the contact point of a ray, the center of the moving shape at the contact of a sweep) and the unit normal of
 * the still shape there, out of it and toward the ray or the moving shape. A test that meets nothing returns {@code
 * false} and leaves the hit unchanged.
 * </p>
 *
 * <p>
 * The rules follow the strict overlap of {@link Box} and {@link Circle}:
 * </p>
 * <ul>
 * <li>an origin or a moving shape already overlapping the shape meets it at {@code t = 0}, at its start, with a normal
 * of {@code (0, 0)};</li>
 * <li>a ray or a shape that only grazes the shape (along an edge, through a corner, tangent to a circle) does not meet
 * it; one that touches it and moves into it meets it at {@code t = 0} with the normal of the side touched;</li>
 * <li>a ray of zero displacement meets only a shape that strictly contains its origin, a circle of radius {@code 0}
 * nothing but a shape that strictly contains its center;</li>
 * <li>on a box, a contact on both axes at the same fraction (a corner) has the vertical normal, as the tile push-out
 * lands an object on the corner of a wall (ADR-0083); on a convex shape, a contact on two edges at the same fraction
 * has the more vertical of their normals, so a box and an {@link OrientedBox} of angle {@code 0} give the same
 * hit;</li>
 * <li>a box swept against a box compares the bounds of {@link Box#getMinX()} to {@link Box#getMaxY()}, the values of
 * {@link Box#overlaps(Box)}: a box resting on another one and moving along it meets nothing, moving into it meets it
 * at {@code 0};</li>
 * <li>a circle against a box is the center against the box grown by the radius with rounded corners; a circle against
 * a circle is the center against a circle of the summed radii.</li>
 * </ul>
 *
 * <p>
 * Exact {@code double} arithmetic, the same on every platform; no allocation. Stateless: callable from any thread with
 * shapes and hits that thread owns.
 * </p>
 *
 * @since 11.0.0
 */
public final class Ray
{
    /** No contact. */
    private static final double NONE = Double.POSITIVE_INFINITY;
    /** Message of a {@code null} argument. */
    private static final String NULL_ARGUMENT = "Shape or hit is null";
    /** Separator of two values in a message. */
    private static final String SEPARATOR = ", ";

    /**
     * Tests a ray against a box.
     *
     * @param x The origin horizontal coordinate, in meters, finite.
     * @param y The origin vertical coordinate, in meters, finite.
     * @param dx The displacement horizontal component, in meters, finite.
     * @param dy The displacement vertical component, in meters, finite.
     * @param box The box, not kept.
     * @param hit The hit receiving the first contact, unchanged if none.
     * @return {@code true} if the ray meets the box within its displacement.
     * @throws IllegalArgumentException If a value is not finite or the box or the hit is {@code null}.
     */
    public static boolean box(double x, double y, double dx, double dy, Box box, RayHit hit)
    {
        checkRay(x, y, dx, dy);
        check(box, hit);
        final double minX = box.getMinX();
        final double maxX = box.getMaxX();
        final double minY = box.getMinY();
        final double maxY = box.getMaxY();
        final double enterX = enter(x, x, dx, minX, maxX);
        final double enterY = enter(y, y, dy, minY, maxY);
        final double t = fraction(enterX, exit(x, x, dx, minX, maxX), enterY, exit(y, y, dy, minY, maxY));
        final boolean inside = Box.overlaps(x, x, minX, maxX) && Box.overlaps(y, y, minY, maxY);
        final boolean met = write(hit, inside, t, x, y, dx, dy);
        if (met)
        {
            writeAxis(hit, inside, enterY >= enterX, dx, dy);
        }
        return met;
    }

    /**
     * Tests a ray against a circle.
     *
     * @param x The origin horizontal coordinate, in meters, finite.
     * @param y The origin vertical coordinate, in meters, finite.
     * @param dx The displacement horizontal component, in meters, finite.
     * @param dy The displacement vertical component, in meters, finite.
     * @param circle The circle, not kept.
     * @param hit The hit receiving the first contact, unchanged if none.
     * @return {@code true} if the ray meets the circle within its displacement.
     * @throws IllegalArgumentException If a value is not finite or the circle or the hit is {@code null}.
     */
    public static boolean circle(double x, double y, double dx, double dy, Circle circle, RayHit hit)
    {
        checkRay(x, y, dx, dy);
        check(circle, hit);
        return circles(x, y, dx, dy, circle, 0.0, hit);
    }

    /**
     * Tests a ray against an oriented box or a convex polygon, at its pose.
     *
     * @param x The origin horizontal coordinate, in meters, finite.
     * @param y The origin vertical coordinate, in meters, finite.
     * @param dx The displacement horizontal component, in meters, finite.
     * @param dy The displacement vertical component, in meters, finite.
     * @param shape The shape, not kept.
     * @param hit The hit receiving the first contact, its normal that of the edge met, unchanged if none.
     * @return {@code true} if the ray meets the shape within its displacement.
     * @throws IllegalArgumentException If a value is not finite or the shape or the hit is {@code null}.
     * @since 11.0.0
     */
    public static boolean shape(double x, double y, double dx, double dy, ConvexShape shape, RayHit hit)
    {
        checkRay(x, y, dx, dy);
        check(shape, hit);
        final Hull hull = shape.getHull();
        final int count = hull.getCount();
        double enter = Double.NEGATIVE_INFINITY;
        double exit = Double.POSITIVE_INFINITY;
        boolean inside = true;
        int edge = 0;
        for (int i = 0; i < count; i++)
        {
            final double depth = hull.normalX[i] * (hull.x[i] - x) + hull.normalY[i] * (hull.y[i] - y);
            final double speed = hull.normalX[i] * dx + hull.normalY[i] * dy;
            inside = inside && depth > 0.0;
            if (speed > 0.0)
            {
                exit = Math.min(exit, depth / speed);
            }
            else
            {
                final double t = enterEdge(depth, speed);
                if (isLater(t, enter, hull, i, edge))
                {
                    enter = t;
                    edge = i;
                }
            }
        }
        final boolean crossed = enter >= 0.0 && enter < exit;
        final boolean met = write(hit, inside, crossed ? enter : NONE, x, y, dx, dy);
        if (met && !inside)
        {
            // The addition makes a negative zero of the turned normal a zero.
            final double normalX = hull.normalX[edge] + 0.0;
            final double normalY = hull.normalY[edge] + 0.0;
            hit.set(hit.getFraction(), hit.getX(), hit.getY(), normalX, normalY);
        }
        return met;
    }

    /**
     * Sweeps a box against a box.
     *
     * @param moving The moving box at its start, not kept.
     * @param dx The displacement horizontal component, in meters, finite.
     * @param dy The displacement vertical component, in meters, finite.
     * @param target The still box, not kept.
     * @param hit The hit receiving the first contact (the point is the center of the moving box), unchanged if none.
     * @return {@code true} if the moving box meets the still one within its displacement.
     * @throws IllegalArgumentException If a value is not finite or a shape or the hit is {@code null}.
     */
    public static boolean sweepBox(Box moving, double dx, double dy, Box target, RayHit hit)
    {
        check(moving, hit);
        check(target, hit);
        checkDisplacement(dx, dy);
        final double minX = target.getMinX();
        final double maxX = target.getMaxX();
        final double minY = target.getMinY();
        final double maxY = target.getMaxY();
        final double enterX = enter(moving.getMinX(), moving.getMaxX(), dx, minX, maxX);
        final double enterY = enter(moving.getMinY(), moving.getMaxY(), dy, minY, maxY);
        final double t = fraction(enterX,
                                  exit(moving.getMinX(), moving.getMaxX(), dx, minX, maxX),
                                  enterY,
                                  exit(moving.getMinY(), moving.getMaxY(), dy, minY, maxY));
        final boolean inside = moving.overlaps(target);
        final boolean met = write(hit, inside, t, moving.getX(), moving.getY(), dx, dy);
        if (met)
        {
            writeAxis(hit, inside, enterY >= enterX, dx, dy);
        }
        return met;
    }

    /**
     * Sweeps a box against a circle.
     *
     * @param moving The moving box at its start, not kept.
     * @param dx The displacement horizontal component, in meters, finite.
     * @param dy The displacement vertical component, in meters, finite.
     * @param target The still circle, not kept.
     * @param hit The hit receiving the first contact (the point is the center of the moving box), unchanged if none.
     * @return {@code true} if the moving box meets the circle within its displacement.
     * @throws IllegalArgumentException If a value is not finite or a shape or the hit is {@code null}.
     */
    public static boolean sweepBox(Box moving, double dx, double dy, Circle target, RayHit hit)
    {
        check(moving, hit);
        check(target, hit);
        checkDisplacement(dx, dy);
        final double x = target.getX();
        final double y = target.getY();
        final double radius = target.getRadius();
        final boolean inside = Circle.overlaps(x, y, radius, moving);
        final double t = rounded(x, y, -dx, -dy, moving, radius);
        final boolean met = write(hit, inside, t, moving.getX(), moving.getY(), dx, dy);
        if (met && !inside)
        {
            writeRounded(hit, x - t * dx, y - t * dy, moving, -dx, -dy);
            hit.set(t, hit.getX(), hit.getY(), -hit.getNormalX(), -hit.getNormalY());
        }
        return met;
    }

    /**
     * Sweeps a circle against a box.
     *
     * @param moving The moving circle at its start, not kept.
     * @param dx The displacement horizontal component, in meters, finite.
     * @param dy The displacement vertical component, in meters, finite.
     * @param target The still box, not kept.
     * @param hit The hit receiving the first contact (the point is the center of the moving circle), unchanged if
     *            none.
     * @return {@code true} if the moving circle meets the box within its displacement.
     * @throws IllegalArgumentException If a value is not finite or a shape or the hit is {@code null}.
     */
    public static boolean sweepCircle(Circle moving, double dx, double dy, Box target, RayHit hit)
    {
        check(moving, hit);
        check(target, hit);
        checkDisplacement(dx, dy);
        final double x = moving.getX();
        final double y = moving.getY();
        final boolean inside = moving.overlaps(target);
        final double t = rounded(x, y, dx, dy, target, moving.getRadius());
        final boolean met = write(hit, inside, t, x, y, dx, dy);
        if (met && !inside)
        {
            writeRounded(hit, hit.getX(), hit.getY(), target, dx, dy);
        }
        return met;
    }

    /**
     * Sweeps a circle against a circle.
     *
     * @param moving The moving circle at its start, not kept.
     * @param dx The displacement horizontal component, in meters, finite.
     * @param dy The displacement vertical component, in meters, finite.
     * @param target The still circle, not kept.
     * @param hit The hit receiving the first contact (the point is the center of the moving circle), unchanged if
     *            none.
     * @return {@code true} if the moving circle meets the still one within its displacement.
     * @throws IllegalArgumentException If a value is not finite or a shape or the hit is {@code null}.
     */
    public static boolean sweepCircle(Circle moving, double dx, double dy, Circle target, RayHit hit)
    {
        check(moving, hit);
        check(target, hit);
        checkDisplacement(dx, dy);
        return circles(moving.getX(), moving.getY(), dx, dy, target, moving.getRadius(), hit);
    }

    /**
     * Returns the fraction at which a ray crosses the line of an edge to the side of the shape.
     *
     * @param depth The distance from the origin to the line along the normal, positive on the side of the shape.
     * @param speed The displacement along the normal, negative or zero.
     * @return The fraction, negative infinity for a ray along the edge on the side of the shape, positive infinity for
     *         one along the edge on its other side or on its line.
     */
    private static double enterEdge(double depth, double speed)
    {
        final double t;
        if (speed < 0.0)
        {
            // The addition makes a negative zero, an origin on the line, a zero.
            t = depth / speed + 0.0;
        }
        else
        {
            t = depth > 0.0 ? Double.NEGATIVE_INFINITY : NONE;
        }
        return t;
    }

    /**
     * Tells whether a ray enters an edge after the last one found, or at the same fraction with a more vertical normal.
     *
     * @param t The fraction of the edge.
     * @param last The fraction of the last edge found.
     * @param hull The vertices and normals.
     * @param i The edge.
     * @param edge The last edge found.
     * @return {@code true} if the edge replaces the last one found.
     */
    private static boolean isLater(double t, double last, Hull hull, int i, int edge)
    {
        final int order = Double.compare(t, last);
        return order > 0 || order == 0 && Math.abs(hull.normalY[i]) > Math.abs(hull.normalY[edge]);
    }

    /**
     * Returns the fraction at which an interval moving along an axis starts overlapping another one.
     *
     * @param minA The lower bound of the moving interval at its start.
     * @param maxA The upper bound of the moving interval at its start.
     * @param delta The displacement along the axis.
     * @param minB The lower bound of the still interval.
     * @param maxB The upper bound of the still interval.
     * @return The fraction, negative infinity if they overlap without moving, positive infinity if they never do.
     */
    private static double enter(double minA, double maxA, double delta, double minB, double maxB)
    {
        final double t;
        if (delta > 0.0)
        {
            t = (minB - maxA) / delta;
        }
        else if (delta < 0.0)
        {
            t = (maxB - minA) / delta;
        }
        else
        {
            t = Box.overlaps(minA, maxA, minB, maxB) ? Double.NEGATIVE_INFINITY : NONE;
        }
        return t;
    }

    /**
     * Returns the fraction at which an interval moving along an axis stops overlapping another one.
     *
     * @param minA The lower bound of the moving interval at its start.
     * @param maxA The upper bound of the moving interval at its start.
     * @param delta The displacement along the axis.
     * @param minB The lower bound of the still interval.
     * @param maxB The upper bound of the still interval.
     * @return The fraction, positive infinity if they overlap without moving, negative infinity if they never do.
     */
    private static double exit(double minA, double maxA, double delta, double minB, double maxB)
    {
        final double t;
        if (delta > 0.0)
        {
            t = (maxB - minA) / delta;
        }
        else if (delta < 0.0)
        {
            t = (minB - maxA) / delta;
        }
        else
        {
            t = Box.overlaps(minA, maxA, minB, maxB) ? NONE : Double.NEGATIVE_INFINITY;
        }
        return t;
    }

    /**
     * Returns the fraction of the first contact of two boxes from the fractions of each axis.
     *
     * @param enterX The fraction at which the X intervals start overlapping.
     * @param exitX The fraction at which the X intervals stop overlapping.
     * @param enterY The fraction at which the Y intervals start overlapping.
     * @param exitY The fraction at which the Y intervals stop overlapping.
     * @return The fraction in [0, 1], {@link #NONE} if the boxes do not meet within the displacement.
     */
    private static double fraction(double enterX, double exitX, double enterY, double exitY)
    {
        final double enter = Math.max(enterX, enterY);
        final double exit = Math.min(exitX, exitY);
        final boolean met = enter >= 0.0 && enter < exit && enter <= 1.0;
        return met ? enter : NONE;
    }

    /**
     * Returns the fraction at which a point moving from outside a circle enters it.
     *
     * @param fx The point horizontal offset from the circle center at the start.
     * @param fy The point vertical offset from the circle center at the start.
     * @param dx The displacement horizontal component.
     * @param dy The displacement vertical component.
     * @param radius The circle radius.
     * @return The fraction in [0, 1], {@link #NONE} if the point does not enter it within the displacement or only
     *         grazes it.
     */
    private static double entry(double fx, double fy, double dx, double dy, double radius)
    {
        final double a = dx * dx + dy * dy;
        final double b = fx * dx + fy * dy;
        final double c = fx * fx + fy * fy - radius * radius;
        final double discriminant = b * b - a * c;
        double t = NONE;
        if (b < 0.0 && discriminant > 0.0)
        {
            t = c / (-b + Math.sqrt(discriminant));
        }
        return t <= 1.0 ? Math.max(t, 0.0) : NONE;
    }

    /**
     * Returns the fraction at which a point moving from outside a box grown by a radius with rounded corners enters
     * it.
     *
     * @param x The point horizontal coordinate at the start.
     * @param y The point vertical coordinate at the start.
     * @param dx The displacement horizontal component.
     * @param dy The displacement vertical component.
     * @param box The box.
     * @param radius The radius, positive or zero.
     * @return The fraction in [0, 1], {@link #NONE} if the point does not enter it within the displacement.
     */
    private static double rounded(double x, double y, double dx, double dy, Box box, double radius)
    {
        final double minX = box.getMinX();
        final double maxX = box.getMaxX();
        final double minY = box.getMinY();
        final double maxY = box.getMaxY();
        final double wide = fraction(enter(x, x, dx, minX - radius, maxX + radius),
                                     exit(x, x, dx, minX - radius, maxX + radius),
                                     enter(y, y, dy, minY, maxY),
                                     exit(y, y, dy, minY, maxY));
        final double tall = fraction(enter(x, x, dx, minX, maxX),
                                     exit(x, x, dx, minX, maxX),
                                     enter(y, y, dy, minY - radius, maxY + radius),
                                     exit(y, y, dy, minY - radius, maxY + radius));
        final double bottom = Math.min(entry(x - minX, y - minY, dx, dy, radius),
                                       entry(x - maxX, y - minY, dx, dy, radius));
        final double top = Math.min(entry(x - minX, y - maxY, dx, dy, radius),
                                    entry(x - maxX, y - maxY, dx, dy, radius));
        return Math.min(Math.min(wide, tall), Math.min(bottom, top));
    }

    /**
     * Tests a point or a circle against a circle.
     *
     * @param x The moving center horizontal coordinate at the start.
     * @param y The moving center vertical coordinate at the start.
     * @param dx The displacement horizontal component.
     * @param dy The displacement vertical component.
     * @param target The still circle.
     * @param radius The radius of the moving circle, {@code 0} for a ray.
     * @param hit The hit receiving the first contact, unchanged if none.
     * @return {@code true} if they meet within the displacement.
     */
    private static boolean circles(double x, double y, double dx, double dy, Circle target, double radius, RayHit hit)
    {
        final double fx = x - target.getX();
        final double fy = y - target.getY();
        final double sum = radius + target.getRadius();
        final boolean inside = Circle.overlaps(x, y, radius, target.getX(), target.getY(), target.getRadius());
        final double t = entry(fx, fy, dx, dy, sum);
        final boolean met = write(hit, inside, t, x, y, dx, dy);
        if (met && !inside)
        {
            final double nx = fx + t * dx;
            final double ny = fy + t * dy;
            final double length = Math.sqrt(nx * nx + ny * ny);
            hit.set(t, hit.getX(), hit.getY(), nx / length, ny / length);
        }
        return met;
    }

    /**
     * Writes the fraction and the point of a contact, with a normal of {@code (0, 0)}.
     *
     * @param hit The hit written if met.
     * @param inside {@code true} if the shapes overlap at the start (a contact at {@code 0}).
     * @param t The fraction of the contact, {@link #NONE} for none.
     * @param x The moving point horizontal coordinate at the start.
     * @param y The moving point vertical coordinate at the start.
     * @param dx The displacement horizontal component.
     * @param dy The displacement vertical component.
     * @return {@code true} if met.
     */
    private static boolean write(RayHit hit, boolean inside, double t, double x, double y, double dx, double dy)
    {
        final boolean met = inside || t <= 1.0;
        if (met)
        {
            final double at = inside ? 0.0 : t;
            hit.set(at, x + at * dx, y + at * dy, 0.0, 0.0);
        }
        return met;
    }

    /**
     * Writes the normal of a contact with a box side.
     *
     * @param hit The hit, already written by {@link #write(RayHit, boolean, double, double, double, double, double)}.
     * @param inside {@code true} if the shapes overlap at the start: the normal stays {@code (0, 0)}.
     * @param vertical {@code true} if the contact is on the bottom or the top side.
     * @param dx The displacement horizontal component.
     * @param dy The displacement vertical component.
     */
    private static void writeAxis(RayHit hit, boolean inside, boolean vertical, double dx, double dy)
    {
        if (!inside)
        {
            final double normalX = vertical ? 0.0 : -Math.signum(dx);
            final double normalY = vertical ? -Math.signum(dy) : 0.0;
            hit.set(hit.getFraction(), hit.getX(), hit.getY(), normalX, normalY);
        }
    }

    /**
     * Writes the normal of a contact with a box grown by a radius with rounded corners: from the nearest point of the
     * box to the contact point, or, for a radius too small to give a direction, the normal of the nearest side, the
     * vertical one at a corner.
     *
     * @param hit The hit, already written with the fraction and the point.
     * @param x The contact point horizontal coordinate.
     * @param y The contact point vertical coordinate.
     * @param box The box.
     * @param dx The displacement horizontal component of the point.
     * @param dy The displacement vertical component of the point.
     */
    private static void writeRounded(RayHit hit, double x, double y, Box box, double dx, double dy)
    {
        final double nx = x - Math.clamp(x, box.getMinX(), box.getMaxX());
        final double ny = y - Math.clamp(y, box.getMinY(), box.getMaxY());
        final double length = Math.sqrt(nx * nx + ny * ny);
        if (length > 0.0)
        {
            hit.set(hit.getFraction(), hit.getX(), hit.getY(), nx / length, ny / length);
        }
        else
        {
            final double edgeX = Math.min(Math.abs(x - box.getMinX()), Math.abs(x - box.getMaxX()));
            final double edgeY = Math.min(Math.abs(y - box.getMinY()), Math.abs(y - box.getMaxY()));
            writeAxis(hit, false, edgeY <= edgeX, dx, dy);
        }
    }

    /**
     * Checks a ray.
     *
     * @param x The origin horizontal coordinate.
     * @param y The origin vertical coordinate.
     * @param dx The displacement horizontal component.
     * @param dy The displacement vertical component.
     * @throws IllegalArgumentException If a value is not finite.
     */
    private static void checkRay(double x, double y, double dx, double dy)
    {
        if (!Double.isFinite(x) || !Double.isFinite(y))
        {
            throw new IllegalArgumentException("Origin is not finite: " + x + SEPARATOR + y);
        }
        checkDisplacement(dx, dy);
    }

    /**
     * Checks a displacement.
     *
     * @param dx The displacement horizontal component.
     * @param dy The displacement vertical component.
     * @throws IllegalArgumentException If a value is not finite.
     */
    private static void checkDisplacement(double dx, double dy)
    {
        if (!Double.isFinite(dx) || !Double.isFinite(dy))
        {
            throw new IllegalArgumentException("Displacement is not finite: " + dx + SEPARATOR + dy);
        }
    }

    /**
     * Checks a shape and a hit.
     *
     * @param shape The shape.
     * @param hit The hit.
     * @throws IllegalArgumentException If one is {@code null}.
     */
    private static void check(Object shape, RayHit hit)
    {
        if (shape == null || hit == null)
        {
            throw new IllegalArgumentException(NULL_ARGUMENT);
        }
    }

    /**
     * Private constructor.
     */
    private Ray()
    {
        throw new UnsupportedOperationException();
    }
}
