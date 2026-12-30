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
package com.b3dgs.lionengine.multiplayer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.dynamics.BodyType;
import com.b3dgs.lionengine.dynamics.RigidBody;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;
import com.b3dgs.lionengine.physics.Circle;
import com.b3dgs.lionengine.physics.CompoundShape;
import com.b3dgs.lionengine.physics.ConvexPolygon;
import com.b3dgs.lionengine.physics.OrientedBox;

/**
 * Binds {@link TraitCodecContract} to the standard codec of {@link RigidBody} (REQ-MP-013, REQ-DYN-005, ADR-0130,
 * REQ-DYN-006, ADR-0257, ADR-0624), and checks the polygons, the compounds, the angle interpolated along the shorter arc
 * and the sizes.
 */
final class RigidBodyCodecTest extends TraitCodecContract<RigidBody>
{
    /** Index of the type byte in {@link #VALID}. */
    private static final int TYPE = 0;
    /** Index of the kind byte in {@link #VALID}. */
    private static final int KIND = 1;
    /** Index of the half height in {@link #VALID}. */
    private static final int HALF_HEIGHT = 3;
    /** Index of the layer in {@link #VALID}. */
    private static final int LAYER = 10;
    /** Index of the mask in {@link #VALID}. */
    private static final int MASK = 11;
    /** Index of the flags byte in {@link #VALID}. */
    private static final int FLAGS = 12;
    /** A valid encoding of a dynamic box, value by value. */
    private static final double[] VALID =
    {
        2, 2, 0.5, 0.25, 1.0, 0.5, 0.0, 0.0, 0.0, 1.0, 1, -1, 0, 10.0, 1.0, -1.0, 5.0
    };
    /** Invalid encodings: the index in {@link #VALID} of the value replaced, then the value. */
    private static final double[][] INVALID =
    {
        {TYPE, 3}, {TYPE, -1}, {KIND, 5}, {KIND, -1}, {2, 0.0}, {HALF_HEIGHT, Double.NaN}, {4, -1.0}, {4, 0.0},
        {5, -1.0}, {6, Double.POSITIVE_INFINITY}, {7, -1.0}, {8, Double.NaN}, {9, Double.NaN}, {FLAGS, 16},
        {13, Double.POSITIVE_INFINITY}, {14, Double.NaN}, {15, Double.NEGATIVE_INFINITY}, {16, Double.NaN}
    };
    /** Invalid parts, from the kind byte: the bytes and the values, a number of vertices or of parts first. */
    private static final double[][] INVALID_PARTS =
    {
        {3, 0, 0.0, 0.0, 1.0}, {3, 2, 0.0, 0.0, 1.0, 0.0}, {3, 9}, {3, -1}, {3, 3, 0.0, 0.0, 0.0, 1.0, 1.0, 0.0},
        {3, 3, 0.0, 0.0, 1.0, 0.0, 0.0, Double.NaN}, {4, 0}, {4, 1, 1, 0.0, 0.0}, {4, 1, 0, 0.0, 0.0, 0.0},
        {4, 1, 0, 0.0, 0.0, -1.0}, {4, 1, 0, 0.0, Double.POSITIVE_INFINITY, 1.0}, {4, 127, 0, 0.0, 0.0, 1.0}
    };
    /** Tolerance of an interpolated angle. */
    private static final double EPSILON = 1e-9;

    @Override
    protected ReplicatedTrait<RigidBody> getTrait()
    {
        return DynamicsCodecs.RIGID_BODY;
    }

    @Override
    protected int getSampleCount()
    {
        return 10;
    }

    @Override
    protected void setSample(RigidBody trait, int index)
    {
        if (index > 7)
        {
            trait.setShape(hammer(index));
        }
        else if (index > 4)
        {
            trait.setShape(quad(index));
        }
        else if (index % 2 == 0)
        {
            trait.setShape(new OrientedBox(0.0, 0.0, 0.5 + index, 0.25 + index, 0.0));
        }
        else
        {
            trait.setShape(new Circle(0.0, 0.0, 0.25 * index));
        }
        trait.setType(BodyType.values()[index % BodyType.values().length]);
        trait.setDensity(1.5 + index);
        trait.setFriction(0.1 * index);
        trait.setRestitution(0.05 * index);
        trait.setDamping(0.01 * index, 0.02 * index);
        trait.setGravityScale(1.0 - index);
        trait.setLayer(1 << index);
        trait.setMask(~(1 << index));
        trait.setFixedRotation(index == 1);
        trait.setTrigger(index == 4);
        trait.setSwept(index == 3);
        trait.setAngle(35.0 * index);
        trait.setVelocity(0.5 * index, -0.25 * index);
        trait.setAngularVelocity(15.0 * index);
        trait.setSleeping(index == 2);
    }

    @Override
    protected void setMoved(RigidBody from, RigidBody to)
    {
        final NetWriter writer = new NetWriter(1024);
        DynamicsCodecs.RIGID_BODY.codec().write(from, writer);
        final NetReader reader = new NetReader(1024);
        reader.load(writer);
        DynamicsCodecs.RIGID_BODY.codec().read(reader, to);
        to.setAngle((from.getAngle() + 30.0) % 360.0);
        to.setSleeping(from.isSleeping());
    }

    @Override
    protected int getInvalidCount()
    {
        return INVALID.length + INVALID_PARTS.length;
    }

    @Override
    protected void writeInvalid(NetWriter writer, int index)
    {
        if (index < INVALID.length)
        {
            final double[] values = VALID.clone();
            values[(int) INVALID[index][0]] = INVALID[index][1];
            write(writer, values);
        }
        else
        {
            writeInvalidParts(writer, INVALID_PARTS[index - INVALID.length]);
        }
    }

    /**
     * Writes a body whose parts are invalid, its other values valid.
     *
     * @param writer The writer.
     * @param parts The kind, the number of vertices or of parts then of vertices of the first, and the values.
     */
    private static void writeInvalidParts(NetWriter writer, double[] parts)
    {
        writer.writeByte((byte) VALID[TYPE]);
        final int bytes = Math.min(parts.length, parts[0] > 3 ? 3 : 2);
        for (int i = 0; i < bytes; i++)
        {
            writer.writeByte((byte) parts[i]);
        }
        for (int i = bytes; i < parts.length; i++)
        {
            writer.writeDouble(parts[i]);
        }
        writeAfterShape(writer, VALID);
    }

    /**
     * Creates a polygon of four vertices, away from its centroid and turned.
     *
     * @param index The sample.
     * @return The polygon.
     */
    private static ConvexPolygon quad(int index)
    {
        final ConvexPolygon shape = new ConvexPolygon(new double[]
        {
            0.1, 0.2, 1.3 + index, 0.1, 1.7 + index, 0.9, 0.4, 1.1
        });
        shape.setPose(1.0, 2.0, 31.0 * index);
        return shape;
    }

    /**
     * Creates a compound of a turned box, a circle and a polygon.
     *
     * @param index The sample.
     * @return The compound, turned.
     */
    private static CompoundShape hammer(int index)
    {
        final CompoundShape shape = new CompoundShape();
        shape.add(new OrientedBox(0.0, 0.3, 1.0 + index, 0.1, 17.0));
        shape.add(new Circle(1.0 + index, 0.4, 0.3));
        shape.add(quad(index));
        shape.setPose(3.0, 4.0, 47.0);
        return shape;
    }

    /**
     * Each kind of shape has its documented size, and a polygon replaces the box of the body it is read into.
     */
    @Test
    void testSizesAndPolygon()
    {
        final RigidBody box = RigidBody.TYPE.create();
        setSample(box, 0);
        final RigidBody circle = RigidBody.TYPE.create();
        setSample(circle, 1);
        final RigidBody polygon = RigidBody.TYPE.create();
        polygon.setShape(new ConvexPolygon(new double[]
        {
            0.0, 0.0, 1.0, 0.0, 0.0, 1.0
        }));

        assertEquals(107, size(box));
        assertEquals(99, size(circle));
        assertEquals(91, size(RigidBody.TYPE.create()));
        assertEquals(92 + 3 * 16, size(polygon));
        final RigidBody compound = RigidBody.TYPE.create();
        compound.setShape(hammer(0));
        assertEquals(92 + 25 + 2 * (1 + 4 * 16), size(compound));

        final NetWriter writer = new NetWriter(256);
        DynamicsCodecs.RIGID_BODY.codec().write(polygon, writer);
        final NetReader reader = new NetReader(256);
        reader.load(writer);
        DynamicsCodecs.RIGID_BODY.codec().read(reader, box);
        assertFalse(reader.hasFailed());
        assertFalse(box.isCircle());
        assertEquals(3, box.getConvexShape().getVertexCount());
        assertEquals(polygon.getDensity(), box.getDensity());
        assertEquals(polygon.getInertia(), box.getInertia());
    }

    /**
     * A compound of many parts, whose number takes two bytes, is read into a body that keeps it when it reads it again,
     * then takes the box it reads.
     */
    @Test
    void testCompound()
    {
        final CompoundShape shape = new CompoundShape();
        for (int i = 0; i < 130; i++)
        {
            shape.add(new Circle(3.0 * i, 0.0, 1.0));
        }
        final RigidBody compound = RigidBody.TYPE.create();
        compound.setShape(shape);
        assertEquals(93 + 25 * 130, size(compound));

        final NetWriter writer = new NetWriter(8192);
        DynamicsCodecs.RIGID_BODY.codec().write(compound, writer);
        DynamicsCodecs.RIGID_BODY.codec().write(compound, writer);
        final RigidBody box = RigidBody.TYPE.create();
        setSample(box, 0);
        DynamicsCodecs.RIGID_BODY.codec().write(box, writer);
        final NetReader reader = new NetReader(8192);
        reader.load(writer);
        final RigidBody copy = RigidBody.TYPE.create();
        DynamicsCodecs.RIGID_BODY.codec().read(reader, copy);
        final CompoundShape kept = copy.getCompoundShape();
        assertEquals(130, kept.getPartCount());
        assertEquals(compound.getInertia(), copy.getInertia());
        DynamicsCodecs.RIGID_BODY.codec().read(reader, copy);
        assertSame(kept, copy.getCompoundShape());
        DynamicsCodecs.RIGID_BODY.codec().read(reader, copy);
        assertFalse(reader.hasFailed());
        assertTrue(copy.getConvexShape() instanceof OrientedBox);
    }

    /**
     * The angle is interpolated along the shorter arc, across {@code 0}, normalized to {@code [0, 360)}.
     */
    @Test
    void testAngleShorterArc()
    {
        final RigidBody from = RigidBody.TYPE.create();
        final RigidBody to = RigidBody.TYPE.create();
        final RigidBody out = RigidBody.TYPE.create();
        from.setAngle(350.0);
        to.setAngle(30.0);

        assertTrue(DynamicsCodecs.RIGID_BODY.codec().interpolate(from, to, 0.25, out));
        assertEquals(0.0, out.getAngle(), EPSILON);
        DynamicsCodecs.RIGID_BODY.codec().interpolate(from, to, 0.125, out);
        assertEquals(355.0, out.getAngle(), EPSILON);
        DynamicsCodecs.RIGID_BODY.codec().interpolate(to, from, 0.5, out);
        assertEquals(10.0, out.getAngle(), EPSILON);
        to.setAngle(170.0);
        from.setAngle(-10.0);
        DynamicsCodecs.RIGID_BODY.codec().interpolate(from, to, 0.5, out);
        assertEquals(80.0, out.getAngle(), EPSILON);
    }

    /**
     * Returns the number of bytes written for a body.
     *
     * @param body The body.
     * @return The bytes written.
     */
    private static int size(RigidBody body)
    {
        final NetWriter writer = new NetWriter(8192);
        DynamicsCodecs.RIGID_BODY.codec().write(body, writer);
        return writer.getSize();
    }

    /**
     * Writes an encoding value by value: the type and the kind as bytes, the shape values the kind needs, then the
     * material, the layer and the mask as {@code int} values, the flags as a byte, and the motion.
     *
     * @param writer The writer.
     * @param values The values, as in {@link #VALID}.
     */
    private static void write(NetWriter writer, double[] values)
    {
        writer.writeByte((byte) values[TYPE]);
        writer.writeByte((byte) values[KIND]);
        final int kind = (int) values[KIND];
        for (int i = KIND + 1; i <= HALF_HEIGHT; i++)
        {
            if (kind == 2 || kind == 1 && i < HALF_HEIGHT)
            {
                writer.writeDouble(values[i]);
            }
        }
        writeAfterShape(writer, values);
    }

    /**
     * Writes the values after those of the shape.
     *
     * @param writer The writer.
     * @param values The values, as in {@link #VALID}.
     */
    private static void writeAfterShape(NetWriter writer, double[] values)
    {
        for (int i = HALF_HEIGHT + 1; i < values.length; i++)
        {
            if (i == LAYER || i == MASK)
            {
                writer.writeInt((int) values[i]);
            }
            else if (i == FLAGS)
            {
                writer.writeByte((byte) values[i]);
            }
            else
            {
                writer.writeDouble(values[i]);
            }
        }
    }
}
