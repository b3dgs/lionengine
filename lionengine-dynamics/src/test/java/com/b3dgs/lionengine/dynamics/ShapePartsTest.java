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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.physics.Circle;
import com.b3dgs.lionengine.physics.CompoundShape;
import com.b3dgs.lionengine.physics.ConvexPolygon;
import com.b3dgs.lionengine.physics.ConvexShape;
import com.b3dgs.lionengine.physics.OrientedBox;

/**
 * Test {@link ShapeParts}, those a body gives and those applied to it (REQ-DYN-006, ADR-0624, ADR-0625).
 */
final class ShapePartsTest
{
    /** Bytes tolerated, for the counter itself. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Rounds of an allocation measure. */
    private static final int ROUNDS = 5000;

    /**
     * Creates a body whose shape is a polygon away from its centroid, turned.
     *
     * @return The body.
     */
    private static RigidBody polygon()
    {
        final ConvexPolygon shape = new ConvexPolygon(new double[]
        {
            0.1, 0.2, 1.3, 0.1, 1.7, 0.9, 0.4, 1.1
        });
        shape.setPose(3.0, -2.0, 37.0);
        final RigidBody body = new RigidBody();
        body.setShape(shape);
        return body;
    }

    /**
     * Creates a body whose shape is a hammer: a turned box, a triangle and a circle.
     *
     * @return The body.
     */
    private static RigidBody compound()
    {
        final CompoundShape shape = new CompoundShape();
        shape.add(new OrientedBox(0.3, 0.1, 0.9, 0.1, 21.0));
        shape.add(new Circle(1.3, 0.4, 0.3));
        shape.add(new ConvexPolygon(new double[]
        {
            -0.9, -0.4, -0.3, -0.2, -0.7, 0.3
        }));
        shape.setPose(5.0, 7.0, 113.0);
        final RigidBody body = new RigidBody();
        body.setShape(shape);
        return body;
    }

    /**
     * Gives the parts of a body to another one.
     *
     * @param from The body read.
     * @param to The body changed.
     * @return {@code true} if applied.
     */
    private static boolean copy(RigidBody from, RigidBody to)
    {
        final ShapeParts source = ShapeParts.get(from);
        final ShapeParts target = ShapeParts.edit(to);
        target.clear(source.isCompound());
        for (int part = 0; part < source.getPartCount(); part++)
        {
            target.addPart(source.getVertexCount(part));
        }
        for (int i = 0; i < source.getValueCount(); i++)
        {
            target.addValue(source.getValue(i));
        }
        return ShapeParts.apply(to);
    }

    /**
     * Checks that two bodies have the same shape, mass and inertia, bit for bit.
     *
     * @param expected The expected body.
     * @param body The body.
     */
    private static void assertSameShape(RigidBody expected, RigidBody body)
    {
        assertTrue(ShapeParts.get(expected).isSame(ShapeParts.get(body)));
        assertEquals(expected.isCompound(), body.isCompound());
        assertEquals(expected.getMass(), body.getMass());
        assertEquals(expected.getInertia(), body.getInertia());
        expected.geometry.place(11.0, 13.0, 71.0);
        body.geometry.place(11.0, 13.0, 71.0);
        assertEquals(expected.geometry.getPartCount(), body.geometry.getPartCount());
        for (int part = 0; part < body.geometry.getPartCount(); part++)
        {
            assertEquals(expected.geometry.isRound(part), body.geometry.isRound(part));
            assertEquals(expected.geometry.getMinX(part), body.geometry.getMinX(part));
            assertEquals(expected.geometry.getMaxY(part), body.geometry.getMaxY(part));
            if (!body.geometry.isRound(part))
            {
                assertSameVertices(expected.geometry.getHull(part), body.geometry.getHull(part));
            }
        }
    }

    /**
     * Checks that two placed polygons have the same vertices, bit for bit.
     *
     * @param expected The expected polygon.
     * @param shape The polygon.
     */
    private static void assertSameVertices(ConvexShape expected, ConvexShape shape)
    {
        assertEquals(expected.getVertexCount(), shape.getVertexCount());
        for (int i = 0; i < shape.getVertexCount(); i++)
        {
            assertEquals(expected.getVertexX(i), shape.getVertexX(i));
            assertEquals(expected.getVertexY(i), shape.getVertexY(i));
        }
    }

    /**
     * A polygon and a compound given to a new body are the same bit for bit, wherever the first body is placed, which
     * reading leaves there.
     */
    @Test
    void testCopy()
    {
        final RigidBody polygon = polygon();
        polygon.setDensity(3.0);
        polygon.geometry.place(-4.0, 9.0, 200.0);
        final double left = polygon.geometry.getMinX();
        final RigidBody copy = new RigidBody();
        copy.setDensity(3.0);
        assertTrue(copy(polygon, copy));
        assertEquals(left, polygon.geometry.getMinX());
        assertFalse(copy.geometry.isPlaced());
        assertSameShape(polygon, copy);

        final RigidBody compound = compound();
        compound.geometry.place(8.0, 1.0, -50.0);
        final double top = compound.geometry.getMaxY();
        assertTrue(copy(compound, copy));
        assertEquals(top, compound.geometry.getMaxY());
        copy.setDensity(1.0);
        assertSameShape(compound, copy);
        assertTrue(copy(polygon, copy));
        assertFalse(copy.isCompound());
        assertEquals(1, ShapeParts.get(copy).getPartCount());
        assertEquals(4, ShapeParts.get(copy).getVertexCount(0));
    }

    /**
     * No coordinate is a negative zero, which the placed vertices would lose.
     */
    @Test
    void testNoNegativeZero()
    {
        final CompoundShape shape = new CompoundShape();
        shape.add(new OrientedBox(-1.0, -0.0, 0.5, 0.5, 0.0));
        shape.add(new Circle(1.0, -0.0, 0.5));
        final RigidBody body = new RigidBody();
        body.setShape(shape);
        final ShapeParts parts = ShapeParts.get(body);
        assertEquals(11, parts.getValueCount());
        for (int i = 0; i < parts.getValueCount(); i++)
        {
            assertEquals(parts.getValue(i) + 0.0, parts.getValue(i));
        }
    }

    /**
     * Parts equal to those of the shape leave it as it is, placed.
     */
    @Test
    void testSamePartsKept()
    {
        final RigidBody body = compound();
        body.geometry.place(1.0, 2.0, 3.0);
        final CompoundShape kept = body.getCompoundShape();
        assertTrue(copy(compound(), body));
        assertSame(kept, body.getCompoundShape());
        assertTrue(body.geometry.isPlaced());
    }

    /**
     * Only a polygon or a compound has parts.
     */
    @Test
    void testWithoutParts()
    {
        final RigidBody body = new RigidBody();
        assertThrows(IllegalStateException.class, () -> ShapeParts.get(body));
        body.setShape(new OrientedBox(0.0, 0.0, 1.0, 1.0, 0.0));
        assertThrows(IllegalStateException.class, () -> ShapeParts.get(body));
        body.setShape(new Circle(0.0, 0.0, 1.0));
        assertThrows(IllegalStateException.class, () -> ShapeParts.get(body));
        assertFalse(ShapeParts.apply(body));
        assertTrue(body.isCircle());
    }

    /**
     * Refused parts leave the shape unchanged: none, a value missing or left over, not finite, a radius of zero, a
     * clockwise polygon, a circle alone and two parts outside a compound.
     *
     * @param compound {@code true} for a body with a compound, {@code false} for a polygon.
     */
    @ParameterizedTest
    @ValueSource(booleans =
    {
        true, false
    })
    void testRefused(boolean compound)
    {
        final RigidBody body = compound ? compound() : polygon();
        final RigidBody expected = compound ? compound() : polygon();
        assertRefused(expected, body, true, new int[0]);
        assertRefused(expected, body, true, new int[]
        {
            0
        }, 0.0, 0.0);
        assertRefused(expected, body, true, new int[]
        {
            0
        }, 0.0, 0.0, 1.0, 1.0);
        assertRefused(expected, body, true, new int[]
        {
            0, 0
        }, 0.0, 0.0, 1.0, 0.0, Double.NaN, 1.0);
        assertRefused(expected, body, true, new int[]
        {
            0
        }, 0.0, 0.0, 0.0);
        assertRefused(expected, body, true, new int[]
        {
            0, 3
        }, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0, 1.0, 0.0);
        assertRefused(expected, body, false, new int[]
        {
            3
        }, 0.0, 0.0, Double.POSITIVE_INFINITY, 0.0, 0.0, 1.0);
        assertRefused(expected, body, false, new int[]
        {
            0
        }, 0.0, 0.0, 1.0);
        assertRefused(expected, body, false, new int[]
        {
            3, 3
        }, 0.0, 0.0, 1.0, 0.0, 0.0, 1.0, 0.0, 0.0, 1.0, 0.0, 0.0, 1.0);
    }

    /**
     * Checks that parts are refused and the shape kept.
     *
     * @param expected A body with the shape of the other.
     * @param body The body.
     * @param compound {@code true} for a compound.
     * @param vertices The number of vertices of each part.
     * @param values The values.
     */
    private static void assertRefused(RigidBody expected,
                                      RigidBody body,
                                      boolean compound,
                                      int[] vertices,
                                      double... values)
    {
        final ShapeParts parts = ShapeParts.edit(body);
        parts.clear(compound);
        for (final int count : vertices)
        {
            parts.addPart(count);
        }
        for (final double value : values)
        {
            parts.addValue(value);
        }
        assertFalse(ShapeParts.apply(body));
        assertSameShape(expected, body);
    }

    /**
     * A number of vertices no part has, and an index outside the parts or the values, are refused.
     */
    @Test
    void testArguments()
    {
        final ShapeParts parts = ShapeParts.get(polygon());
        assertThrows(IllegalArgumentException.class, () -> parts.getVertexCount(1));
        assertThrows(IllegalArgumentException.class, () -> parts.getVertexCount(-1));
        assertThrows(IllegalArgumentException.class, () -> parts.getValue(8));
        final ShapeParts edited = new ShapeParts();
        assertThrows(IllegalArgumentException.class, () -> edited.addPart(1));
        assertThrows(IllegalArgumentException.class, () -> edited.addPart(-3));
        assertThrows(IllegalArgumentException.class, () -> edited.addPart(9));
    }

    /**
     * More parts than the arrays first hold are kept.
     */
    @Test
    void testManyParts()
    {
        final CompoundShape shape = new CompoundShape();
        for (int i = 0; i < 40; i++)
        {
            shape.add(new Circle(i * 0.7, i % 3, 0.5));
        }
        final RigidBody body = new RigidBody();
        body.setShape(shape);
        final RigidBody copy = new RigidBody();
        assertTrue(copy(body, copy));
        assertSameShape(body, copy);
    }

    /**
     * A circle and a box set by their sizes are those set by a shape, bit for bit, whatever the body held.
     */
    @Test
    void testSizes()
    {
        final RigidBody expected = new RigidBody();
        final RigidBody body = compound();
        expected.setDensity(3.0);
        body.setDensity(3.0);

        expected.setShape(new Circle(0.0, 0.0, 0.7));
        ShapeParts.setCircle(body, 0.7);
        assertTrue(body.isCircle());
        assertFalse(body.isCompound());
        assertEquals(0.7, body.getCircle().getRadius());
        assertEquals(expected.getMass(), body.getMass());
        assertEquals(expected.getInertia(), body.getInertia());

        expected.setShape(new OrientedBox(0.0, 0.0, 0.5, 0.8, 0.0));
        ShapeParts.setBox(body, 0.5, 0.8);
        assertFalse(body.isCircle());
        assertEquals(expected.getMass(), body.getMass());
        assertEquals(expected.getInertia(), body.getInertia());
        expected.geometry.place(11.0, 13.0, 71.0);
        body.geometry.place(11.0, 13.0, 71.0);
        assertSameVertices(expected.getConvexShape(), body.getConvexShape());
    }

    /**
     * Sizes not positive and finite are refused, the shape left unchanged.
     *
     * @param size The size.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY
    })
    void testSizesRefused(double size)
    {
        final RigidBody body = polygon();
        assertThrows(IllegalArgumentException.class, () -> ShapeParts.setCircle(body, size));
        assertThrows(IllegalArgumentException.class, () -> ShapeParts.setBox(body, size, 1.0));
        assertThrows(IllegalArgumentException.class, () -> ShapeParts.setBox(body, 1.0, size));
        assertSameShape(polygon(), body);
    }

    /**
     * A body reset between shapes that change each time, as the one a client reads every snapshot into, allocates
     * nothing.
     */
    @Test
    void testAllocatesNothing()
    {
        final RigidBody polygon = polygon();
        final RigidBody compound = compound();
        final RigidBody target = new RigidBody();
        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < ROUNDS; i++)
            {
                copy(compound, target);
                copy(polygon, target);
                RigidBody.TYPE.reset(target);
                copy(polygon, target);
                RigidBody.TYPE.reset(target);
                ShapeParts.setCircle(target, 0.7);
                RigidBody.TYPE.reset(target);
                ShapeParts.setBox(target, 0.5, 0.8);
            }
        }, ALLOCATION_TOLERANCE);
        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }
}
