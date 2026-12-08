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
package com.b3dgs.lionengine.pathfinding;

/**
 * The result of a call of {@link GridPathFinder#search(CostGrid, int, int, GoalArea, int, GridPath)} or
 * {@link GridPathFinder#resume()} (REQ-PATH-003, ADR-0272, ADR-0274).
 *
 * @since 11.0.0
 */
public enum SearchResult
{
    /** A cheapest path to the nearest goal cell was written into the path. */
    FOUND,
    /**
     * No goal cell can be reached and the closest reachable cell is on: a cheapest path to the reached cell nearest the
     * area was written into the path, possibly the start alone.
     */
    PARTIAL,
    /** No goal cell can be reached and the closest reachable cell is off: the path was emptied. */
    NONE,
    /**
     * The call closed as many cells as its budget before the search ended: the search is kept for
     * {@link GridPathFinder#resume()}, and the path is unchanged until the end.
     */
    IN_PROGRESS
}
