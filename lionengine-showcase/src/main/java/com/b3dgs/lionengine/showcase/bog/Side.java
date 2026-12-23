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
 * A side of a match (real-time-strategy.md, "Sides, units and buildings" and "Economy"): its number by slot, {@code 1}
 * (crimson) or {@code 2} (azure), its faction, its gold and wood, its food used and provided, the statistics of the
 * match and whether it surrendered or is defeated (real-time-strategy.md, "End of a match"; ADR-0286).
 *
 * <p>
 * Food is provided by the complete town halls ({@code 5} each) and farms ({@code 4} each), at most
 * {@value #FOOD_CAP}; it is used by the units alive and by the unit at the head of each training queue once its
 * training has started. The economy counts both at each step ({@link Economy}).
 * </p>
 *
 * <p>
 * In network play each side is also a replicated object of its own, {@code bog:side} ({@link #TYPE}): the server
 * copies the sides of its match into them at each step with the time of the match ({@link #copy(Side, double)}), and
 * the view of each player copies them back into the sides of its client match (ADR-0288).
 * </p>
 *
 * @since 11.0.0
 */
public final class Side
{
    /** The trait type of a replicated side. */
    static final TraitType<Side> TYPE = new TraitType<>()
    {
        @Override
        public Side create()
        {
            return new Side(0, Faction.GOBLINS);
        }

        @Override
        public void reset(Side trait)
        {
            trait.clear();
        }
    };

    /** Gold of a side at the start. */
    public static final int START_GOLD = 500;
    /** Wood of a side at the start. */
    public static final int START_WOOD = 300;
    /** Number of sides of a match. */
    public static final int COUNT = 2;
    /** The most food a side is provided. */
    static final int FOOD_CAP = 80;
    /** Statistic: the units trained. */
    public static final int TRAINED = 0;
    /** Statistic: the units lost. */
    public static final int LOST = 1;
    /** Statistic: the units of another side slain. */
    public static final int SLAIN = 2;
    /** Statistic: the buildings built. */
    static final int BUILT = 3;
    /** Statistic: the buildings lost. */
    static final int RAZED = 4;
    /** Statistic: the gold gathered. */
    static final int GOLD_GATHERED = 5;
    /** Statistic: the wood gathered. */
    static final int WOOD_GATHERED = 6;
    /** Number of statistics. */
    public static final int STATISTICS = 7;

    /**
     * Returns the side opposed to a side.
     *
     * @param side The side, {@code 1} or {@code 2}.
     * @return The other side.
     */
    public static int other(int side)
    {
        return COUNT + 1 - side;
    }

    /** The number of the side, {@code 1} or {@code 2}. */
    private int number;
    /** The faction. */
    private Faction faction;
    /** The gold. */
    private int gold;
    /** The wood. */
    private int wood;
    /** The food used. */
    private int foodUsed;
    /** The food provided. */
    private int foodProvided;
    /** The statistics of the match: units trained, lost, enemies slain, buildings built and lost, gold, wood. */
    private final int[] counts = new int[STATISTICS];
    /** Whether the side surrendered. */
    private boolean surrendered;
    /** Whether the side is defeated. */
    private boolean defeated;
    /** The time of the match it was copied at, in network play, in seconds. */
    private double time;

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
     * Makes the side as created, of no number: the reset state of a replicated side.
     */
    private void clear()
    {
        number = 0;
        faction = Faction.GOBLINS;
        mirror(START_GOLD, START_WOOD, 0, 0);
        for (int statistic = 0; statistic < STATISTICS; statistic++)
        {
            counts[statistic] = 0;
        }
        mirror(false, false, 0.0);
    }

    /**
     * Copies another side: its number, faction, resources, food, statistics and end (ADR-0288).
     *
     * @param other The side copied.
     * @param seconds The time of the match, in seconds.
     */
    void copy(Side other, double seconds)
    {
        seat(other.number, other.faction);
        mirror(other.gold, other.wood, other.foodUsed, other.foodProvided);
        System.arraycopy(other.counts, 0, counts, 0, STATISTICS);
        mirror(other.surrendered, other.defeated, seconds);
    }

    /**
     * Takes the number and the faction of a replicated side.
     *
     * @param side The number.
     * @param kind The faction.
     */
    void seat(int side, Faction kind)
    {
        number = side;
        faction = kind;
    }

    /**
     * Takes the resources and the food of a replicated side.
     *
     * @param ownGold The gold.
     * @param ownWood The wood.
     * @param used The food used.
     * @param provided The food provided.
     */
    void mirror(int ownGold, int ownWood, int used, int provided)
    {
        gold = ownGold;
        wood = ownWood;
        foodUsed = used;
        foodProvided = provided;
    }

    /**
     * Takes the end of a replicated side and the time of the match.
     *
     * @param surrender {@code true} if it surrendered.
     * @param defeat {@code true} if it is defeated.
     * @param seconds The time of the match, in seconds.
     */
    void mirror(boolean surrender, boolean defeat, double seconds)
    {
        surrendered = surrender;
        defeated = defeat;
        time = seconds;
    }

    /**
     * Takes a statistic of a replicated side.
     *
     * @param statistic The statistic, {@link #TRAINED} to {@link #WOOD_GATHERED}.
     * @param value Its value.
     */
    void setCount(int statistic, int value)
    {
        counts[statistic] = value;
    }

    /**
     * Returns the time of the match this side was copied at, in network play.
     *
     * @return The time, in seconds.
     */
    double getTime()
    {
        return time;
    }

    /**
     * Pays the price of a kind.
     *
     * @param kind The kind, affordable ({@link #getShort(Kind)}).
     */
    void pay(Kind kind)
    {
        gold -= kind.getGold();
        wood -= kind.getWood();
    }

    /**
     * Gives back a part of the price of a kind, rounded down.
     *
     * @param kind The kind.
     * @param percent The part given back, in percent.
     */
    void refund(Kind kind, int percent)
    {
        gold += kind.getGold() * percent / 100;
        wood += kind.getWood() * percent / 100;
    }

    /**
     * Adds gold.
     *
     * @param amount The gold, positive.
     */
    public void addGold(int amount)
    {
        gold += amount;
        counts[GOLD_GATHERED] += amount;
    }

    /**
     * Adds wood.
     *
     * @param amount The wood, positive.
     */
    void addWood(int amount)
    {
        wood += amount;
        counts[WOOD_GATHERED] += amount;
    }

    /**
     * Sets the food counted at the step.
     *
     * @param used The food used.
     * @param provided The food provided, before the cap.
     */
    void setFood(int used, int provided)
    {
        foodUsed = used;
        foodProvided = Math.min(FOOD_CAP, provided);
    }

    /**
     * Counts one more of a statistic of the match.
     *
     * @param statistic The statistic, {@link #TRAINED} to {@link #RAZED}.
     */
    void tally(int statistic)
    {
        counts[statistic]++;
    }

    /**
     * Returns a statistic of the match.
     *
     * @param statistic The statistic, {@link #TRAINED} to {@link #WOOD_GATHERED}.
     * @return Its value.
     */
    public int getCount(int statistic)
    {
        return counts[statistic];
    }

    /**
     * Surrenders: the side is defeated at the end of the step (real-time-strategy.md, "End of a match").
     */
    void surrender()
    {
        surrendered = true;
    }

    /**
     * Tells whether the side surrendered.
     *
     * @return {@code true} if surrendered.
     */
    boolean hasSurrendered()
    {
        return surrendered;
    }

    /**
     * Defeats the side.
     */
    void defeat()
    {
        defeated = true;
    }

    /**
     * Tells whether the side is defeated.
     *
     * @return {@code true} if defeated.
     */
    boolean isDefeated()
    {
        return defeated;
    }

    /**
     * Uses one more food: a training that starts at this step.
     */
    void useFood()
    {
        foodUsed++;
    }

    /**
     * Returns what the side lacks to pay a kind, gold first.
     *
     * @param kind The kind.
     * @return {@link Events#NOT_ENOUGH_GOLD}, {@link Events#NOT_ENOUGH_WOOD}, or {@code 0} if affordable.
     */
    public int getShort(Kind kind)
    {
        final int lack;
        if (gold < kind.getGold())
        {
            lack = Events.NOT_ENOUGH_GOLD;
        }
        else
        {
            lack = wood < kind.getWood() ? Events.NOT_ENOUGH_WOOD : 0;
        }
        return lack;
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
    public Faction getFaction()
    {
        return faction;
    }

    /**
     * Returns the gold.
     *
     * @return The gold.
     */
    public int getGold()
    {
        return gold;
    }

    /**
     * Returns the wood.
     *
     * @return The wood.
     */
    public int getWood()
    {
        return wood;
    }

    /**
     * Returns the food used.
     *
     * @return The units alive and the trainings started.
     */
    public int getFoodUsed()
    {
        return foodUsed;
    }

    /**
     * Returns the food provided.
     *
     * @return The food of the complete town halls and farms, at most {@value #FOOD_CAP}.
     */
    public int getFoodProvided()
    {
        return foodProvided;
    }
}
