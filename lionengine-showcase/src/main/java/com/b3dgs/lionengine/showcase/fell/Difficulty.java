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
package com.b3dgs.lionengine.showcase.fell;

/**
 * How well a {@link Cpu} fights: how fast it sees an attack come, how often it reads its zone, how eager it is and how
 * it spares its endurance.
 *
 * @since 11.0.0
 */
public enum Difficulty
{
    /** Slow to react, often wrong, seldom attacks and forgets its endurance. */
    EASY(0.3, 0.35, 0.05, 0.35, 0.35, 5.0, 0.1),
    /** An even opponent. */
    NORMAL(0.2, 0.55, 0.3, 0.6, 0.7, 20.0, 0.4),
    /** Quick, reads most attacks, parries, and punishes every mistake. */
    HARD(0.13, 0.72, 0.4, 0.7, 0.9, 28.0, 0.75);

    /** Time to see an attack come, in seconds. */
    private final double reaction;
    /** Chance to read the zone of an attack, or of a guard. */
    private final double reading;
    /** Chance to wait for the timing of a parry when the zone is read. */
    private final double parrying;
    /** Chance to attack at each decision taken within reach. */
    private final double aggression;
    /** Chance to punish an opponent open to an attack. */
    private final double punishing;
    /** Endurance under which it backs off to recover. */
    private final double reserve;
    /** Chance to go on with a combination, to counterattack, and to expect the end of a combination. */
    private final double craft;

    /**
     * Creates a difficulty.
     *
     * @param reaction The time to see an attack come, in seconds.
     * @param reading The chance to read the zone of an attack, or of a guard.
     * @param parrying The chance to wait for the timing of a parry when the zone is read.
     * @param aggression The chance to attack at each decision taken within reach.
     * @param punishing The chance to punish an opponent open to an attack.
     * @param reserve The endurance under which it backs off to recover.
     * @param craft The chance to go on with a combination, to counterattack, and to expect the end of a combination.
     */
    Difficulty(double reaction,
               double reading,
               double parrying,
               double aggression,
               double punishing,
               double reserve,
               double craft)
    {
        this.reaction = reaction;
        this.reading = reading;
        this.parrying = parrying;
        this.aggression = aggression;
        this.punishing = punishing;
        this.reserve = reserve;
        this.craft = craft;
    }

    /**
     * Returns the time to see an attack come.
     *
     * @return The time, in seconds.
     */
    double getReaction()
    {
        return reaction;
    }

    /**
     * Returns the chance to read the zone of an attack, or of a guard.
     *
     * @return The chance, in {@code [0, 1]}.
     */
    double getReading()
    {
        return reading;
    }

    /**
     * Returns the chance to wait for the timing of a parry when the zone is read.
     *
     * @return The chance, in {@code [0, 1]}.
     */
    double getParrying()
    {
        return parrying;
    }

    /**
     * Returns the chance to attack at each decision taken within reach.
     *
     * @return The chance, in {@code [0, 1]}.
     */
    double getAggression()
    {
        return aggression;
    }

    /**
     * Returns the chance to punish an opponent open to an attack.
     *
     * @return The chance, in {@code [0, 1]}.
     */
    double getPunishing()
    {
        return punishing;
    }

    /**
     * Returns the endurance under which it backs off to recover.
     *
     * @return The endurance.
     */
    double getReserve()
    {
        return reserve;
    }

    /**
     * Returns the chance to go on with a combination, to counterattack, and to expect the end of a combination.
     *
     * @return The chance, in {@code [0, 1]}.
     */
    double getCraft()
    {
        return craft;
    }
}
