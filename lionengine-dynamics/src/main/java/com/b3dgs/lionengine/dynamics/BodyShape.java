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

import com.b3dgs.lionengine.Angles;
import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.physics.Circle;
import com.b3dgs.lionengine.physics.CompoundShape;
import com.b3dgs.lionengine.physics.ConvexPolygon;
import com.b3dgs.lionengine.physics.ConvexShape;
import com.b3dgs.lionengine.physics.MassData;
import com.b3dgs.lionengine.physics.OrientedBox;

/**
 * The shape of a {@link RigidBody} and its mass properties (REQ-DYN-001, REQ-DYN-006, ADR-0227, ADR-0590).
 *
 * <p>
 * A circle, an oriented box or a convex polygon in body coordinates around the center of mass: a circle and a box are
 * centered on it, a polygon keeps its vertices relative to its pose, turned back by its angle and shifted so that their
 * centroid is the center of mass. Each step places the shape at the pose of the body. The circle and the box are kept
 * for the life of the body, the polygon from the first polygon set; a cleared shape keeps them. Runtime thread only.
 * </p>
 *
 * <p>
 * A compound keeps its parts in the same way, all shifted together. The system reads every shape by its parts
 * ({@link #getPartCount()}, {@link #isRound(int)}, {@link #getRound(int)}, {@link #getHull(int)}): one for a circle, a
 * box or a polygon, those of the compound otherwise.
 * </p>
 *
 * <p>
 * The polygon and the compound are read and set again bit for bit by their {@link ShapeParts}, without shifting them
 * (ADR-0624): their coordinates never hold a negative zero, which the placed ones would lose.
 * </p>
 */
final class BodyShape
{
    /**
     * Checks that a dynamic body has a positive density, which gives its shape a mass.
     *
     * @param type The type of the body.
     * @param density The density, in kilograms per square meter.
     * @throws IllegalArgumentException If the type is dynamic and the density {@code 0}.
     */
    static void checkDensity(BodyType type, double density)
    {
        if (type == BodyType.DYNAMIC && density <= 0.0)
        {
            throw new IllegalArgumentException("Dynamic body of zero density");
        }
    }

    /** The circle, placed at the pose of the body. */
    private final Circle circle = new Circle();
    /** The box, placed at the pose of the body. */
    private final OrientedBox box = new OrientedBox(0.0, 0.0, 1.0, 1.0, 0.0);
    /** The mass properties of the last shape or density set. */
    private final MassData massData = new MassData();
    /** The polygon, placed at the pose of the body, created at the first polygon set. */
    private ConvexPolygon polygon;
    /** The box or the polygon in use, {@code null} for a circle or no shape. */
    private ConvexShape convex;
    /** The compound, placed at the pose of the body, {@code null} for another shape or none. */
    private CompoundShape compound;
    /** A compound to fill again, {@code null} before the first one was replaced. */
    private CompoundShape spare;
    /** The parts of the polygon or the compound, {@code null} before the first read. */
    private ShapeParts parts;
    /** The parts being filled, {@code null} before the first edition. */
    private ShapeParts edited;
    /** The builder of the edited parts, {@code null} before the first edition. */
    private PartsBuilder builder;
    /** Whether {@link #parts} are those of the shape. */
    private boolean read;
    /** Whether the shape is the circle. */
    private boolean round;
    /** Whether the shape is at the pose of the body, placed since it was set. */
    private boolean placed;
    /** The mass, in kilograms. */
    private double mass;
    /** The moment of inertia about the center of mass, in kilogram square meters. */
    private double inertia;

    /**
     * Creates an empty shape.
     */
    BodyShape()
    {
        super();
    }

    /**
     * Sets a circle centered on the center of mass.
     *
     * @param radius The radius, in meters, positive.
     */
    void setCircle(double radius)
    {
        circle.set(0.0, 0.0, radius);
        use(null, null);
        round = true;
    }

    /**
     * Sets a box centered on the center of mass.
     *
     * @param halfWidth The half width, in meters, positive.
     * @param halfHeight The half height, in meters, positive.
     * @throws IllegalArgumentException If a half extent is not positive and finite; the shape is left unchanged.
     */
    void setBox(double halfWidth, double halfHeight)
    {
        box.set(0.0, 0.0, halfWidth, halfHeight, 0.0);
        use(box, null);
    }

    /**
     * Sets a box centered on the center of mass, or a polygon recentered on its centroid.
     *
     * @param shape The box or the polygon; copied, its pose ignored.
     * @throws IllegalArgumentException If the shape is {@code null}; the shape is left unchanged.
     */
    void setConvex(ConvexShape shape)
    {
        switch (shape)
        {
            case final OrientedBox other -> setBox(other.getHalfWidth(), other.getHalfHeight());
            case final ConvexPolygon other ->
            {
                setPolygon(other);
                use(polygon, null);
            }
            case null, default -> throw new IllegalArgumentException("Convex shape is null");
        }
    }

    /**
     * Sets a compound, its parts shifted together so that their center of mass is the one of the body.
     *
     * @param shape The compound, copied, its pose ignored.
     * @throws IllegalArgumentException If the compound is {@code null} or has no part; the shape is left unchanged.
     */
    void setCompound(CompoundShape shape)
    {
        Checks.notNull(shape, "Compound shape");
        final CompoundShape local = shift(shape, shape.getX(), shape.getY(), shape.getAngle());
        massData.compute(local, 0.0);
        use(null, shift(local, massData.getCenterX(), massData.getCenterY(), 0.0));
    }

    /**
     * Returns the parts of the polygon or the compound.
     *
     * @return The parts, owned by the shape.
     * @throws IllegalStateException If the shape is not a polygon or a compound.
     */
    ShapeParts getParts()
    {
        if (!hasParts())
        {
            throw new IllegalStateException("Body shape is not a polygon or a compound");
        }
        if (!read)
        {
            if (parts == null)
            {
                parts = new ShapeParts();
            }
            readParts();
            read = true;
        }
        return parts;
    }

    /**
     * Returns the parts to fill.
     *
     * @return The parts, owned by the shape, those of the last edition or empty.
     */
    ShapeParts edit()
    {
        if (edited == null)
        {
            edited = new ShapeParts();
            builder = new PartsBuilder();
        }
        return edited;
    }

    /**
     * Sets the shape to the parts filled, as they are, and computes its mass, unless it already has them.
     *
     * @param density The density, in kilograms per square meter.
     * @return {@code true} if the shape has these parts, {@code false} if they are refused, the shape left unchanged.
     */
    boolean apply(double density)
    {
        final ShapeParts next = edit();
        boolean applied = hasParts() && getParts().isSame(next);
        if (!applied && next.isComplete() && build(next) == null)
        {
            compute(density);
            applied = true;
        }
        return applied;
    }

    /**
     * Tells whether the shape is a polygon or a compound.
     *
     * @return {@code true} if it has parts to read.
     */
    private boolean hasParts()
    {
        return compound != null || convex != null && convex != box;
    }

    /**
     * Reads the parts of the shape, moved to the origin for the time of it.
     */
    private void readParts()
    {
        if (compound == null)
        {
            final double x = convex.getX();
            final double y = convex.getY();
            final double degrees = convex.getAngle();
            convex.setPose(0.0, 0.0, 0.0);
            PartsBuilder.read(convex, parts);
            convex.setPose(x, y, degrees);
        }
        else
        {
            final double x = compound.getX();
            final double y = compound.getY();
            final double degrees = compound.getAngle();
            compound.setPose(0.0, 0.0, 0.0);
            PartsBuilder.read(compound, parts);
            compound.setPose(x, y, degrees);
        }
    }

    /**
     * Makes the shape of complete parts.
     *
     * @param next The parts, {@link #edited}, which become those of the shape.
     * @return {@code null} once made, or the refusal of a value, the shape left unchanged.
     */
    private IllegalArgumentException build(ShapeParts next)
    {
        IllegalArgumentException refusal = null;
        try
        {
            if (next.isCompound())
            {
                final CompoundShape filled = spare == null ? new CompoundShape() : spare;
                builder.build(next, filled);
                spare = null;
                use(null, filled);
            }
            else
            {
                buildPolygon(next);
            }
            edited = parts == null ? new ShapeParts() : parts;
            edited.clear(false);
            parts = next;
            read = true;
        }
        catch (final IllegalArgumentException exception)
        {
            refusal = exception;
        }
        return refusal;
    }

    /**
     * Makes the polygon of complete parts.
     *
     * @param next The parts.
     * @throws IllegalArgumentException If the vertices are refused; the shape is left unchanged.
     */
    private void buildPolygon(ShapeParts next)
    {
        polygon = builder.build(next, polygon);
        polygon.setPose(0.0, 0.0, 0.0);
        use(polygon, null);
    }

    /**
     * Takes a shape in place of the one used, which is no longer read nor placed.
     *
     * @param hull The box or the polygon, {@code null} for another shape or none.
     * @param several The compound, {@code null} for another shape or none.
     */
    private void use(ConvexShape hull, CompoundShape several)
    {
        if (compound != null)
        {
            spare = compound;
        }
        convex = hull;
        compound = several;
        round = false;
        placed = false;
        read = false;
    }

    /**
     * Copies a compound, turned back and moved to another origin.
     *
     * @param shape The compound, as placed.
     * @param originX The horizontal coordinate of the origin.
     * @param originY The vertical coordinate of the origin.
     * @param degrees The angle turned back, in degrees.
     * @return The copy, at a pose of {@code 0}.
     */
    private static CompoundShape shift(CompoundShape shape, double originX, double originY, double degrees)
    {
        final CompoundShape shifted = new CompoundShape();
        for (int part = 0; part < shape.getPartCount(); part++)
        {
            if (shape.isCircle(part))
            {
                final Circle source = shape.getCircle(part);
                final double[] center =
                {
                    source.getX() - originX, source.getY() - originY
                };
                turnBack(center, degrees);
                shifted.add(new Circle(center[0], center[1], source.getRadius()));
            }
            else
            {
                final ConvexPolygon source = shape.getPolygon(part);
                final double[] coordinates = new double[source.getVertexCount() * 2];
                for (int i = 0; i < source.getVertexCount(); i++)
                {
                    coordinates[i * 2] = source.getVertexX(i) - originX;
                    coordinates[i * 2 + 1] = source.getVertexY(i) - originY;
                }
                turnBack(coordinates, degrees);
                shifted.add(new ConvexPolygon(coordinates));
            }
        }
        return shifted;
    }

    /**
     * Turns points back about the origin.
     *
     * @param coordinates The points, {@code x0, y0, x1, y1, ...}, changed.
     * @param degrees The angle turned back, in degrees.
     */
    private static void turnBack(double[] coordinates, double degrees)
    {
        final double cos = Angles.cos(degrees);
        final double sin = Angles.sin(degrees);
        for (int i = 0; i < coordinates.length; i += 2)
        {
            final double dx = coordinates[i];
            final double dy = coordinates[i + 1];
            coordinates[i] = positive(cos * dx + sin * dy);
            coordinates[i + 1] = positive(cos * dy - sin * dx);
        }
    }

    /**
     * Returns a coordinate, a negative zero as a positive one.
     *
     * @param value The coordinate.
     * @return The same value, never {@code -0.0}.
     */
    private static double positive(double value)
    {
        return value + 0.0;
    }

    /**
     * Removes the shape: no shape, no mass.
     */
    void clear()
    {
        use(null, null);
        mass = 0.0;
        inertia = 0.0;
    }

    /**
     * Tells whether a shape is set.
     *
     * @return {@code true} once a shape was set.
     */
    boolean isSet()
    {
        return round || convex != null || compound != null;
    }

    /**
     * Tells whether the shape is a circle.
     *
     * @return {@code true} for a circle.
     */
    boolean isCircle()
    {
        return round;
    }

    /**
     * Tells whether the shape is at the pose a step gave it.
     *
     * @return {@code true} once placed, {@code false} for a shape set or cleared since.
     */
    boolean isPlaced()
    {
        return placed;
    }

    /**
     * Returns the circle.
     *
     * @return The circle, owned by the shape.
     * @throws IllegalStateException If the shape is not a circle.
     */
    Circle getCircle()
    {
        if (!round)
        {
            throw new IllegalStateException("Body shape is not a circle");
        }
        return circle;
    }

    /**
     * Returns the box or the polygon.
     *
     * @return The shape, owned by the shape.
     * @throws IllegalStateException If the shape is not a box or a polygon.
     */
    ConvexShape getConvex()
    {
        if (convex == null)
        {
            throw new IllegalStateException("Body shape is not a box or a polygon");
        }
        return convex;
    }

    /**
     * Tells whether the shape is a compound.
     *
     * @return {@code true} for a compound.
     */
    boolean isCompound()
    {
        return compound != null;
    }

    /**
     * Returns the compound.
     *
     * @return The compound, placed.
     * @throws IllegalStateException If the shape is not a compound.
     */
    CompoundShape getCompound()
    {
        if (compound == null)
        {
            throw new IllegalStateException("Body shape is not a compound");
        }
        return compound;
    }

    /**
     * Returns the number of parts of a shape that is set.
     *
     * @return The number of parts, {@code 1} but for a compound.
     */
    int getPartCount()
    {
        return compound == null ? 1 : compound.getPartCount();
    }

    /**
     * Tells whether a part is a circle.
     *
     * @param part The part index.
     * @return {@code true} for a circle, {@code false} for a hull.
     */
    boolean isRound(int part)
    {
        return compound == null ? round : compound.isCircle(part);
    }

    /**
     * Returns a part that is a circle.
     *
     * @param part The part index.
     * @return The circle, placed.
     */
    Circle getRound(int part)
    {
        return compound == null ? circle : compound.getCircle(part);
    }

    /**
     * Returns a part that is a box or a polygon.
     *
     * @param part The part index.
     * @return The box or the polygon, placed, its position the center of mass of the body.
     */
    ConvexShape getHull(int part)
    {
        return compound == null ? convex : compound.getPolygon(part);
    }

    /**
     * Returns the left bound of a part.
     *
     * @param part The part index.
     * @return The left bound, in meters.
     */
    double getMinX(int part)
    {
        return isRound(part) ? getRound(part).getX() - getRound(part).getRadius() : getHull(part).getMinX();
    }

    /**
     * Returns the right bound of a part.
     *
     * @param part The part index.
     * @return The right bound, in meters.
     */
    double getMaxX(int part)
    {
        return isRound(part) ? getRound(part).getX() + getRound(part).getRadius() : getHull(part).getMaxX();
    }

    /**
     * Returns the bottom bound of a part.
     *
     * @param part The part index.
     * @return The bottom bound, in meters.
     */
    double getMinY(int part)
    {
        return isRound(part) ? getRound(part).getY() - getRound(part).getRadius() : getHull(part).getMinY();
    }

    /**
     * Returns the top bound of a part.
     *
     * @param part The part index.
     * @return The top bound, in meters.
     */
    double getMaxY(int part)
    {
        return isRound(part) ? getRound(part).getY() + getRound(part).getRadius() : getHull(part).getMaxY();
    }

    /**
     * Returns the left bound of the shape.
     *
     * @return The left bound, in meters.
     */
    double getMinX()
    {
        return compound == null ? getMinX(0) : compound.getMinX();
    }

    /**
     * Returns the right bound of the shape.
     *
     * @return The right bound, in meters.
     */
    double getMaxX()
    {
        return compound == null ? getMaxX(0) : compound.getMaxX();
    }

    /**
     * Returns the bottom bound of the shape.
     *
     * @return The bottom bound, in meters.
     */
    double getMinY()
    {
        return compound == null ? getMinY(0) : compound.getMinY();
    }

    /**
     * Returns the top bound of the shape.
     *
     * @return The top bound, in meters.
     */
    double getMaxY()
    {
        return compound == null ? getMaxY(0) : compound.getMaxY();
    }

    /**
     * Returns the farthest a point of the shape moves for a turn of one radian.
     *
     * @return The largest distance from the center of mass, in meters; {@code 0} for a circle centered on it.
     */
    double getReach()
    {
        double reach = 0.0;
        for (int part = 0; part < getPartCount() && !round; part++)
        {
            if (isRound(part))
            {
                final Circle source = getRound(part);
                final double dx = source.getX() - compound.getX();
                final double dy = source.getY() - compound.getY();
                final double far = Math.sqrt(dx * dx + dy * dy) + source.getRadius();
                reach = Math.max(reach, far * far);
            }
            else
            {
                reach = Math.max(reach, squaredReach(getHull(part)));
            }
        }
        return Math.sqrt(reach);
    }

    /**
     * Returns the squared distance of the farthest vertex of a hull from its position.
     *
     * @param hull The hull.
     * @return The squared distance.
     */
    private static double squaredReach(ConvexShape hull)
    {
        double reach = 0.0;
        for (int k = 0; k < hull.getVertexCount(); k++)
        {
            final double dx = hull.getVertexX(k) - hull.getX();
            final double dy = hull.getVertexY(k) - hull.getY();
            reach = Math.max(reach, dx * dx + dy * dy);
        }
        return reach;
    }

    /**
     * Returns the mass computed by the last {@link #compute(double)}.
     *
     * @return The mass, in kilograms, {@code 0} without shape.
     */
    double getMass()
    {
        return mass;
    }

    /**
     * Returns the moment of inertia computed by the last {@link #compute(double)}.
     *
     * @return The moment of inertia, in kilogram square meters, {@code 0} without shape.
     */
    double getInertia()
    {
        return inertia;
    }

    /**
     * Computes the mass and the inertia of the shape at the origin, then puts it back at its pose.
     *
     * @param density The density, in kilograms per square meter.
     */
    void compute(double density)
    {
        if (round)
        {
            final double x = circle.getX();
            final double y = circle.getY();
            circle.set(0.0, 0.0, circle.getRadius());
            massData.compute(circle, density);
            circle.set(x, y, circle.getRadius());
        }
        else if (convex != null)
        {
            final double x = convex.getX();
            final double y = convex.getY();
            final double degrees = convex.getAngle();
            convex.setPose(0.0, 0.0, 0.0);
            computeConvex(density);
            convex.setPose(x, y, degrees);
        }
        else if (compound != null)
        {
            final double x = compound.getX();
            final double y = compound.getY();
            final double degrees = compound.getAngle();
            compound.setPose(0.0, 0.0, 0.0);
            massData.compute(compound, density);
            compound.setPose(x, y, degrees);
        }
        mass = isSet() ? massData.getMass() : 0.0;
        inertia = isSet() ? massData.getInertia() : 0.0;
    }

    /**
     * Computes the mass properties of the box or the polygon at its pose.
     *
     * @param density The density, in kilograms per square meter.
     */
    private void computeConvex(double density)
    {
        if (convex == box)
        {
            massData.compute(box, density);
        }
        else
        {
            massData.compute(polygon, density);
        }
    }

    /**
     * Places the shape at a pose.
     *
     * @param x The center of mass horizontal coordinate, in meters.
     * @param y The center of mass vertical coordinate, in meters.
     * @param degrees The angle, in degrees.
     */
    void place(double x, double y, double degrees)
    {
        if (round)
        {
            circle.set(x, y, circle.getRadius());
        }
        else if (compound == null)
        {
            convex.setPose(x, y, degrees);
        }
        else
        {
            compound.setPose(x, y, degrees);
        }
        placed = true;
    }

    /**
     * Copies a polygon recentered on its centroid into the polygon of the shape.
     *
     * @param other The polygon.
     */
    private void setPolygon(ConvexPolygon other)
    {
        final int count = other.getVertexCount();
        final double[] coordinates = new double[count * 2];
        final double cos = Angles.cos(other.getAngle());
        final double sin = Angles.sin(other.getAngle());
        for (int i = 0; i < count; i++)
        {
            final double dx = other.getVertexX(i) - other.getX();
            final double dy = other.getVertexY(i) - other.getY();
            coordinates[i * 2] = cos * dx + sin * dy;
            coordinates[i * 2 + 1] = cos * dy - sin * dx;
        }
        if (polygon == null)
        {
            polygon = new ConvexPolygon(coordinates);
        }
        else
        {
            polygon.setVertices(coordinates);
        }
        polygon.setPose(0.0, 0.0, 0.0);
        massData.compute(polygon, 0.0);
        final double centerX = massData.getCenterX();
        final double centerY = massData.getCenterY();
        for (int i = 0; i < count; i++)
        {
            coordinates[i * 2] = positive(coordinates[i * 2] - centerX);
            coordinates[i * 2 + 1] = positive(coordinates[i * 2 + 1] - centerY);
        }
        polygon.setVertices(coordinates);
    }
}
