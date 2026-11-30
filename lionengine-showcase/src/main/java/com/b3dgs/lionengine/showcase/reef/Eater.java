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
 * Trait of a puffer, the eater of pearls: its colors and the jellies it ate during the current power of a sea star,
 * which doubles the points of the next one. Reset state: colors {@code 0}, no jelly eaten.
 */
final class Eater
{
    /** Trait type. */
    static final TraitType<Eater> TYPE = new TraitType<>()
    {
        @Override
        public Eater create()
        {
            return new Eater();
        }

        @Override
        public void reset(Eater trait)
        {
            trait.colors = 0;
            trait.chain = 0;
        }
    };

    /** Colors: {@code 0} yellow, {@code 1} green. */
    private int colors;
    /** Jellies eaten during the current power. */
    private int chain;

    /**
     * Creates the trait in its reset state.
     */
    Eater()
    {
        super();
    }

    /**
     * Returns the colors.
     *
     * @return {@code 0} yellow, {@code 1} green.
     */
    int getColors()
    {
        return colors;
    }

    /**
     * Sets the colors.
     *
     * @param colors {@code 0} yellow, {@code 1} green.
     */
    void setColors(int colors)
    {
        this.colors = colors;
    }

    /**
     * Returns the jellies eaten during the current power.
     *
     * @return The number of jellies.
     */
    int getChain()
    {
        return chain;
    }

    /**
     * Sets the jellies eaten during the current power.
     *
     * @param chain The number of jellies.
     */
    void setChain(int chain)
    {
        this.chain = chain;
    }
}
