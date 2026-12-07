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
 * The collision role of an object: what it does to the other objects in the push-out of {@link CollisionSystem}
 * (REQ-STD-016, REQ-STD-017, ADR-0210, ADR-0220).
 *
 * <p>
 * A role acts only in a collision system created with the storages of {@link Movable} and {@link Jumpable} (its tile
 * push-out), and between the objects whose layers and masks accept each other ({@link Collidable#getMask()}); a
 * trigger never blocks and is never blocked, whatever its role. In definition files, the {@code role} parameter of
 * {@code lionengine:collidable} names a role in lower case ({@code "none"}, {@code "solid"}, {@code "platform"},
 * {@code "pushable"}).
 * </p>
 *
 * @since 11.0.0
 */
public enum CollisionRole
{
    /**
     * The default: an object detected and reported, never blocking another one. With a {@link Movable}, a non-trigger
     * object is a mover: it is pushed out of the solid tiles, lands on the platforms and is blocked by the solid and
     * platform objects.
     */
    NONE,
    /**
     * A solid object: blocks the movers from every side, like a solid tile, and is never moved by the collision; when
     * it moves, it carries the movers standing on it and pushes the movers in its way (a wall, a door, a lift).
     */
    SOLID,
    /**
     * A one-way solid object: blocks only a mover moving down whose bottom was at or above its top at the previous
     * positions (the rule of the platform tiles, ADR-0132), never on X nor from below; when it moves, it carries the
     * movers standing on it and, moving up, lifts the movers it meets from above (a moving plank).
     */
    PLATFORM,
    /**
     * A pushable object: with a {@link Movable}, a mover that the other movers do not cross. A mover of role {@link
     * #NONE} walking into it on X pushes it, itself blocked by the solid tiles, the solid objects, the other pushables
     * and the other movers of role {@link #NONE} (no chain), and stands on it or bumps under it on Y; another pushable
     * blocks it like a solid object. It is carried, pushed and crushed by the solid and platform objects like any mover
     * (a crate). Without a {@link Movable} it does nothing.
     */
    PUSHABLE
}
