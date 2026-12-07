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

import com.b3dgs.lionengine.dynamics.RigidBody;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.Gravity;
import com.b3dgs.lionengine.traits.Jumpable;
import com.b3dgs.lionengine.traits.Lifetime;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The replicated traits of the standard traits of {@code traits} and of the {@link RigidBody} of {@code dynamics},
 * each with its standard codec (REQ-MP-013, ADR-0038, ADR-0130, ADR-0256).
 *
 * <p>
 * A game adds the ones it replicates to its schema with {@link ReplicationSchemaBuilder#addTrait(ReplicatedTrait)}, in
 * its own order and among its own traits, on both sides. The ids are those of the standard traits in the object
 * definition files ({@code lionengine:transformable} to {@code lionengine:lifetime}, and
 * {@code lionengine:rigid-body}). Every codec writes each
 * {@code double} exactly ({@link com.b3dgs.lionengine.network.NetWriter#writeDouble(double)}, 8 bytes), so that a proxy
 * holds the server values exactly and a prediction compares exactly; a value its trait refuses, or a value its trait
 * documents as finite that is not, is refused with {@link com.b3dgs.lionengine.network.NetReader#fail()}.
 * </p>
 *
 * <table>
 * <caption>Fields written, in order</caption>
 * <tr>
 * <th>Trait</th>
 * <th>Fields</th>
 * <th>Bytes</th>
 * <th>Interpolated</th>
 * </tr>
 * <tr>
 * <td>{@link #TRANSFORMABLE}</td>
 * <td>position, previous position, size</td>
 * <td>48</td>
 * <td>position and previous position, linearly</td>
 * </tr>
 * <tr>
 * <td>{@link #MOVABLE}</td>
 * <td>velocity, maximum speed</td>
 * <td>24</td>
 * <td>no</td>
 * </tr>
 * <tr>
 * <td>{@link #GRAVITY}</td>
 * <td>acceleration, terminal velocity</td>
 * <td>16</td>
 * <td>no</td>
 * </tr>
 * <tr>
 * <td>{@link #JUMPABLE}</td>
 * <td>impulse, coyote time, jump buffer, cut factor, then one byte of flags: variable height, grounded, jump held</td>
 * <td>33</td>
 * <td>no</td>
 * </tr>
 * <tr>
 * <td>{@link #COLLIDABLE}</td>
 * <td>size, offset, layer, mask, trigger</td>
 * <td>41</td>
 * <td>no</td>
 * </tr>
 * <tr>
 * <td>{@link #LIFETIME}</td>
 * <td>remaining duration</td>
 * <td>8</td>
 * <td>no</td>
 * </tr>
 * <tr>
 * <td>{@link #RIGID_BODY}</td>
 * <td>type, shape (the radius of a circle or the half extents of a box; a polygon not replicated), density, friction,
 * restitution, linear and angular damping, gravity scale, layer, mask, then one byte of flags: fixed rotation, sensor,
 * bullet, sleeping; angle, velocity, angular velocity</td>
 * <td>107 (box), 99 (circle), 91</td>
 * <td>angle, along the shorter arc</td>
 * </tr>
 * </table>
 *
 * <p>
 * The previous position of a {@link Transformable} is replicated so that rendering interpolates a proxy between the
 * steps with the loop's {@code alpha} as it does a local object, and a corrected predicted object gets the server's
 * previous position too. A {@link Jumpable} carries what its public setters reach: its jump state counted down by
 * {@link com.b3dgs.lionengine.traits.JumpSystem} (coyote and buffer time remaining, the jump held at the previous step,
 * a jump to cut) is not replicated, so that a correction during a coyote or buffer window replays with the client's own
 * countdowns. Interpolating codecs give {@code from} at a ratio of {@code 0} and {@code to} at {@code 1} exactly; the
 * fields they do not interpolate keep the older value.
 * </p>
 *
 * <p>
 * The codecs are stateless and shared by every world and both sides; they allocate nothing.
 * </p>
 *
 * @since 11.0.0
 */
public final class StandardCodecs
{
    /** The {@link Transformable}: position, previous position and size, the positions interpolated linearly. */
    public static final ReplicatedTrait<Transformable> TRANSFORMABLE = new ReplicatedTrait<>("lionengine:transformable",
                                                                                             Transformable.TYPE,
                                                                                             new TransformableCodec());
    /** The {@link Movable}: velocity and maximum speed. */
    public static final ReplicatedTrait<Movable> MOVABLE = new ReplicatedTrait<>("lionengine:movable",
                                                                                 Movable.TYPE,
                                                                                 new MovableCodec());
    /** The {@link Gravity}: acceleration and terminal velocity. */
    public static final ReplicatedTrait<Gravity> GRAVITY = new ReplicatedTrait<>("lionengine:gravity",
                                                                                 Gravity.TYPE,
                                                                                 new GravityCodec());
    /** The {@link Jumpable}: its settings, the grounded flag and the jump held flag. */
    public static final ReplicatedTrait<Jumpable> JUMPABLE = new ReplicatedTrait<>("lionengine:jumpable",
                                                                                   Jumpable.TYPE,
                                                                                   new JumpableCodec());
    /** The {@link Collidable}: size, offset, layer, mask and trigger flag. */
    public static final ReplicatedTrait<Collidable> COLLIDABLE = new ReplicatedTrait<>("lionengine:collidable",
                                                                                       Collidable.TYPE,
                                                                                       new CollidableCodec());
    /** The {@link Lifetime}: the remaining duration. */
    public static final ReplicatedTrait<Lifetime> LIFETIME = new ReplicatedTrait<>("lionengine:lifetime",
                                                                                   Lifetime.TYPE,
                                                                                   new LifetimeCodec());
    /**
     * The {@link RigidBody} of the optional module {@code dynamics}: type, shape, material, layer, mask, flags, angle
     * and velocities, the angle interpolated (ADR-0256).
     */
    public static final ReplicatedTrait<RigidBody> RIGID_BODY = new ReplicatedTrait<>("lionengine:rigid-body",
                                                                                      RigidBody.TYPE,
                                                                                      RigidBodyCodec.INSTANCE);

    /**
     * Interpolates linearly between two values, exactly at the endpoints.
     *
     * @param from The value at {@code 0}.
     * @param to The value at {@code 1}.
     * @param ratio The ratio, in {@code [0, 1]}.
     * @return {@code from} at {@code 0} or below, {@code to} at {@code 1} or above, else
     *         {@code from + (to - from) * ratio}.
     */
    static double lerp(double from, double to, double ratio)
    {
        final double value;
        if (ratio <= 0.0)
        {
            value = from;
        }
        else if (ratio >= 1.0)
        {
            value = to;
        }
        else
        {
            value = from + (to - from) * ratio;
        }
        return value;
    }

    /**
     * Tells whether a value is positive or zero, infinity included.
     *
     * @param value The value.
     * @return {@code true} if not negative and not a number.
     */
    static boolean isPositive(double value)
    {
        return value >= 0.0;
    }

    /**
     * Tells whether a value is finite and positive or zero.
     *
     * @param value The value.
     * @return {@code true} if in {@code [0, +inf)}.
     */
    static boolean isFinitePositive(double value)
    {
        return value >= 0.0 && value < Double.POSITIVE_INFINITY;
    }

    /**
     * Private constructor.
     */
    private StandardCodecs()
    {
        throw new UnsupportedOperationException();
    }
}
