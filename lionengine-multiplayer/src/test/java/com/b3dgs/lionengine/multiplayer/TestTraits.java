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

import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.Gravity;
import com.b3dgs.lionengine.traits.Jumpable;
import com.b3dgs.lionengine.traits.Lifetime;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The replicated traits of the tests: one codec per standard trait of {@code traits}, writing every value it can set
 * exactly, refusing invalid values with {@link NetReader#fail()} (the codecs of the engine are those of
 * {@code StandardCodecs}).
 */
final class TestTraits
{
    /** Position and size. */
    static final ReplicatedTrait<Transformable> TRANSFORM = new ReplicatedTrait<>("test:transform",
                                                                                  Transformable.TYPE,
                                                                                  new TransformCodec());
    /** Velocity and speed limit. */
    static final ReplicatedTrait<Movable> MOVE = new ReplicatedTrait<>("test:move", Movable.TYPE, new MoveCodec());
    /** Gravity. */
    static final ReplicatedTrait<Gravity> GRAVITY = new ReplicatedTrait<>("test:gravity",
                                                                          Gravity.TYPE,
                                                                          new GravityCodec());
    /** Jump settings and state. */
    static final ReplicatedTrait<Jumpable> JUMP = new ReplicatedTrait<>("test:jump", Jumpable.TYPE, new JumpCodec());
    /** Collision box and filter. */
    static final ReplicatedTrait<Collidable> COLLIDE = new ReplicatedTrait<>("test:collide",
                                                                             Collidable.TYPE,
                                                                             new CollideCodec());
    /** Remaining lifetime. */
    static final ReplicatedTrait<Lifetime> LIFETIME = new ReplicatedTrait<>("test:lifetime",
                                                                            Lifetime.TYPE,
                                                                            new LifetimeCodec());
    /** Object type of the tests, built by its factory. */
    static final String BALL = "test:ball";
    /** Second object type of the tests. */
    static final String CRATE = "test:crate";

    /**
     * Returns a builder holding the six traits in order.
     *
     * @return The builder.
     */
    static ReplicationSchemaBuilder traits()
    {
        return new ReplicationSchemaBuilder().addTrait(TRANSFORM)
                                             .addTrait(MOVE)
                                             .addTrait(GRAVITY)
                                             .addTrait(JUMP)
                                             .addTrait(COLLIDE)
                                             .addTrait(LIFETIME);
    }

    /**
     * Tells whether a value is not negative and not a number.
     *
     * @param value The value.
     * @return {@code true} if valid for a size, a speed limit or a duration.
     */
    static boolean isNotNegative(double value)
    {
        return value >= 0.0;
    }

    /**
     * Private constructor.
     */
    private TestTraits()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Codec of {@link Transformable}: position, previous position and size.
     */
    private static final class TransformCodec implements TraitCodec<Transformable>
    {
        @Override
        public void write(Transformable trait, NetWriter writer)
        {
            writer.writeDouble(trait.getX());
            writer.writeDouble(trait.getY());
            writer.writeDouble(trait.getPreviousX());
            writer.writeDouble(trait.getPreviousY());
            writer.writeDouble(trait.getWidth());
            writer.writeDouble(trait.getHeight());
        }

        @Override
        public void read(NetReader reader, Transformable trait)
        {
            trait.setPosition(reader.readDouble(), reader.readDouble());
            trait.setPreviousPosition(reader.readDouble(), reader.readDouble());
            trait.setSize(reader.readDouble(), reader.readDouble());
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
     * Codec of {@link Movable}: velocity and speed limit.
     */
    private static final class MoveCodec implements TraitCodec<Movable>
    {
        @Override
        public void write(Movable trait, NetWriter writer)
        {
            writer.writeDouble(trait.getVelocityX());
            writer.writeDouble(trait.getVelocityY());
            writer.writeDouble(trait.getMaxSpeed());
        }

        @Override
        public void read(NetReader reader, Movable trait)
        {
            trait.setVelocity(reader.readDouble(), reader.readDouble());
            final double maxSpeed = reader.readDouble();
            if (isNotNegative(maxSpeed))
            {
                trait.setMaxSpeed(maxSpeed);
            }
            else
            {
                reader.fail();
            }
        }
    }

    /**
     * Codec of {@link Gravity}: acceleration and terminal velocity.
     */
    private static final class GravityCodec implements TraitCodec<Gravity>
    {
        @Override
        public void write(Gravity trait, NetWriter writer)
        {
            writer.writeDouble(trait.getAcceleration());
            writer.writeDouble(trait.getTerminalVelocity());
        }

        @Override
        public void read(NetReader reader, Gravity trait)
        {
            trait.setAcceleration(reader.readDouble());
            final double terminal = reader.readDouble();
            if (isNotNegative(terminal))
            {
                trait.setTerminalVelocity(terminal);
            }
            else
            {
                reader.fail();
            }
        }
    }

    /**
     * Codec of {@link Jumpable}: the settings and the flags the game sets.
     */
    private static final class JumpCodec implements TraitCodec<Jumpable>
    {
        @Override
        public void write(Jumpable trait, NetWriter writer)
        {
            writer.writeDouble(trait.getImpulse());
            writer.writeDouble(trait.getCoyoteTime());
            writer.writeDouble(trait.getJumpBuffer());
            writer.writeDouble(trait.getCutFactor());
            writer.writeBoolean(trait.isGrounded());
            writer.writeBoolean(trait.isJumpHeld());
            writer.writeBoolean(trait.isVariableHeight());
        }

        @Override
        public void read(NetReader reader, Jumpable trait)
        {
            final double impulse = reader.readDouble();
            final double coyote = reader.readDouble();
            final double buffer = reader.readDouble();
            final double cut = reader.readDouble();
            trait.setGrounded(reader.readBoolean());
            trait.setJumpHeld(reader.readBoolean());
            trait.setVariableHeight(reader.readBoolean());
            if (isFiniteNotNegative(impulse) && isFiniteNotNegative(coyote) && isFiniteNotNegative(buffer) && cut <= 1.0)
            {
                trait.setImpulse(impulse);
                trait.setCoyoteTime(coyote);
                trait.setJumpBuffer(buffer);
                trait.setCutFactor(cut);
            }
            else
            {
                reader.fail();
            }
        }

        /**
         * Tells whether a value is finite and not negative.
         *
         * @param value The value.
         * @return {@code true} if valid.
         */
        private static boolean isFiniteNotNegative(double value)
        {
            return isNotNegative(value) && Double.isFinite(value);
        }
    }

    /**
     * Codec of {@link Collidable}: size, offset, layer, mask and trigger flag.
     */
    private static final class CollideCodec implements TraitCodec<Collidable>
    {
        @Override
        public void write(Collidable trait, NetWriter writer)
        {
            writer.writeDouble(trait.getWidth());
            writer.writeDouble(trait.getHeight());
            writer.writeDouble(trait.getOffsetX());
            writer.writeDouble(trait.getOffsetY());
            writer.writeInt(trait.getLayer());
            writer.writeInt(trait.getMask());
            writer.writeBoolean(trait.isTrigger());
        }

        @Override
        public void read(NetReader reader, Collidable trait)
        {
            final double width = reader.readDouble();
            final double height = reader.readDouble();
            final double offsetX = reader.readDouble();
            final double offsetY = reader.readDouble();
            trait.setLayer(reader.readInt());
            trait.setMask(reader.readInt());
            trait.setTrigger(reader.readBoolean());
            if (Double.isFinite(width + height + offsetX + offsetY) && isNotNegative(width) && isNotNegative(height))
            {
                trait.setSize(width, height);
                trait.setOffset(offsetX, offsetY);
            }
            else
            {
                reader.fail();
            }
        }
    }

    /**
     * Codec of {@link Lifetime}: remaining duration.
     */
    private static final class LifetimeCodec implements TraitCodec<Lifetime>
    {
        @Override
        public void write(Lifetime trait, NetWriter writer)
        {
            writer.writeDouble(trait.getDuration());
        }

        @Override
        public void read(NetReader reader, Lifetime trait)
        {
            final double duration = reader.readDouble();
            if (isNotNegative(duration))
            {
                trait.setDuration(duration);
            }
            else
            {
                reader.fail();
            }
        }
    }
}
