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
 * Tile shapes composed of one query per kind, each optional, for the tests of the collision (ADR-0463).
 *
 * @param solids The solid shapes, {@code null} for none.
 * @param platforms The one-way platforms, {@code null} for none.
 * @param slopes The slopes, {@code null} for none.
 * @param sides The sided cells, {@code null} for none.
 */
public record ComposedTiles(ShapeQuery solids, ShapeQuery platforms, SlopeQuery slopes, SideQuery sides)
                           implements
                           TileShapes
{
    /**
     * Creates tiles with solid shapes and platforms only.
     *
     * @param solids The solid shapes, {@code null} for none.
     * @param platforms The one-way platforms, {@code null} for none.
     */
    public ComposedTiles(ShapeQuery solids, ShapeQuery platforms)
    {
        this(solids, platforms, null, null);
    }

    @Override
    public int query(Box area, Box[] results)
    {
        return solids == null ? 0 : solids.query(area, results);
    }

    @Override
    public int queryPlatforms(Box area, Box[] results)
    {
        return platforms == null ? 0 : platforms.query(area, results);
    }

    @Override
    public int querySlopes(Box area, Slope[] results)
    {
        return slopes == null ? 0 : slopes.query(area, results);
    }

    @Override
    public int querySides(Box area, SidedBox[] results)
    {
        return sides == null ? 0 : sides.query(area, results);
    }
}
