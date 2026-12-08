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
 * The trait of a building (ADR-0272, "World, steps and orders"): its kind, its side, its health and the bottom-left
 * cell of its square footprint, which blocks the paths. Batch 1 has the town halls, complete from the start;
 * construction, training and the rally point join with batch 2.
 */
final class Building
{
    /** Type of the trait. */
    static final TraitType<Building> TYPE = new TraitType<>()
    {
        @Override
        public Building create()
        {
            return new Building();
        }

        @Override
        public void reset(Building trait)
        {
            trait.raise(Kind.GREAT_HUT, 0, 0, 0);
        }
    };

    /** The kind. */
    private Kind kind = Kind.GREAT_HUT;
    /** The side, {@code 1} or {@code 2}. */
    private int side;
    /** The health. */
    private int health;
    /** The column of the bottom-left cell of its footprint. */
    private int cellX;
    /** The row of the bottom-left cell of its footprint. */
    private int cellY;

    /**
     * Creates a building trait in its reset state.
     */
    Building()
    {
        super();
    }

    /**
     * Gives the building its kind, side and place, whole.
     *
     * @param kind The kind.
     * @param side The side, {@code 1} or {@code 2}.
     * @param x The column of the bottom-left cell of its footprint.
     * @param y The row of the bottom-left cell of its footprint.
     */
    void raise(Kind kind, int side, int x, int y)
    {
        this.kind = kind;
        this.side = side;
        health = kind.getHealth();
        cellX = x;
        cellY = y;
    }

    /**
     * Returns the kind.
     *
     * @return The kind.
     */
    Kind getKind()
    {
        return kind;
    }

    /**
     * Returns the side.
     *
     * @return {@code 1} or {@code 2}.
     */
    int getSide()
    {
        return side;
    }

    /**
     * Returns the health.
     *
     * @return The health.
     */
    int getHealth()
    {
        return health;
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
