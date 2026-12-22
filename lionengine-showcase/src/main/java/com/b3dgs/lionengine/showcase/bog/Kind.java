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
 * The kinds of the units and the buildings of both factions, with the values of the rules (ADR-0272, "Units and
 * buildings"; ADR-0286; the speeds 1.5 times and the times 0.8 times those of the page, ADR-0314): the speed of a
 * unit, the footprint of a building, the price (gold, wood and the time to train or to build), the food a building
 * provides, and the values in a fight ({@link Arms}: health, armor, damage, time of an attack, range and sight).
 *
 * <p>
 * The id of a kind names its sheet ({@code sheets/<id>.json} for a unit) and the key of its text ({@code unit.<id>},
 * {@code building.<id>}). A building of a faction is its town hall, its farm or its barracks
 * ({@link Faction#getHall()}, {@link Faction#getFarm()}, {@link Faction#getBarracks()}).
 * </p>
 *
 * @since 11.0.0
 */
public enum Kind
{
    /** The worker of the goblins. */
    GOBLIN_DIGGER("goblin_digger",
                  Faction.GOBLINS,
                  2.775,
                  0,
                  new Price(40, 0, 6.4),
                  0,
                  new Arms(30, 0, 3, 1.0, 0.9, 4)),
    /** The close combat soldier of the goblins, with a cleaver. */
    GOBLIN_RAIDER("goblin_raider",
                  Faction.GOBLINS,
                  2.4,
                  0,
                  new Price(65, 15, 10.4),
                  0,
                  new Arms(85, 1, 9, 1.0, 0.9, 5)),
    /** The distant combat soldier of the goblins, with a sling. */
    GOBLIN_SLINGER("goblin_slinger",
                   Faction.GOBLINS,
                   2.4,
                   0,
                   new Price(55, 30, 12.0),
                   0,
                   new Arms(50, 0, 7, 1.3, 4.85, 6)),
    /** The worker of the skeletons. */
    BONE_THRALL("bone_thrall", Faction.SKELETONS, 2.4, 0, new Price(50, 0, 8.0), 0, new Arms(40, 0, 3, 1.0, 0.9, 4)),
    /** The close combat soldier of the skeletons, with a sword and a shield. */
    SKELETON_GUARD("skeleton_guard",
                   Faction.SKELETONS,
                   1.95,
                   0,
                   new Price(80, 20, 12.8),
                   0,
                   new Arms(120, 2, 10, 1.2, 0.9, 5)),
    /** The distant combat soldier of the skeletons, with a bow. */
    SKELETON_ARCHER("skeleton_archer",
                    Faction.SKELETONS,
                    1.95,
                    0,
                    new Price(70, 40, 14.4),
                    0,
                    new Arms(70, 1, 8, 1.5, 5.0, 6)),
    /** The town hall of the goblins. */
    GREAT_HUT("great_hut", Faction.GOBLINS, 0.0, 3, new Price(340, 170, 40.0), 5, Arms.wall(1000, 2, 6)),
    /** The town hall of the skeletons. */
    CRYPT("crypt", Faction.SKELETONS, 0.0, 3, new Price(400, 200, 48.0), 5, Arms.wall(1200, 3, 6)),
    /** The farm of the goblins. */
    MUSHROOM_FARM("mushroom_farm", Faction.GOBLINS, 0.0, 2, new Price(85, 35, 16.0), 4, Arms.wall(320, 1, 3)),
    /** The farm of the skeletons. */
    GRAVEYARD("graveyard", Faction.SKELETONS, 0.0, 2, new Price(100, 40, 20.0), 4, Arms.wall(400, 2, 3)),
    /** The barracks of the goblins. */
    WAR_CAMP("war_camp", Faction.GOBLINS, 0.0, 3, new Price(170, 125, 30.4), 0, Arms.wall(720, 2, 4)),
    /** The barracks of the skeletons. */
    BONE_KEEP("bone_keep", Faction.SKELETONS, 0.0, 3, new Price(200, 150, 36.0), 0, Arms.wall(900, 3, 4));

    /** Range beyond which a unit fights from afar, in meters. */
    static final double CLOSE = 1.5;
    /** Prefix of the key of the text of a unit. */
    private static final String UNIT = "unit.";
    /** Prefix of the key of the text of a building. */
    private static final String BUILDING = "building.";

    /** The id. */
    private final String id;
    /** The faction. */
    private final Faction faction;
    /** The values in a fight. */
    private final Arms arms;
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
     * @param speed The speed, in meters per second.
     * @param size The side of the footprint, in cells, {@code 0} for a unit.
     * @param price The price.
     * @param food The food provided once complete.
     * @param arms The values in a fight.
     */
    Kind(String id, Faction faction, double speed, int size, Price price, int food, Arms arms)
    {
        this.id = id;
        this.faction = faction;
        this.arms = arms;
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
    public String getId()
    {
        return id;
    }

    /**
     * Returns the key of the text.
     *
     * @return {@code unit.<id>} or {@code building.<id>}.
     */
    public String getKey()
    {
        return key;
    }

    /**
     * Returns the faction.
     *
     * @return The faction.
     */
    public Faction getFaction()
    {
        return faction;
    }

    /**
     * Returns the health when whole.
     *
     * @return The health.
     */
    public int getHealth()
    {
        return arms.health();
    }

    /**
     * Returns the armor.
     *
     * @return The armor.
     */
    int getArmor()
    {
        return arms.armor();
    }

    /**
     * Returns the damage of a blow or a shot.
     *
     * @return The damage, {@code 0} for a building.
     */
    int getDamage()
    {
        return arms.damage();
    }

    /**
     * Returns the time of an attack.
     *
     * @return The time, in seconds, {@code 0} for a building.
     */
    public double getAttackTime()
    {
        return arms.attack();
    }

    /**
     * Returns the range.
     *
     * @return The range, in meters between centers, {@code 0} for a building.
     */
    double getRange()
    {
        return arms.range();
    }

    /**
     * Returns the sight.
     *
     * @return The sight, in cells.
     */
    public int getSight()
    {
        return arms.sight();
    }

    /**
     * Tells whether a unit fights from afar: its attacks are shots.
     *
     * @return {@code true} for the slinger and the archer.
     */
    boolean isDistant()
    {
        return arms.range() > CLOSE;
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
    public int getSize()
    {
        return size;
    }

    /**
     * Returns the gold the kind costs.
     *
     * @return The gold.
     */
    public int getGold()
    {
        return price.gold();
    }

    /**
     * Returns the wood the kind costs.
     *
     * @return The wood.
     */
    public int getWood()
    {
        return price.wood();
    }

    /**
     * Returns the time to train the unit, or the work to build the building (one worker).
     *
     * @return The time, in seconds.
     */
    public double getTime()
    {
        return price.seconds();
    }

    /**
     * Returns the food the building provides once complete.
     *
     * @return The food, {@code 0} for a unit and the barracks.
     */
    public int getFood()
    {
        return food;
    }

    /**
     * Tells whether the kind is a unit.
     *
     * @return {@code true} for a unit, {@code false} for a building.
     */
    public boolean isUnit()
    {
        return size == 0;
    }

    /**
     * Tells whether the kind is the worker of its faction.
     *
     * @return {@code true} for a worker.
     */
    public boolean isWorker()
    {
        return this == faction.getWorker();
    }

    /**
     * Tells whether the kind is the town hall of its faction.
     *
     * @return {@code true} for a town hall.
     */
    public boolean isHall()
    {
        return this == faction.getHall();
    }

    /**
     * Returns the frame of a complete building in the sheet of its faction: the town hall, the farm, the barracks.
     *
     * @return The frame, {@code 0} to {@code 2}.
     */
    public int getFrame()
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
    public boolean isTraining()
    {
        return isHall() || this == faction.getBarracks();
    }

    /**
     * The price of a kind (ADR-0272, "Units and buildings"): its gold, its wood and the time to train it or to build
     * it.
     *
     * @param gold The gold.
     * @param wood The wood.
     * @param seconds The time to train the unit, or the work to build the building, in seconds.
     */
    private record Price(int gold, int wood, double seconds)
    {
    }

    /**
     * The values of a kind in a fight (ADR-0272, "Units and buildings"; ADR-0286): its health, its armor, the damage of
     * a blow or a shot, the time of an attack, its range and its sight. A blow or a shot takes
     * {@code max(1, damage - armor)} health, the same rule for the buildings.
     *
     * @param health The health when whole.
     * @param armor The armor.
     * @param damage The damage of a blow or a shot; {@code 0} for a building.
     * @param attack The time of an attack, in seconds; {@code 0} for a building.
     * @param range The range, in meters between centers (to the nearest point of a footprint for a building); {@code 0}
     *            for a building.
     * @param sight The sight, in cells.
     */
    private record Arms(int health, int armor, int damage, double attack, double range, int sight)
    {
        /**
         * Returns the values of a building, which does not attack.
         *
         * @param health The health when whole.
         * @param armor The armor.
         * @param sight The sight, in cells.
         * @return The values.
         */
        static Arms wall(int health, int armor, int sight)
        {
            return new Arms(health, armor, 0, 0.0, 0.0, sight);
        }
    }
}
