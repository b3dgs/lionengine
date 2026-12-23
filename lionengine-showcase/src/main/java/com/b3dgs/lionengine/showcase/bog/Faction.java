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
 * The two factions of the marsh (real-time-strategy.md, "Sides, units and buildings"): the goblins of the bog town,
 * cheaper, faster and frailer, and the skeletons of the barrow, slower and tougher, each with its own look, voices and
 * names. Both sides of a match may take the same faction: their team colors tell them apart.
 *
 * @since 11.0.0
 */
public enum Faction
{
    /** The goblins. */
    GOBLINS("faction.goblins"),
    /** The skeletons. */
    SKELETONS("faction.skeletons");

    /** Key of the text of its name. */
    private final String key;

    /**
     * Creates a faction.
     *
     * @param key The key of the text of its name.
     */
    Faction(String key)
    {
        this.key = key;
    }

    /**
     * Returns the key of the text of its name.
     *
     * @return The key, such as {@code faction.goblins}.
     */
    public String getKey()
    {
        return key;
    }

    /**
     * Returns its worker.
     *
     * @return The goblin digger or the bone thrall.
     */
    public Kind getWorker()
    {
        return this == GOBLINS ? Kind.GOBLIN_DIGGER : Kind.BONE_THRALL;
    }

    /**
     * Returns its town hall.
     *
     * @return The great hut or the crypt.
     */
    public Kind getHall()
    {
        return this == GOBLINS ? Kind.GREAT_HUT : Kind.CRYPT;
    }

    /**
     * Returns the farm of the faction.
     *
     * @return The mushroom farm or the graveyard.
     */
    public Kind getFarm()
    {
        return this == GOBLINS ? Kind.MUSHROOM_FARM : Kind.GRAVEYARD;
    }

    /**
     * Returns the barracks of the faction.
     *
     * @return The war camp or the bone keep.
     */
    public Kind getBarracks()
    {
        return this == GOBLINS ? Kind.WAR_CAMP : Kind.BONE_KEEP;
    }

    /**
     * Returns the close combat soldier of the faction.
     *
     * @return The raider or the guard.
     */
    public Kind getMelee()
    {
        return this == GOBLINS ? Kind.GOBLIN_RAIDER : Kind.SKELETON_GUARD;
    }

    /**
     * Returns the distant combat soldier of the faction.
     *
     * @return The slinger or the archer.
     */
    public Kind getDistant()
    {
        return this == GOBLINS ? Kind.GOBLIN_SLINGER : Kind.SKELETON_ARCHER;
    }

    /**
     * Returns the other faction.
     *
     * @return The skeletons for the goblins, the goblins for the skeletons.
     */
    public Faction getOther()
    {
        return this == GOBLINS ? SKELETONS : GOBLINS;
    }
}
