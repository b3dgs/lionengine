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
package com.b3dgs.lionengine.showcase.reef;

import com.b3dgs.lionengine.ecs.TraitType;

/**
 * Trait of a jelly, the hunter of the puffers: its index, which gives its color and how the computer hunts with it, its
 * mode, the time left before it leaves the house, and the tile for which the computer last chose its wish. Reset
 * state: index {@code 0}, at home, released at once, no choice made.
 */
final class Hunter
{
    /** Trait type. */
    static final TraitType<Hunter> TYPE = new TraitType<>()
    {
        @Override
        public Hunter create()
        {
            return new Hunter();
        }

        @Override
        public void reset(Hunter trait)
        {
            trait.index = 0;
            trait.mode = HunterMode.HOME;
            trait.release = 0.0;
            trait.decided = Maze.NONE;
        }
    };

    /** Index, from {@code 0}. */
    private int index;
    /** Mode. */
    private HunterMode mode = HunterMode.HOME;
    /** Time left before it leaves the house, in seconds. */
    private double release;
    /** Tile for which the wish was chosen, {@link Maze#NONE} to choose again. */
    private int decided = Maze.NONE;

    /**
     * Creates the trait in its reset state.
     */
    Hunter()
    {
        super();
    }

    /**
     * Returns the index.
     *
     * @return The index, from {@code 0}: its color and how the computer hunts with it.
     */
    int getIndex()
    {
        return index;
    }

    /**
     * Sets the index.
     *
     * @param index The index, from {@code 0}.
     */
    void setIndex(int index)
    {
        this.index = index;
    }

    /**
     * Returns the mode.
     *
     * @return The mode.
     */
    HunterMode getMode()
    {
        return mode;
    }

    /**
     * Sets the mode; the wish will be chosen again.
     *
     * @param mode The mode.
     */
    void setMode(HunterMode mode)
    {
        this.mode = mode;
        decided = Maze.NONE;
    }

    /**
     * Returns the time left before it leaves the house.
     *
     * @return The time, in seconds.
     */
    double getRelease()
    {
        return release;
    }

    /**
     * Sets the time left before it leaves the house.
     *
     * @param release The time, in seconds.
     */
    void setRelease(double release)
    {
        this.release = release;
    }

    /**
     * Returns the tile for which the wish was chosen.
     *
     * @return The tile, {@link Maze#NONE} to choose again.
     */
    int getDecided()
    {
        return decided;
    }

    /**
     * Sets the tile for which the wish was chosen.
     *
     * @param decided The tile, {@link Maze#NONE} to choose again.
     */
    void setDecided(int decided)
    {
        this.decided = decided;
    }
}
