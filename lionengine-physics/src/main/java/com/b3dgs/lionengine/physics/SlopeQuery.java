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
 * The slope-query contract: finds the floor slopes of a static collision provider whose box overlaps an area
 * (REQ-MAP-014, ADR-0021, ADR-0229, ADR-0240).
 *
 * <p>
 * The companion of {@link ShapeQuery} for the slopes, with the same rules: implemented by a provider of static
 * slopes, first the tile map of {@code tilemap} ({@code map::querySlopes}, its slope cells placed in the world by its
 * origin and tile size in meters), and called by a collision system of {@code traits}, the two meeting through this
 * interface only (ADR-0021). A slope is a floor only ({@link Slope}): the collision decides how a mover meets its
 * surface. Every implementation binds the contract suite {@code SlopeQueryContract} of the {@code physics} test JAR
 * (ADR-0045).
 * </p>
 *
 * <p>
 * Hot path: called for each colliding object at each step, so it allocates nothing. The caller provides the result
 * slopes and keeps them; the query writes into them and keeps no reference to them or to the area.
 * </p>
 *
 * <p>
 * Called on the runtime thread only, in the update phase. One abstract method, so a lambda is a query.
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface SlopeQuery
{
    /**
     * Finds the slopes whose box overlaps an area, by the test of {@link Slope#overlaps(Box)} (a slope whose box only
     * touches the area by an edge or a corner is not found, wherever its surface is).
     *
     * <p>
     * The first {@code min(count, results.length)} slopes of {@code results} receive the found slopes, in an order
     * that depends only on the content of the provider and the area (row by row for a tile map); the others are left
     * unchanged. The count is returned even when it exceeds the buffer, so the caller can grow the buffer and query
     * again.
     * </p>
     *
     * @param area The queried area, in world meters, read only and not kept.
     * @param results The slopes receiving the found slopes, none {@code null} up to the written count, not kept.
     * @return The number of slopes whose box overlaps the area, possibly greater than {@code results.length}.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    int query(Box area, Slope[] results);
}
