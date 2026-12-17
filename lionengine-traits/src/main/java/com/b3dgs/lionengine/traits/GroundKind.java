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
 * The kind of the floor a foot stands on, told by a {@link GroundProbe} (REQ-STD-023, ADR-0423).
 *
 * @since 11.0.0
 */
public enum GroundKind
{
    /** No floor found under the foot. */
    NONE,
    /** The top of a solid shape, for example a solid tile. */
    SOLID,
    /** The top of a one-way platform. */
    PLATFORM,
    /** The solid top side of a sided cell. */
    SIDE,
    /** The floor of a slope. */
    SLOPE
}
