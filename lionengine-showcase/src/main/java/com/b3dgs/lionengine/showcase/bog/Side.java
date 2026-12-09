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
 * A side of a match (ADR-0272, "Sides", "Economy"): its number by slot, {@code 1} (crimson) or {@code 2} (azure), its
 * faction, its gold and wood, its food used and provided, the statistics of the match and whether it surrendered or
 * is defeated (ADR-0272, "End of a match"; ADR-0286).
 *
 * <p>
 * Food is provided by the complete town halls ({@code 5} each) and farms ({@code 4} each), at most
 * {@value #FOOD_CAP}; it is used by the units alive and by the unit at the head of each training queue once its
 * training has started. The economy counts both at each step ({@link Economy}).
 * </p>
 */
final class Side
{
    /** Gold of a side at the start. */
    static final int START_GOLD = 500;
    /** Wood of a side at the start. */
    static final int START_WOOD = 300;
    /** Number of sides of a match. */
    static final int COUNT = 2;
    /** The most food a side is provided. */
    static final int FOOD_CAP = 80;
    /** Statistic: the units trained. */
    static final int TRAINED = 0;
    /** Statistic: the units lost. */
    static final int LOST = 1;
    /** Statistic: the units of another side slain. */
    static final int SLAIN = 2;
    /** Statistic: the buildings built. */
    static final int BUILT = 3;
    /** Statistic: the buildings lost. */
    static final int RAZED = 4;
    /** Statistic: the gold gathered. */
    static final int GOLD_GATHERED = 5;
    /** Statistic: the wood gathered. */
    static final int WOOD_GATHERED = 6;
    /** Number of statistics. */
    static final int STATISTICS = 7;

    /** The number of the side, {@code 1} or {@code 2}. */
    private final int number;
    /** The faction. */
    private final Faction faction;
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
    void addGold(int amount)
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
    int getCount(int statistic)
    {
        return counts[statistic];
    }

    /**
     * Surrenders: the side is defeated at the end of the step (ADR-0272, "End of a match").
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
    int getShort(Kind kind)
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

    /**
     * Returns the food used.
     *
     * @return The units alive and the trainings started.
     */
    int getFoodUsed()
    {
        return foodUsed;
    }

    /**
     * Returns the food provided.
     *
     * @return The food of the complete town halls and farms, at most {@value #FOOD_CAP}.
     */
    int getFoodProvided()
    {
        return foodProvided;
    }
}
