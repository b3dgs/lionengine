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

/**
 * The replicated traits of the optional module {@code dynamics} with their standard codec, apart from
 * {@link StandardCodecs} so that a game that does not use {@code dynamics} neither needs nor ships it (REQ-MP-013,
 * ADR-0257, ADR-0466, ADR-0624).
 *
 * <p>
 * A game that names this class depends on {@code dynamics} itself: {@code multiplayer} declares it as an optional
 * dependency. The rules are those of {@link StandardCodecs}: exact values, refused with
 * {@link com.b3dgs.lionengine.network.NetReader#fail()} when the trait refuses them, a stateless codec that allocates
 * nothing, shared by every world and both sides.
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
 * <td>{@link #RIGID_BODY}</td>
 * <td>type, shape (the radius of a circle, the half extents of a box, the vertices of a polygon, or the circles and the
 * polygons of a compound), density, friction,
 * restitution, linear and angular damping, gravity scale, layer, mask, then one byte of flags: fixed rotation, sensor,
 * bullet, sleeping; angle, velocity, angular velocity</td>
 * <td>107 (box), 99 (circle), 91 (none), 156 (polygon of 4 vertices), 222 (compound of 2 of them)</td>
 * <td>angle, along the shorter arc</td>
 * </tr>
 * </table>
 *
 * @since 11.0.0
 */
public final class DynamicsCodecs
{
    /**
     * The {@link RigidBody}: type, shape, material, layer, mask, flags, angle and velocities, the angle interpolated
     * (ADR-0257). Its id is the one of the trait in the object definition files.
     */
    public static final ReplicatedTrait<RigidBody> RIGID_BODY = new ReplicatedTrait<>(RigidBody.ID,
                                                                                      RigidBody.TYPE,
                                                                                      RigidBodyCodec.INSTANCE);

    /**
     * Private constructor.
     */
    private DynamicsCodecs()
    {
        throw new UnsupportedOperationException();
    }
}
