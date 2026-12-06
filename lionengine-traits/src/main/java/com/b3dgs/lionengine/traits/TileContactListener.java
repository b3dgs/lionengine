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
package com.b3dgs.lionengine.traits;

import com.b3dgs.lionengine.physics.Box;

/**
 * Receives the tile contacts of the push-out of a {@link CollisionSystem}: each time a solid shape or a one-way
 * platform stops an object, the side of the object and the shape that stopped it (REQ-STD-012, ADR-0136).
 *
 * <p>
 * Registered with {@link CollisionSystem#addTileContactListener(TileContactListener)} on a system created with the
 * tile storages; called synchronously on the runtime thread during the step of the system, for each pushed object in
 * the order of the push-out query (in ascending ID in a step with a solid or platform object, ADR-0210), after the
 * object was moved out of the shapes of an axis: first its X contact
 * ({@link TileSide#LEFT} or {@link TileSide#RIGHT}), then its Y contact ({@link TileSide#FLOOR} or
 * {@link TileSide#CEILING}), at most one per axis. The shape is the one the object was put against; when several shapes
 * share that bound (the seam between two tiles), the one whose center is nearest to the center of the object on the
 * other axis, the first found on a tie. A resting object that does not move into the floor reports no contact, as it
 * is not grounded (ADR-0083).
 * </p>
 *
 * <p>
 * A listener runs inside the step of the world, like a system at slot {@value CollisionSystem#SLOT}: it may read and
 * change trait data and record structural changes (applied at the flush); it must not flush or update the world, nor
 * add or remove a system. The shape is a box of the system, valid during the call only: copy it to keep it. No
 * allocation by the system per contact.
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface TileContactListener
{
    /**
     * Called when a shape stopped an object.
     *
     * @param object The object, alive.
     * @param side The side of the object that met the shape.
     * @param shape The shape, in world meters, valid during the call only.
     */
    void onTileContact(long object, TileSide side, Box shape);
}
