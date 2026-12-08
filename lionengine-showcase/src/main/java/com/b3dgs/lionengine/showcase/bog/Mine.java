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
package com.b3dgs.lionengine.showcase.bog;

import com.b3dgs.lionengine.ecs.TraitType;

/**
 * The trait of a gold mine, neutral (ADR-0272, "Units and buildings"): the gold left in it and the bottom-left cell
 * of its footprint of {@value #SIZE} by {@value #SIZE} cells, which blocks the paths. The workers that go in join with
 * batch 2.
 */
final class Mine
{
    /** Type of the trait. */
    static final TraitType<Mine> TYPE = new TraitType<>()
    {
        @Override
        public Mine create()
        {
            return new Mine();
        }

        @Override
        public void reset(Mine trait)
        {
            trait.open(0, 0, 0);
        }
    };

    /** Side of the footprint, in cells. */
    static final int SIZE = 3;

    /** The gold left. */
    private int gold;
    /** The column of the bottom-left cell of its footprint. */
    private int cellX;
    /** The row of the bottom-left cell of its footprint. */
    private int cellY;

    /**
     * Creates a mine trait in its reset state.
     */
    Mine()
    {
        super();
    }

    /**
     * Gives the mine its place and its gold.
     *
     * @param x The column of the bottom-left cell of its footprint.
     * @param y The row of the bottom-left cell of its footprint.
     * @param amount The gold in it.
     */
    void open(int x, int y, int amount)
    {
        cellX = x;
        cellY = y;
        gold = amount;
    }

    /**
     * Returns the gold left.
     *
     * @return The gold.
     */
    int getGold()
    {
        return gold;
    }

    /**
     * Returns the column of the bottom-left cell of its footprint.
     *
     * @return The column.
     */
    int getCellX()
    {
        return cellX;
    }

    /**
     * Returns the row of the bottom-left cell of its footprint.
     *
     * @return The row.
     */
    int getCellY()
    {
        return cellY;
    }
}
