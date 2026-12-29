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
package com.b3dgs.lionengine.editor.view.level;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelCells;
import com.b3dgs.lionengine.level.LevelGrid;
import com.b3dgs.lionengine.tilemap.TileHeights;
import com.b3dgs.lionengine.tilemap.TileStagger;

/**
 * Tests of {@link CellSnap}: half a tile on a square grid, the centers of every cell on the others.
 */
final class CellSnapTest
{
    /** Tolerance of the positions. */
    private static final double DELTA = 1.0e-9;

    /**
     * Creates a level.
     *
     * @param grid The grid.
     * @return The level, of 4 by 3 cells of 2 meters.
     */
    private static Level level(LevelGrid grid)
    {
        return new Level(4, 3, 2.0, List.of(), null, null, grid);
    }

    /**
     * Creates the test.
     */
    CellSnapTest()
    {
        super();
    }

    /**
     * A square grid snaps to half a tile, on each axis.
     */
    @Test
    void testSquare()
    {
        final CellSnap snap = new CellSnap(level(LevelGrid.SQUARE));
        assertEquals(1.0, snap.toX(1.4));
        assertEquals(2.0, snap.toY(1.6));
        assertEquals(-1.0, snap.toDistanceX(-0.6));
        assertEquals(0.0, snap.toDistanceY(0.4));
    }

    /**
     * The center of each cell is kept, and found from a position near it; a distance between two centers is kept;
     * the heights of the ground do not change them.
     */
    @Test
    void testCenters()
    {
        for (final LevelGrid grid : List.of(LevelGrid.isometric(64, 32),
                                            LevelGrid.hexagonal(64, 56, 28, TileStagger.ODD_ROWS),
                                            LevelGrid.hexagonal(56, 64, 28, TileStagger.EVEN_COLUMNS)))
        {
            final Level level = level(grid);
            final LevelCells cells = new LevelCells(level);
            final int[] steps = new int[12];
            steps[0] = 3;
            final TileHeights heights = new TileHeights(4, 3, 7, steps);
            final CellSnap snap = new CellSnap(new Level(4, 3, 2.0, List.of(), null, null, grid, heights));
            for (int cell = 0; cell < 12; cell++)
            {
                final double x = cells.getCenterX(cell % 4, cell / 4);
                final double y = cells.getCenterY(cell % 4, cell / 4);
                assertEquals(x, snap.toX(x + 0.1), DELTA);
                assertEquals(y, snap.toY(y - 0.1), DELTA);
                assertEquals(x - cells.getCenterX(0, 0), snap.toDistanceX(x - cells.getCenterX(0, 0)), DELTA);
                assertEquals(y - cells.getCenterY(0, 0), snap.toDistanceY(y - cells.getCenterY(0, 0)), DELTA);
            }
        }
    }
}
