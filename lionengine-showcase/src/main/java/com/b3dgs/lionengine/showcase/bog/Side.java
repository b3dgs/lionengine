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

/**
 * A side of a match (ADR-0272, "Sides"): its number by slot, {@code 1} (crimson) or {@code 2} (azure), its faction
 * and its resources, game state that later batches extend (food, statistics, defeat).
 */
final class Side
{
    /** Gold of a side at the start. */
    static final int START_GOLD = 500;
    /** Wood of a side at the start. */
    static final int START_WOOD = 300;
    /** Number of sides of a match. */
    static final int COUNT = 2;

    /** The number of the side, {@code 1} or {@code 2}. */
    private final int number;
    /** The faction. */
    private final Faction faction;
    /** The gold. */
    private final int gold;
    /** The wood. */
    private final int wood;

    /**
     * Creates a side with the resources of a start.
     *
     * @param number The number of the side, {@code 1} or {@code 2}.
     * @param faction The faction.
     */
    Side(int number, Faction faction)
    {
        this.number = number;
        this.faction = faction;
        gold = START_GOLD;
        wood = START_WOOD;
    }

    /**
     * Returns the number of the side.
     *
     * @return {@code 1} or {@code 2}.
     */
    int getNumber()
    {
        return number;
    }

    /**
     * Returns the faction.
     *
     * @return The faction.
     */
    Faction getFaction()
    {
        return faction;
    }

    /**
     * Returns the gold.
     *
     * @return The gold.
     */
    int getGold()
    {
        return gold;
    }

    /**
     * Returns the wood.
     *
     * @return The wood.
     */
    int getWood()
    {
        return wood;
    }
}
