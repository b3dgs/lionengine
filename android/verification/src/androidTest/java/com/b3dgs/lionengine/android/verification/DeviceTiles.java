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
package com.b3dgs.lionengine.android.verification;

import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.ShapeQuery;
import com.b3dgs.lionengine.physics.SideQuery;
import com.b3dgs.lionengine.physics.SidedBox;
import com.b3dgs.lionengine.physics.Slope;
import com.b3dgs.lionengine.physics.SlopeQuery;
import com.b3dgs.lionengine.physics.TileShapes;

/**
 * The tiles of the device tests of the collision, composed of one query per kind, as {@code ComposedTiles} of the JVM
 * tests of {@code lionengine-physics} (ADR-0463).
 */
final class DeviceTiles implements TileShapes
{
    /** The solid shapes. */
    private final ShapeQuery solids;
    /** The one-way platforms, {@code null} for none. */
    private final ShapeQuery platforms;
    /** The slopes, {@code null} for none. */
    private final SlopeQuery slopes;
    /** The sided cells, {@code null} for none. */
    private final SideQuery sides;

    /**
     * Creates the tiles.
     *
     * @param solids The solid shapes.
     * @param platforms The one-way platforms, {@code null} for none.
     * @param slopes The slopes, {@code null} for none.
     * @param sides The sided cells, {@code null} for none.
     */
    DeviceTiles(ShapeQuery solids, ShapeQuery platforms, SlopeQuery slopes, SideQuery sides)
    {
        this.solids = solids;
        this.platforms = platforms;
        this.slopes = slopes;
        this.sides = sides;
    }

    @Override
    public int query(Box area, Box[] results)
    {
        return solids.query(area, results);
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
