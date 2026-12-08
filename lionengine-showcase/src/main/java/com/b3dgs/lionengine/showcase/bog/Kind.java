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
 * The kinds of the units and the buildings of both factions, with the values of the rules that batch 1 uses (ADR-0272,
 * "Units and buildings"): the health, the speed of a unit and the footprint of a building; the costs, the times, the
 * armor, the damage and the sight join with the batches that use them.
 *
 * <p>
 * The id of a kind names its sheet ({@code sheets/<id>.json} for a unit) and the key of its text ({@code unit.<id>},
 * {@code building.<id>}).
 * </p>
 */
enum Kind
{
    /** The worker of the goblins. */
    GOBLIN_DIGGER("goblin_digger", Faction.GOBLINS, 30, 1.85, 0),
    /** The close combat soldier of the goblins, with a cleaver. */
    GOBLIN_RAIDER("goblin_raider", Faction.GOBLINS, 90, 1.6, 0),
    /** The distant combat soldier of the goblins, with a sling. */
    GOBLIN_SLINGER("goblin_slinger", Faction.GOBLINS, 50, 1.6, 0),
    /** The worker of the skeletons. */
    BONE_THRALL("bone_thrall", Faction.SKELETONS, 40, 1.6, 0),
    /** The close combat soldier of the skeletons, with a sword and a shield. */
    SKELETON_GUARD("skeleton_guard", Faction.SKELETONS, 120, 1.3, 0),
    /** The distant combat soldier of the skeletons, with a bow. */
    SKELETON_ARCHER("skeleton_archer", Faction.SKELETONS, 70, 1.3, 0),
    /** The town hall of the goblins. */
    GREAT_HUT("great_hut", Faction.GOBLINS, 1000, 0.0, 3),
    /** The town hall of the skeletons. */
    CRYPT("crypt", Faction.SKELETONS, 1200, 0.0, 3);

    /** Start of the key of the text of a unit. */
    private static final String UNIT = "unit.";
    /** Start of the key of the text of a building. */
    private static final String BUILDING = "building.";

    /** The id. */
    private final String id;
    /** The faction. */
    private final Faction faction;
    /** The health when whole. */
    private final int health;
    /** The speed of a unit, in meters per second. */
    private final double speed;
    /** The side of the square footprint of a building, in cells; {@code 0} for a unit. */
    private final int size;
    /** The key of the text of its name. */
    private final String key;

    /**
     * Creates a kind.
     *
     * @param id The id.
     * @param faction The faction.
     * @param health The health when whole.
     * @param speed The speed of a unit, in meters per second.
     * @param size The side of the footprint of a building, in cells; {@code 0} for a unit.
     */
    Kind(String id, Faction faction, int health, double speed, int size)
    {
        this.id = id;
        this.faction = faction;
        this.health = health;
        this.speed = speed;
        this.size = size;
        key = (size == 0 ? UNIT : BUILDING) + id;
    }

    /**
     * Returns the id.
     *
     * @return The id, such as {@code goblin_digger}.
     */
    String getId()
    {
        return id;
    }

    /**
     * Returns the key of the text of its name.
     *
     * @return The key, such as {@code unit.goblin_digger}.
     */
    String getKey()
    {
        return key;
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
     * Returns the health when whole.
     *
     * @return The health.
     */
    int getHealth()
    {
        return health;
    }

    /**
     * Returns the speed of a unit.
     *
     * @return The speed, in meters per second; {@code 0} for a building.
     */
    double getSpeed()
    {
        return speed;
    }

    /**
     * Returns the side of the square footprint of a building.
     *
     * @return The side, in cells; {@code 0} for a unit.
     */
    int getSize()
    {
        return size;
    }

    /**
     * Tells whether the kind is a unit.
     *
     * @return {@code true} for a unit, {@code false} for a building.
     */
    boolean isUnit()
    {
        return size == 0;
    }
}
