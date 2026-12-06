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

/**
 * Receives the contacts of the movers with the solid and platform objects in the push-out of a
 * {@link CollisionSystem}, and the movers crushed by them (REQ-STD-016, ADR-0210).
 *
 * <p>
 * Registered with {@link CollisionSystem#addSolidContactListener(SolidContactListener)} on a system created with the
 * tile storages; called synchronously on the runtime thread during the step of the system:
 * </p>
 * <ul>
 * <li>{@link #onSolidContact(long, long, TileSide)} when a moving solid or platform object pushes or lifts a mover
 * (the side of the mover that it touches: a wall moving right pushes the left side, a platform moving up lifts the
 * floor side), then when a solid or platform object stops a mover in its own resolution, at most one contact per axis,
 * the object whose center is nearest to the center of the mover on the other axis (the lower ID on a tie); a contact
 * below grounds the {@link Jumpable} of the mover, as a tile floor does;</li>
 * <li>{@link #onCrushed(long, long)} once per step for a mover that a solid or platform object pushed or carried during
 * the step and that still overlaps a solid tile or a solid object at the end of its resolution: it stays where it is,
 * the game decides (hurt, kill or move it).</li>
 * </ul>
 *
 * <p>
 * A listener runs inside the step of the world, like a system at slot {@value CollisionSystem#SLOT}: it may read and
 * change trait data and record structural changes (applied at the flush); it must not flush or update the world, nor
 * add or remove a system. No allocation by the system per contact. Both methods do nothing by default.
 * </p>
 *
 * @since 11.0.0
 */
public interface SolidContactListener
{
    /**
     * Called when a solid or platform object pushed, lifted or stopped a mover.
     *
     * @param object The mover, alive.
     * @param solid The solid or platform object, alive.
     * @param side The side of the mover that touches the object.
     */
    default void onSolidContact(long object, long solid, TileSide side)
    {
        // Nothing by default
    }

    /**
     * Called when a mover pushed or carried by a solid or platform object during the step still overlaps a solid
     * tile or a solid object at the end of its resolution.
     *
     * @param object The crushed mover, alive.
     * @param solid The last solid or platform object that pushed or carried it during the step, alive.
     */
    default void onCrushed(long object, long solid)
    {
        // Nothing by default
    }
}
