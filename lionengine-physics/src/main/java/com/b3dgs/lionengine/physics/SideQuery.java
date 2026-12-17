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
 * The side-query contract: finds the sided cells of a static collision provider whose box overlaps an area
 * (REQ-MAP-021, ADR-0021, ADR-0423).
 *
 * <p>
 * The companion of {@link ShapeQuery} and {@link SlopeQuery} for the cells solid on some sides only, with the same
 * rules: implemented by a provider of static cells, first the tile map of {@code tilemap} ({@code map::querySides}, its
 * sided cells placed in the world by its origin and tile size in meters, their sides after the orientation of the
 * cell), and called by a collision system of {@code traits}, the two meeting through this interface only (ADR-0021). A
 * sided cell blocks a mover crossing one of its solid sides from outside ({@link SidedBox}): the collision decides how.
 * Every implementation binds the contract suite {@code SideQueryContract} of the {@code physics} test JAR (ADR-0045).
 * </p>
 *
 * <p>
 * Hot path: called for each colliding object at each step, so it allocates nothing. The caller provides the result
 * boxes and keeps them; the query writes into them and keeps no reference to them or to the area.
 * </p>
 *
 * <p>
 * Called on the runtime thread only, in the update phase. One abstract method, so a lambda is a query.
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface SideQuery
{
    /**
     * Finds the sided cells whose box overlaps an area, by the test of {@link SidedBox#overlaps(Box)} (a cell whose box
     * only touches the area by an edge or a corner is not found).
     *
     * <p>
     * The first {@code min(count, results.length)} boxes of {@code results} receive the found cells with their sides,
     * in an order that depends only on the content of the provider and the area (rows from the bottom up, each from
     * the left, for a tile map); the others are left unchanged. The count is returned even when it exceeds the buffer,
     * so the caller can grow the buffer and query again.
     * </p>
     *
     * @param area The queried area, in world meters, read only and not kept.
     * @param results The boxes receiving the found cells, none {@code null} up to the written count, not kept.
     * @return The number of sided cells whose box overlaps the area, possibly greater than {@code results.length}.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    int query(Box area, SidedBox[] results);
}
