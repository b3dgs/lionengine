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
 * The kinds of the units and the buildings of both factions, with the values of the rules that batches 1 and 2 use
 * (ADR-0272, "Units and buildings"): the health, the speed of a unit, the footprint of a building, the price (gold,
 * wood and the time to train or to build) and the food a building provides; the armor, the damage and the sight join
 * with the batches that use them.
 *
 * <p>
 * The id of a kind names its sheet ({@code sheets/<id>.json} for a unit) and the key of its text ({@code unit.<id>},
 * {@code building.<id>}). A building of a faction is its town hall, its farm or its barracks
 * ({@link Faction#getHall()}, {@link Faction#getFarm()}, {@link Faction#getBarracks()}).
 * </p>
 */
enum Kind
{
    /** The worker of the goblins. */
    GOBLIN_DIGGER("goblin_digger", Faction.GOBLINS, 30, 1.85, 0, new Price(40, 0, 8.0), 0),
    /** The close combat soldier of the goblins, with a cleaver. */
    GOBLIN_RAIDER("goblin_raider", Faction.GOBLINS, 90, 1.6, 0, new Price(65, 15, 13.0), 0),
    /** The distant combat soldier of the goblins, with a sling. */
    GOBLIN_SLINGER("goblin_slinger", Faction.GOBLINS, 50, 1.6, 0, new Price(55, 30, 15.0), 0),
    /** The worker of the skeletons. */
    BONE_THRALL("bone_thrall", Faction.SKELETONS, 40, 1.6, 0, new Price(50, 0, 10.0), 0),
    /** The close combat soldier of the skeletons, with a sword and a shield. */
    SKELETON_GUARD("skeleton_guard", Faction.SKELETONS, 120, 1.3, 0, new Price(80, 20, 16.0), 0),
    /** The distant combat soldier of the skeletons, with a bow. */
    SKELETON_ARCHER("skeleton_archer", Faction.SKELETONS, 70, 1.3, 0, new Price(70, 40, 18.0), 0),
    /** The town hall of the goblins. */
    GREAT_HUT("great_hut", Faction.GOBLINS, 1000, 0.0, 3, new Price(340, 170, 50.0), 5),
    /** The town hall of the skeletons. */
    CRYPT("crypt", Faction.SKELETONS, 1200, 0.0, 3, new Price(400, 200, 60.0), 5),
    /** The farm of the goblins. */
    MUSHROOM_FARM("mushroom_farm", Faction.GOBLINS, 320, 0.0, 2, new Price(85, 35, 20.0), 4),
    /** The farm of the skeletons. */
    GRAVEYARD("graveyard", Faction.SKELETONS, 400, 0.0, 2, new Price(100, 40, 25.0), 4),
    /** The barracks of the goblins. */
    WAR_CAMP("war_camp", Faction.GOBLINS, 720, 0.0, 3, new Price(170, 125, 38.0), 0),
    /** The barracks of the skeletons. */
    BONE_KEEP("bone_keep", Faction.SKELETONS, 900, 0.0, 3, new Price(200, 150, 45.0), 0);

    /** Prefix of the key of the text of a unit. */
    private static final String UNIT = "unit.";
    /** Prefix of the key of the text of a building. */
    private static final String BUILDING = "building.";

    /** The id. */
    private final String id;
    /** The faction. */
    private final Faction faction;
    /** The health when whole. */
    private final int health;
    /** The speed, in meters per second; {@code 0} for a building. */
    private final double speed;
    /** The side of the footprint, in cells; {@code 0} for a unit. */
    private final int size;
    /** The price. */
    private final Price price;
    /** The food provided once complete. */
    private final int food;
    /** The key of the text. */
    private final String key;

    /**
     * Creates a kind.
     *
     * @param id The id.
     * @param faction The faction.
     * @param health The health when whole.
     * @param speed The speed, in meters per second.
     * @param size The side of the footprint, in cells, {@code 0} for a unit.
     * @param price The price.
     * @param food The food provided once complete.
     */
    Kind(String id, Faction faction, int health, double speed, int size, Price price, int food)
    {
        this.id = id;
        this.faction = faction;
        this.health = health;
        this.speed = speed;
        this.size = size;
        this.price = price;
        this.food = food;
        key = (size == 0 ? UNIT : BUILDING) + id;
    }

    /**
     * Returns the id.
     *
     * @return The id.
     */
    String getId()
    {
        return id;
    }

    /**
     * Returns the key of the text.
     *
     * @return {@code unit.<id>} or {@code building.<id>}.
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
     * Returns the side of the footprint of a building.
     *
     * @return The side, in cells; {@code 0} for a unit.
     */
    int getSize()
    {
        return size;
    }

    /**
     * Returns the gold the kind costs.
     *
     * @return The gold.
     */
    int getGold()
    {
        return price.gold();
    }

    /**
     * Returns the wood the kind costs.
     *
     * @return The wood.
     */
    int getWood()
    {
        return price.wood();
    }

    /**
     * Returns the time to train the unit, or the work to build the building (one worker).
     *
     * @return The time, in seconds.
     */
    double getTime()
    {
        return price.seconds();
    }

    /**
     * Returns the food the building provides once complete.
     *
     * @return The food, {@code 0} for a unit and the barracks.
     */
    int getFood()
    {
        return food;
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

    /**
     * Tells whether the kind is the worker of its faction.
     *
     * @return {@code true} for a worker.
     */
    boolean isWorker()
    {
        return this == faction.getWorker();
    }

    /**
     * Tells whether the kind is the town hall of its faction.
     *
     * @return {@code true} for a town hall.
     */
    boolean isHall()
    {
        return this == faction.getHall();
    }

    /**
     * Returns the frame of a complete building in the sheet of its faction: the town hall, the farm, the barracks.
     *
     * @return The frame, {@code 0} to {@code 2}.
     */
    int getFrame()
    {
        final int frame;
        if (isHall())
        {
            frame = 0;
        }
        else
        {
            frame = this == faction.getFarm() ? 1 : 2;
        }
        return frame;
    }

    /**
     * Tells whether the building trains a unit: the town hall its worker, the barracks its two soldiers.
     *
     * @param unit The unit.
     * @return {@code true} if it trains it.
     */
    boolean trains(Kind unit)
    {
        final boolean trains;
        if (isHall())
        {
            trains = unit == faction.getWorker();
        }
        else
        {
            trains = this == faction.getBarracks() && (unit == faction.getMelee() || unit == faction.getDistant());
        }
        return trains;
    }

    /**
     * Tells whether the building trains any unit.
     *
     * @return {@code true} for the town hall and the barracks.
     */
    boolean isTraining()
    {
        return isHall() || this == faction.getBarracks();
    }
}
