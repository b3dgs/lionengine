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
package com.b3dgs.lionengine.dynamics;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.BoxListQuery;
import com.b3dgs.lionengine.physics.ComposedTiles;
import com.b3dgs.lionengine.physics.Slope;
import com.b3dgs.lionengine.physics.SlopeListQuery;
import com.b3dgs.lionengine.physics.TileShapes;

/**
 * Tiles of 1 m for the tests: a floor whose top is {@code y = 0} up to {@code x = 0}, slopes that rise to the right,
 * then a plateau.
 */
final class Hill
{
    /** Height of the plateau, in meters. */
    static final int HEIGHT = 4;
    /** Length of the floor and of the plateau, in meters. */
    static final int LENGTH = 30;

    /** The solid tiles. */
    private final List<Box> solids = new ArrayList<>();
    /** The slopes. */
    private final List<Slope> slopes = new ArrayList<>();
    /** Where the plateau begins, in meters. */
    private final int crest;

    /**
     * Creates the hill.
     *
     * @param gradient The rise over the run of the slopes, its inverse or itself a whole number.
     */
    Hill(double gradient)
    {
        super();

        crest = (int) Math.round(HEIGHT / gradient);
        for (int x = -LENGTH; x < 0; x++)
        {
            solids.add(new Box(x + 0.5, -0.5, 1.0, 1.0));
        }
        for (int x = 0; x < crest; x++)
        {
            addColumn(x, x * gradient, (x + 1) * gradient);
        }
        for (int x = crest; x < crest + LENGTH; x++)
        {
            fill(x, HEIGHT);
        }
    }

    /**
     * Returns where the plateau begins.
     *
     * @return The horizontal coordinate, in meters.
     */
    int getCrest()
    {
        return crest;
    }

    /**
     * Returns the tiles.
     *
     * @return The solid tiles and the slopes.
     */
    TileShapes toTiles()
    {
        return new ComposedTiles(new BoxListQuery(solids.toArray(new Box[0])),
                                 null,
                                 new SlopeListQuery(slopes.toArray(new Slope[0])),
                                 null);
    }

    /**
     * Adds a column of the slope.
     *
     * @param x The left of the column.
     * @param left The height of the surface at the left.
     * @param right The height of the surface at the right.
     */
    private void addColumn(int x, double left, double right)
    {
        final int bottom = (int) Math.floor(left);
        fill(x, bottom);
        for (int y = bottom; y < right; y++)
        {
            slopes.add(new Slope(x + 0.5, y + 0.5, 1.0, 1.0, left - y, right - y));
        }
    }

    /**
     * Adds solid tiles from the bottom of the floor.
     *
     * @param x The left of the column.
     * @param top The top of the column.
     */
    private void fill(int x, int top)
    {
        for (int y = -1; y < top; y++)
        {
            solids.add(new Box(x + 0.5, y + 0.5, 1.0, 1.0));
        }
    }
}
