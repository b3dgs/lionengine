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

/**
 * How a {@link RigidBody} moves (REQ-DYN-001, ADR-0221, ADR-0225).
 *
 * @since 11.0.0
 */
public enum BodyType
{
    /** Never moves and has an infinite mass: a floor, a wall; its velocities are ignored. */
    STATIC,
    /**
     * Moved by the velocities the game sets, with an infinite mass: forces, gravity and contacts do not change it, and
     * it pushes the dynamic bodies it meets.
     */
    KINEMATIC,
    /** Moved by gravity, forces, impulses and contacts, with the mass and inertia of its shape and density. */
    DYNAMIC;
}
