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
 * The combinations of a soldier: three zones struck in a row, the last of which becomes a special attack (ADR-0516).
 * Every weapon has the four of them.
 *
 * <p>
 * The first two blows must land, on the opponent or on its guard, each attack started within
 * {@value Tuning#COMBO_WINDOW} s of the end of the one before. A special attack is stronger than a plain one of its
 * zone and dearer, and does one thing more; it may start as soon as the second blow is over, without waiting for the
 * weapon to come back. It is parried as any other attack, and blocked too, but for
 * the one that breaks the guards. No two combinations start with the same two zones: the third zone to strike is always
 * known.
 * </p>
 *
 * @since 11.0.0
 */
public enum Combo
{
    /** High, front, low: a wide sweep that leaves the soldier hit staggering for long. A hop passes over it. */
    SCYTHE(Zone.HIGH, Zone.MID, Zone.LOW, 1.6, 1.0, 1.4),
    /** Low, low, high: a rising blow that breaks the guard of the top attacks; only a parry stops it. */
    SPLITTER(Zone.LOW, Zone.LOW, Zone.HIGH, 1.15, 0.95, 1.3),
    /** Front, low, front: a thrust that carries the soldier forward, to strike from farther than its reach. */
    LUNGE(Zone.MID, Zone.LOW, Zone.MID, 1.3, 0.95, 1.3),
    /** Low, front, high: a blow that takes the breath of the opponent, on its body as on its guard. */
    CRUSHER(Zone.LOW, Zone.MID, Zone.HIGH, 1.25, 1.0, 1.4);

    /** Number of blows of a combination, the special attack included. */
    public static final int LENGTH = 3;

    /** Zone of the first blow. */
    private final Zone first;
    /** Zone of the second blow. */
    private final Zone second;
    /** Zone of the special attack. */
    private final Zone third;
    /** Factor of the damage of the weapon in that zone. */
    private final double power;
    /** Factor of its windup. */
    private final double tempo;
    /** Factor of the endurance it costs. */
    private final double effort;

    /**
     * Creates a combination.
     *
     * @param first The zone of the first blow.
     * @param second The zone of the second blow.
     * @param third The zone of the special attack.
     * @param power The factor of the damage of the weapon in that zone.
     * @param tempo The factor of its windup.
     * @param effort The factor of the endurance it costs.
     */
    Combo(Zone first, Zone second, Zone third, double power, double tempo, double effort)
    {
        this.first = first;
        this.second = second;
        this.third = third;
        this.power = power;
        this.tempo = tempo;
        this.effort = effort;
    }

    /**
     * Returns the zone of a blow.
     *
     * @param index The rank of the blow, from {@code 0} to {@link #LENGTH} excluded.
     * @return The zone.
     * @throws IndexOutOfBoundsException If there is no such blow.
     */
    public Zone getZone(int index)
    {
        return switch (index)
        {
            case 0 -> first;
            case 1 -> second;
            case 2 -> third;
            default -> throw new IndexOutOfBoundsException(index);
        };
    }

    /**
     * Returns the factor of the damage of the special attack.
     *
     * @return The factor.
     */
    double getPower()
    {
        return power;
    }

    /**
     * Returns the factor of the windup of the special attack.
     *
     * @return The factor.
     */
    double getTempo()
    {
        return tempo;
    }

    /**
     * Returns the factor of the endurance the special attack costs.
     *
     * @return The factor.
     */
    double getEffort()
    {
        return effort;
    }

    /**
     * Returns the time added to the stagger of the soldier hit.
     *
     * @return The time, in seconds.
     */
    double getDaze()
    {
        return this == SCYTHE ? Tuning.SCYTHE_DAZE : 0.0;
    }

    /**
     * Returns how far the special attack carries the soldier forward during its windup.
     *
     * @return The distance, in meters.
     */
    double getAdvance()
    {
        return this == LUNGE ? Tuning.LUNGE_ADVANCE : 0.0;
    }

    /**
     * Returns the endurance it takes from the opponent, hit or behind its guard.
     *
     * @return The endurance.
     */
    double getDrain()
    {
        return this == CRUSHER ? Tuning.CRUSHER_DRAIN : 0.0;
    }

    /**
     * Tells whether it breaks a guard, whatever endurance is behind it.
     *
     * @return {@code true} for {@link #SPLITTER}.
     */
    boolean isBreaker()
    {
        return this == SPLITTER;
    }
}
