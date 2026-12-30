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

import com.b3dgs.lionengine.dynamics.BodyType;
import com.b3dgs.lionengine.dynamics.RigidBody;
import com.b3dgs.lionengine.dynamics.ShapeParts;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;
import com.b3dgs.lionengine.physics.Circle;
import com.b3dgs.lionengine.physics.ConvexPolygon;
import com.b3dgs.lionengine.physics.ConvexShape;
import com.b3dgs.lionengine.physics.OrientedBox;

/**
 * The standard codec of {@link RigidBody} of the optional module {@code dynamics} (REQ-MP-013, REQ-DYN-005,
 * REQ-DYN-006, ADR-0130, ADR-0221, ADR-0257, ADR-0624).
 *
 * <p>
 * Its fields, all {@code double} values exact:
 * </p>
 * <ol>
 * <li>the type, the byte of its ordinal;</li>
 * <li>the shape kind, a byte: {@code 0} none, {@code 1} a circle then its radius, {@code 2} an oriented box then its
 * half width and half height, {@code 3} a convex polygon then its vertices, {@code 4} a compound then the number of its
 * parts (a var-int) and each of them; the vertices are their number, a byte in {@code [3, 8]}, then their coordinates,
 * and a part is a byte of {@code 0}, a center and a radius for a circle, or vertices;</li>
 * <li>the density, the friction, the restitution, the linear and the angular damping and the gravity scale;</li>
 * <li>the layer and the mask, two {@code int} values;</li>
 * <li>one byte of flags: fixed rotation ({@code 1}), sensor ({@code 2}), bullet ({@code 4}), sleeping
 * ({@code 8});</li>
 * <li>the angle, the linear velocity and the angular velocity.</li>
 * </ol>
 *
 * <p>
 * 107 bytes for a box, 99 for a circle, 91 without shape, 92 and 16 per vertex for a polygon, and for a compound 92 (93
 * from 128 parts) then 25 per circle and 1 and 16 per vertex for each polygon. The vertices and the parts are those the
 * body keeps ({@link ShapeParts}), so that the body read has the same shape bit for bit. Reading sets a shape only when
 * it differs from the one of the trait, and a polygon or a compound in place, so that a steady state of these
 * allocates nothing; a kind of {@code 0} read into a trait that has a shape resets it first (the reset of
 * {@link RigidBody#TYPE}, which removes the shape), its other fields then read. The angle is
 * interpolated along the shorter arc, normalized to {@code [0, 360)} (ADR-0016); the other fields keep the older value.
 * A type or kind byte out of range, a flag byte above {@code 15}, a radius or half extent not positive and finite,
 * parts that {@link ShapeParts#apply(RigidBody)} refuses, a
 * density, friction, restitution or damping negative or not finite, a density of {@code 0} for a dynamic body, or a
 * gravity scale, an angle or a velocity not finite, is refused: the reader fails at the first group of values (the
 * shape and the type, the material and the flags, the motion) that has one, the groups before it applied.
 * </p>
 */
final class RigidBodyCodec implements TraitCodec<RigidBody>
{
    /** The types, by ordinal. */
    private static final BodyType[] TYPES = BodyType.values();
    /** No shape. */
    private static final int NONE = 0;
    /** A circle. */
    private static final int CIRCLE = 1;
    /** An oriented box. */
    private static final int BOX = 2;
    /** A convex polygon. */
    private static final int POLYGON = 3;
    /** A compound. */
    private static final int COMPOUND = 4;
    /** Values of a circle of a compound: its center and its radius. */
    private static final int CIRCLE_VALUES = 3;
    /** Fixed rotation flag. */
    private static final int FIXED = 1;
    /** Sensor flag. */
    private static final int SENSOR = 2;
    /** Bullet flag. */
    private static final int BULLET = 4;
    /** Sleeping flag. */
    private static final int SLEEPING = 8;
    /** All the flags. */
    private static final int FLAGS = FIXED | SENSOR | BULLET | SLEEPING;
    /** The instance of {@link DynamicsCodecs#RIGID_BODY}. */
    static final RigidBodyCodec INSTANCE = new RigidBodyCodec();

    /** Degrees of a full turn. */
    private static final double FULL_TURN = 360.0;
    /** Degrees of a half turn. */
    private static final double HALF_TURN = 180.0;

    /**
     * Creates the codec.
     */
    RigidBodyCodec()
    {
        super();
    }

    @Override
    public void write(RigidBody trait, NetWriter writer)
    {
        writer.writeByte((byte) trait.getType().ordinal());
        writeShape(trait, writer);
        writer.writeDouble(trait.getDensity());
        writer.writeDouble(trait.getFriction());
        writer.writeDouble(trait.getRestitution());
        writer.writeDouble(trait.getLinearDamping());
        writer.writeDouble(trait.getAngularDamping());
        writer.writeDouble(trait.getGravityScale());
        writer.writeInt(trait.getLayer());
        writer.writeInt(trait.getMask());
        writer.writeByte((byte) flags(trait));
        writer.writeDouble(trait.getAngle());
        writer.writeDouble(trait.getVelocityX());
        writer.writeDouble(trait.getVelocityY());
        writer.writeDouble(trait.getAngularVelocity());
    }

    @Override
    public void read(NetReader reader, RigidBody trait)
    {
        final int type = reader.readByte();
        final int kind = reader.readByte();
        final double first = kind == CIRCLE || kind == BOX ? reader.readDouble() : 1.0;
        final double second = kind == BOX ? reader.readDouble() : 1.0;
        if (hasParts(kind))
        {
            readParts(reader, trait, kind == COMPOUND);
        }
        final double density = reader.readDouble();
        final boolean header = isHeader(type, kind) && isFiniteAbove(first) && isFiniteAbove(second);
        if (header && isDensity(type, density) && applyShape(trait, kind, first, second))
        {
            applyType(trait, TYPES[type], density);
            readMaterial(reader, trait);
        }
        else
        {
            reader.fail();
        }
    }

    @Override
    public boolean interpolate(RigidBody from, RigidBody to, double ratio, RigidBody out)
    {
        double delta = (to.getAngle() - from.getAngle()) % FULL_TURN;
        if (delta > HALF_TURN)
        {
            delta -= FULL_TURN;
        }
        else if (delta <= -HALF_TURN)
        {
            delta += FULL_TURN;
        }
        final double angle = StandardCodecs.lerp(from.getAngle(), from.getAngle() + delta, ratio);
        out.setAngle(ratio >= 1.0 ? to.getAngle() : normalize(angle));
        return true;
    }

    /**
     * Writes the shape kind and its values.
     *
     * @param trait The body.
     * @param writer The writer.
     */
    private static void writeShape(RigidBody trait, NetWriter writer)
    {
        if (!trait.hasShape())
        {
            writer.writeByte((byte) NONE);
        }
        else if (trait.isCircle())
        {
            writer.writeByte((byte) CIRCLE);
            writer.writeDouble(trait.getCircle().getRadius());
        }
        else if (!trait.isCompound() && trait.getConvexShape() instanceof final OrientedBox box)
        {
            writer.writeByte((byte) BOX);
            writer.writeDouble(box.getHalfWidth());
            writer.writeDouble(box.getHalfHeight());
        }
        else
        {
            writeParts(ShapeParts.get(trait), writer);
        }
    }

    /**
     * Writes the kind of a polygon or a compound and its parts.
     *
     * @param parts The parts.
     * @param writer The writer.
     */
    private static void writeParts(ShapeParts parts, NetWriter writer)
    {
        if (parts.isCompound())
        {
            writer.writeByte((byte) COMPOUND);
            writer.writeVarInt(parts.getPartCount());
        }
        else
        {
            writer.writeByte((byte) POLYGON);
        }
        int index = 0;
        for (int part = 0; part < parts.getPartCount(); part++)
        {
            final int vertices = parts.getVertexCount(part);
            writer.writeByte((byte) vertices);
            final int end = index + getValueCount(vertices);
            while (index < end)
            {
                writer.writeDouble(parts.getValue(index));
                index++;
            }
        }
    }

    /**
     * Reads the parts of a polygon or a compound into those the body edits, up to the first that is not one.
     *
     * @param reader The reader.
     * @param trait The body, its shape left as it is.
     * @param compound {@code true} for a compound.
     */
    private static void readParts(NetReader reader, RigidBody trait, boolean compound)
    {
        final ShapeParts parts = ShapeParts.edit(trait);
        parts.clear(compound);
        final int count = compound ? reader.readVarInt() : 1;
        for (int part = 0; part < count && !reader.hasFailed(); part++)
        {
            final int vertices = reader.readByte();
            if (isPart(vertices, compound))
            {
                parts.addPart(vertices);
                for (int i = 0; i < getValueCount(vertices); i++)
                {
                    parts.addValue(reader.readDouble());
                }
            }
            else
            {
                reader.fail();
            }
        }
    }

    /**
     * Tells whether a kind of shape is written as parts.
     *
     * @param kind The kind byte.
     * @return {@code true} for a polygon or a compound.
     */
    private static boolean hasParts(int kind)
    {
        return kind == POLYGON || kind == COMPOUND;
    }

    /**
     * Tells whether a number of vertices is one of a part.
     *
     * @param vertices The number of vertices.
     * @param compound {@code true} for a part of a compound, which may be a circle.
     * @return {@code true} if known.
     */
    private static boolean isPart(int vertices, boolean compound)
    {
        return vertices == 0 && compound
               || vertices >= ConvexPolygon.MIN_VERTICES && vertices <= ConvexPolygon.MAX_VERTICES;
    }

    /**
     * Returns the number of values of a part.
     *
     * @param vertices The number of vertices, {@code 0} for a circle.
     * @return The number of {@code double} values.
     */
    private static int getValueCount(int vertices)
    {
        return vertices == 0 ? CIRCLE_VALUES : vertices * 2;
    }

    /**
     * Returns the flags of a body.
     *
     * @param trait The body.
     * @return The flag bits.
     */
    private static int flags(RigidBody trait)
    {
        int flags = trait.isFixedRotation() ? FIXED : 0;
        flags |= trait.isTrigger() ? SENSOR : 0;
        flags |= trait.isSwept() ? BULLET : 0;
        flags |= trait.isSleeping() ? SLEEPING : 0;
        return flags;
    }

    /**
     * Reads the material, the layer, the mask and the flags of a body, then its motion.
     *
     * @param reader The reader.
     * @param trait The body.
     */
    private static void readMaterial(NetReader reader, RigidBody trait)
    {
        final double friction = reader.readDouble();
        final double restitution = reader.readDouble();
        final double linear = reader.readDouble();
        final double angular = reader.readDouble();
        final double gravityScale = reader.readDouble();
        final int layer = reader.readInt();
        final int mask = reader.readInt();
        final int flags = reader.readByte();
        final boolean surface = StandardCodecs.isFiniteNotNegative(friction)
                                && StandardCodecs.isFiniteNotNegative(restitution);
        final boolean damping = StandardCodecs.isFiniteNotNegative(linear)
                                && StandardCodecs.isFiniteNotNegative(angular);
        final boolean known = (flags & ~FLAGS) == 0;
        if (surface && damping && known && Double.isFinite(gravityScale))
        {
            trait.setFriction(friction);
            trait.setRestitution(restitution);
            trait.setDamping(linear, angular);
            trait.setGravityScale(gravityScale);
            trait.setLayer(layer);
            trait.setMask(mask);
            trait.setFixedRotation((flags & FIXED) != 0);
            trait.setTrigger((flags & SENSOR) != 0);
            trait.setSwept((flags & BULLET) != 0);
            readMotion(reader, trait, (flags & SLEEPING) != 0);
        }
        else
        {
            reader.fail();
        }
    }

    /**
     * Reads the motion of a body.
     *
     * @param reader The reader.
     * @param trait The body.
     * @param sleeping {@code true} if the body sleeps.
     */
    private static void readMotion(NetReader reader, RigidBody trait, boolean sleeping)
    {
        final double angle = reader.readDouble();
        final double velocityX = reader.readDouble();
        final double velocityY = reader.readDouble();
        final double spin = reader.readDouble();
        final boolean linear = Double.isFinite(velocityX) && Double.isFinite(velocityY);
        if (linear && Double.isFinite(angle) && Double.isFinite(spin))
        {
            trait.setAngle(angle);
            trait.setVelocity(velocityX, velocityY);
            trait.setAngularVelocity(spin);
            trait.setSleeping(sleeping);
        }
        else
        {
            reader.fail();
        }
    }

    /**
     * Tells whether the type and the kind bytes are in their ranges.
     *
     * @param type The type byte.
     * @param kind The kind byte.
     * @return {@code true} if the type and the kind are known.
     */
    private static boolean isHeader(int type, int kind)
    {
        return type >= 0 && type < TYPES.length && kind >= NONE && kind <= COMPOUND;
    }

    /**
     * Tells whether a density is valid for a type.
     *
     * @param type The type ordinal, known.
     * @param density The density.
     * @return {@code true} if finite and positive or zero, positive for a dynamic body.
     */
    private static boolean isDensity(int type, double density)
    {
        return StandardCodecs.isFiniteNotNegative(density) && (TYPES[type] != BodyType.DYNAMIC || density > 0.0);
    }

    /**
     * Sets the type and the density of a body, in the order its checks accept.
     *
     * @param trait The body.
     * @param type The type.
     * @param density The density, positive for a dynamic body.
     */
    private static void applyType(RigidBody trait, BodyType type, double density)
    {
        if (density > 0.0)
        {
            trait.setDensity(density);
            trait.setType(type);
        }
        else
        {
            trait.setType(type);
            trait.setDensity(density);
        }
    }

    /**
     * Sets the shape read when it differs from the one of the body, or resets a body that has a shape when none is
     * read.
     *
     * @param trait The body.
     * @param kind The shape kind.
     * @param first The radius or the half width.
     * @param second The half height.
     * @return {@code true} if set, {@code false} if the parts read are refused, the shape left unchanged.
     */
    private static boolean applyShape(RigidBody trait, int kind, double first, double second)
    {
        boolean applied = true;
        if (hasParts(kind))
        {
            applied = ShapeParts.apply(trait);
        }
        else if (kind == NONE && trait.hasShape())
        {
            RigidBody.TYPE.reset(trait);
        }
        else if (kind == CIRCLE && !isCircle(trait, first))
        {
            trait.setShape(new Circle(0.0, 0.0, first));
        }
        else if (kind == BOX && !isBox(trait, first, second))
        {
            trait.setShape(new OrientedBox(0.0, 0.0, first, second, 0.0));
        }
        return applied;
    }

    /**
     * Tells whether a body is a circle of a radius.
     *
     * @param trait The body.
     * @param radius The radius.
     * @return {@code true} if its shape is that circle.
     */
    private static boolean isCircle(RigidBody trait, double radius)
    {
        return trait.hasShape() && trait.isCircle() && same(trait.getCircle().getRadius(), radius);
    }

    /**
     * Tells whether a body is an oriented box of half extents.
     *
     * @param trait The body.
     * @param halfWidth The half width.
     * @param halfHeight The half height.
     * @return {@code true} if its shape is that box.
     */
    private static boolean isBox(RigidBody trait, double halfWidth, double halfHeight)
    {
        final boolean convex = trait.hasShape() && !trait.isCircle() && !trait.isCompound();
        final ConvexShape shape = convex ? trait.getConvexShape() : null;
        return shape instanceof final OrientedBox box
               && same(box.getHalfWidth(), halfWidth)
               && same(box.getHalfHeight(), halfHeight);
    }

    /**
     * Tells whether two values are the same.
     *
     * @param a The first value.
     * @param b The second value.
     * @return {@code true} if equal, bit for bit.
     */
    private static boolean same(double a, double b)
    {
        return Double.compare(a, b) == 0;
    }

    /**
     * Tells whether a value is above zero and finite.
     *
     * @param value The value.
     * @return {@code true} if in {@code (0, +inf)}.
     */
    private static boolean isFiniteAbove(double value)
    {
        return value > 0.0 && value < Double.POSITIVE_INFINITY;
    }

    /**
     * Normalizes an angle to {@code [0, 360)} (ADR-0016).
     *
     * @param degrees The angle, in degrees, finite.
     * @return The same direction in {@code [0, 360)}.
     */
    private static double normalize(double degrees)
    {
        double normalized = degrees % FULL_TURN;
        if (normalized < 0.0)
        {
            normalized += FULL_TURN;
        }
        return normalized >= FULL_TURN ? 0.0 : normalized;
    }
}
