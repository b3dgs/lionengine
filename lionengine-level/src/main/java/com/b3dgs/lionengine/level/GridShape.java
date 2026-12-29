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
package com.b3dgs.lionengine.level;

/**
 * The shape of the cells of a level (REQ-MAP-028, ADR-0612); its member in a level file is its name.
 *
 * @since 11.0.0
 */
public enum GridShape
{
    /** Square cells in rows and columns: the shape of a level file that gives none. */
    SQUARE,
    /** Diamonds, the rows and the columns going up to the right and to the left. */
    ISOMETRIC,
    /** Hexagons or staggered diamonds, one row or one column out of two shifted by half a cell. */
    HEXAGONAL
}
