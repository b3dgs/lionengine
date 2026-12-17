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
 * The mark-query contract: gives the marks of the cells of a static provider, a mask of 32 marks per cell, the mark
 * {@code n} the bit {@code 1 << n} (REQ-MAP-023, ADR-0021, ADR-0423).
 *
 * <p>
 * The engine gives marks no meaning: a game names them (hurts, kills, breaks, a rope, a climbing edge) and reads them.
 * Implemented first by the marks of a tile map of {@code tilemap} ({@code TileMarks}, its cells placed in the world by
 * the origin and the tile size of its map), and read by the ground probe of {@code traits}; the two meet through this
 * interface only (ADR-0021). A cell is the box of the grid of the provider; a point on the edge between two cells is in
 * the cell on its right and above it, the cells being half-open ({@code [min, max)} on each axis). Every implementation
 * binds the contract suite {@code MarkQueryContract} of the {@code physics} test JAR (ADR-0045).
 * </p>
 *
 * <p>
 * Hot path: called at each step, so it allocates nothing. The caller provides the result boxes and keeps them; the
 * query writes into them and keeps no reference to them or to the area. Called on the runtime thread only, in the
 * update phase.
 * </p>
 *
 * @since 11.0.0
 */
public interface MarkQuery
{
    /**
     * Returns the marks of the cell holding a point.
     *
     * @param x The horizontal coordinate of the point, in world meters.
     * @param y The vertical coordinate of the point, in world meters.
     * @return The mask of the marks of the cell, {@code 0} for a point outside the cells or not a number.
     */
    int getMarks(double x, double y);

    /**
     * Finds the cells overlapping an area, by the strict test of {@link Box#overlaps(Box)}, whose marks meet a mask
     * (at least one mark of the mask).
     *
     * <p>
     * The first {@code min(count, results.length)} boxes of {@code results} receive the boxes of the found cells, rows
     * from the bottom up, each from the left; the others are left unchanged. The count is returned even when it exceeds
     * the buffer, so the caller can grow the buffer and query again.
     * </p>
     *
     * @param area The queried area, in world meters, read only and not kept.
     * @param mask The marks looked for, {@code 0} finding nothing.
     * @param results The boxes receiving the found cells, none {@code null} up to the written count, not kept.
     * @return The number of cells found, possibly greater than {@code results.length}.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    int query(Box area, int mask, Box[] results);
}
