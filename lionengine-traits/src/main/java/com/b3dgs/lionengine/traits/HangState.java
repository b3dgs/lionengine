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
 * The state of a {@link Hanger}, written by {@link HangSystem} (REQ-STD-024, ADR-0426, ADR-0444).
 *
 * @since 11.0.0
 */
public enum HangState
{
    /** Holding no line: moved by its velocity, and catching a line it falls past. */
    FREE,
    /** Holding a line with its hands: not moved vertically, moved along the line when its kind allows it. */
    HANGING,
    /**
     * Climbing up onto the line held, or down from the line stood on ({@link Hanger#isDescending()}): not moved until
     * the end of its climb, then standing on the line, or hanging from it.
     */
    CLIMBING
}
