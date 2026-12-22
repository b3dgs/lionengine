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
package com.b3dgs.lionengine.physics;

/**
 * The shapes of a tile map that act on the moving objects, read as one: its solid shapes ({@link ShapeQuery}), its
 * one-way platforms, its slopes and its cells solid on some of their sides only (REQ-MAP-008, REQ-MAP-009, REQ-MAP-021,
 * REQ-STD-018, ADR-0463).
 *
 * <p>
 * A tile map implements it, so a game gives its map to a collision system in one call, whatever its tiles. A game that
 * composes several maps, or has shapes of its own, implements {@link #query(Box, Box[])} and the kinds it has; the
 * others answer {@code 0}, no shape. A cell is of one kind: a shape found by one method is found by no other.
 * </p>
 *
 * <p>
 * Every method follows the contract of {@link ShapeQuery}: the shapes overlapping the area strictly, written into the
 * results the caller owns, the number of shapes found returned even when it exceeds their length, an order that depends
 * only on the shapes and the area, and no allocation. Units: meters. Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public interface TileShapes extends ShapeQuery
{
    /**
     * Finds the one-way platforms overlapping an area: they hold what falls onto their top only.
     *
     * @param area The area, in meters.
     * @param results The boxes receiving the platforms, not {@code null}, its elements neither; possibly empty.
     * @return The number of platforms overlapping the area, possibly more than the length of {@code results}; {@code 0}
     *         by default.
     */
    default int queryPlatforms(Box area, Box[] results)
    {
        return 0;
    }

    /**
     * Finds the floor slopes overlapping an area ({@link SlopeQuery#query(Box, Slope[])}).
     *
     * @param area The area, in meters.
     * @param results The slopes receiving those found, not {@code null}, its elements neither; possibly empty.
     * @return The number of slopes overlapping the area, possibly more than the length of {@code results}; {@code 0} by
     *         default.
     */
    default int querySlopes(Box area, Slope[] results)
    {
        return 0;
    }

    /**
     * Finds the cells solid on some of their sides only overlapping an area ({@link SideQuery#query(Box, SidedBox[])}).
     *
     * @param area The area, in meters.
     * @param results The cells receiving those found, not {@code null}, its elements neither; possibly empty.
     * @return The number of cells overlapping the area, possibly more than the length of {@code results}; {@code 0} by
     *         default.
     */
    default int querySides(Box area, SidedBox[] results)
    {
        return 0;
    }
}
