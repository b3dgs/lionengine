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
 * Trait of an object played by a player: the {@link PilotSystem} turns the player's keys into its wish. An object
 * without it is played by the computer. Reset state: player {@code 0}.
 */
final class Pilot
{
    /** Trait type. */
    static final TraitType<Pilot> TYPE = new TraitType<>()
    {
        @Override
        public Pilot create()
        {
            return new Pilot();
        }

        @Override
        public void reset(Pilot trait)
        {
            trait.player = 0;
        }
    };

    /** Player, {@code 0} or {@code 1}. */
    private int player;

    /**
     * Creates the trait in its reset state.
     */
    Pilot()
    {
        super();
    }

    /**
     * Returns the player.
     *
     * @return The player, {@code 0} or {@code 1}.
     */
    int getPlayer()
    {
        return player;
    }

    /**
     * Sets the player.
     *
     * @param player The player, {@code 0} or {@code 1}.
     */
    void setPlayer(int player)
    {
        this.player = player;
    }
}
