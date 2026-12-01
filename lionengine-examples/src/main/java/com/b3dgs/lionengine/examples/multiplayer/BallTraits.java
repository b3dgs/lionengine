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
package com.b3dgs.lionengine.examples.multiplayer;

import com.b3dgs.lionengine.multiplayer.ReplicatedTrait;
import com.b3dgs.lionengine.multiplayer.ReplicatedTypeFactory;
import com.b3dgs.lionengine.multiplayer.ReplicationSchema;
import com.b3dgs.lionengine.multiplayer.ReplicationSchemaBuilder;
import com.b3dgs.lionengine.multiplayer.TraitCodec;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The replication schema of {@link ReplicationExample}: the position and the velocity of a ball, each with its codec,
 * and the object type of the balls (REQ-MP-005, ADR-0113).
 *
 * <p>
 * Both programs build the schema with {@link #schema(ReplicatedTypeFactory)}, each with the factory of its side, so
 * that the ids and the order, hence the hash checked at join, are the same. The codecs write the {@code double}
 * values exactly and refuse a value that is not finite with {@link NetReader#fail()}.
 * </p>
 *
 * @since 11.0.0
 */
public final class BallTraits
{
    /** The object type of the balls. */
    public static final String BALL = "demo:ball";
    /** The position of a ball: {@code x} and {@code y}, in meters. */
    public static final ReplicatedTrait<Transformable> POSITION = new ReplicatedTrait<>("demo:position",
                                                                                         Transformable.TYPE,
                                                                                         new PositionCodec());
    /** The velocity of a ball, in meters per second. */
    public static final ReplicatedTrait<Movable> VELOCITY = new ReplicatedTrait<>("demo:velocity",
                                                                                  Movable.TYPE,
                                                                                  new VelocityCodec());

    /**
     * Builds the schema of one side.
     *
     * @param factory The factory of the balls on this side.
     * @return The schema.
     */
    public static ReplicationSchema schema(ReplicatedTypeFactory factory)
    {
        return new ReplicationSchemaBuilder().addTrait(POSITION)
                                             .addTrait(VELOCITY)
                                             .addObjectType(BALL, factory)
                                             .build();
    }

    /**
     * Private constructor.
     */
    private BallTraits()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Codec of the position: two exact {@code double} values, interpolated linearly.
     */
    private static final class PositionCodec implements TraitCodec<Transformable>
    {
        /**
         * Creates the codec.
         */
        PositionCodec()
        {
            super();
        }

        @Override
        public void write(Transformable trait, NetWriter writer)
        {
            writer.writeDouble(trait.getX());
            writer.writeDouble(trait.getY());
        }

        @Override
        public void read(NetReader reader, Transformable trait)
        {
            final double x = reader.readDouble();
            final double y = reader.readDouble();
            if (Double.isFinite(x) && Double.isFinite(y))
            {
                trait.setPosition(x, y);
            }
            else
            {
                reader.fail();
            }
        }

        @Override
        public boolean interpolate(Transformable from, Transformable to, double ratio, Transformable out)
        {
            out.setPosition(from.getX() + (to.getX() - from.getX()) * ratio,
                            from.getY() + (to.getY() - from.getY()) * ratio);
            return true;
        }
    }

    /**
     * Codec of the velocity: two exact {@code double} values.
     */
    private static final class VelocityCodec implements TraitCodec<Movable>
    {
        /**
         * Creates the codec.
         */
        VelocityCodec()
        {
            super();
        }

        @Override
        public void write(Movable trait, NetWriter writer)
        {
            writer.writeDouble(trait.getVelocityX());
            writer.writeDouble(trait.getVelocityY());
        }

        @Override
        public void read(NetReader reader, Movable trait)
        {
            final double velocityX = reader.readDouble();
            final double velocityY = reader.readDouble();
            if (Double.isFinite(velocityX) && Double.isFinite(velocityY))
            {
                trait.setVelocity(velocityX, velocityY);
            }
            else
            {
                reader.fail();
            }
        }
    }
}
