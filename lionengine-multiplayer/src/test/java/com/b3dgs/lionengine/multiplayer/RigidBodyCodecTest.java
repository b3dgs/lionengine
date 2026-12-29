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
 * ADR-0257), and checks the polygon, the angle interpolated along the shorter arc and the sizes.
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
        {TYPE, 3}, {TYPE, -1}, {KIND, 4}, {KIND, -1}, {2, 0.0}, {HALF_HEIGHT, Double.NaN}, {4, -1.0}, {4, 0.0},
        {5, -1.0}, {6, Double.POSITIVE_INFINITY}, {7, -1.0}, {8, Double.NaN}, {9, Double.NaN}, {FLAGS, 16},
        {13, Double.POSITIVE_INFINITY}, {14, Double.NaN}, {15, Double.NEGATIVE_INFINITY}, {16, Double.NaN}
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
        return 5;
    }

    @Override
    protected void setSample(RigidBody trait, int index)
    {
        if (index % 2 == 0)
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
        trait.setAngle(80.0 * index);
        trait.setVelocity(0.5 * index, -0.25 * index);
        trait.setAngularVelocity(15.0 * index);
        trait.setSleeping(index == 2);
    }

    @Override
    protected void setMoved(RigidBody from, RigidBody to)
    {
        if (from.isCircle())
        {
            to.setShape(from.getCircle());
        }
        else
        {
            to.setShape(from.getConvexShape());
        }
        to.setDensity(from.getDensity());
        to.setType(from.getType());
        to.setFriction(from.getFriction());
        to.setRestitution(from.getRestitution());
        to.setDamping(from.getLinearDamping(), from.getAngularDamping());
        to.setGravityScale(from.getGravityScale());
        to.setLayer(from.getLayer());
        to.setMask(from.getMask());
        to.setFixedRotation(from.isFixedRotation());
        to.setTrigger(from.isTrigger());
        to.setSwept(from.isSwept());
        to.setAngle((from.getAngle() + 30.0) % 360.0);
        to.setVelocity(from.getVelocityX(), from.getVelocityY());
        to.setAngularVelocity(from.getAngularVelocity());
        to.setSleeping(from.isSleeping());
    }

    @Override
    protected int getInvalidCount()
    {
        return INVALID.length;
    }

    @Override
    protected void writeInvalid(NetWriter writer, int index)
    {
        final double[] values = VALID.clone();
        values[(int) INVALID[index][0]] = INVALID[index][1];
        write(writer, values);
    }

    /**
     * A box, a circle and a body without shape have their documented sizes; a polygon is written without its
     * vertices and keeps the shape of the body it is read into.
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
        assertEquals(91, size(polygon));

        final NetWriter writer = new NetWriter(128);
        DynamicsCodecs.RIGID_BODY.codec().write(polygon, writer);
        final NetReader reader = new NetReader(128);
        reader.load(writer);
        DynamicsCodecs.RIGID_BODY.codec().read(reader, box);
        assertFalse(reader.hasFailed());
        assertFalse(box.isCircle());
        assertTrue(box.getConvexShape() instanceof OrientedBox);
        assertEquals(polygon.getDensity(), box.getDensity());
    }

    /**
     * A compound is written without its shapes, and a body that has one keeps it or takes the box it reads.
     */
    @Test
    void testCompound()
    {
        final CompoundShape shape = new CompoundShape();
        shape.add(new Circle(0.0, 0.0, 1.0));
        shape.add(new Circle(3.0, 0.0, 1.0));
        final RigidBody compound = RigidBody.TYPE.create();
        compound.setShape(shape);
        assertEquals(91, size(compound));

        final NetWriter writer = new NetWriter(256);
        DynamicsCodecs.RIGID_BODY.codec().write(compound, writer);
        final RigidBody box = RigidBody.TYPE.create();
        setSample(box, 0);
        DynamicsCodecs.RIGID_BODY.codec().write(box, writer);
        final NetReader reader = new NetReader(256);
        reader.load(writer);
        DynamicsCodecs.RIGID_BODY.codec().read(reader, compound);
        assertTrue(compound.isCompound());
        DynamicsCodecs.RIGID_BODY.codec().read(reader, compound);
        assertFalse(reader.hasFailed());
        assertTrue(compound.getConvexShape() instanceof OrientedBox);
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
        final NetWriter writer = new NetWriter(128);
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
        for (int i = KIND + 1; i < values.length; i++)
        {
            final boolean skipped = i <= HALF_HEIGHT && (kind == 1 && i == HALF_HEIGHT || kind != 1 && kind != 2);
            if (i == LAYER || i == MASK)
            {
                writer.writeInt((int) values[i]);
            }
            else if (i == FLAGS)
            {
                writer.writeByte((byte) values[i]);
            }
            else if (!skipped)
            {
                writer.writeDouble(values[i]);
            }
        }
    }
}
