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
 * The weapons of a soldier. Each has its use, none is the best:
 *
 * <ul>
 * <li>{@link #SWORD}: the fastest and the least tiring; it strikes into the windup of the others and strikes again
 * before they recover;</li>
 * <li>{@link #AXE}: hits much harder than the sword for a little less speed, and splinters a shield in a few
 * blows;</li>
 * <li>{@link #GREATSWORD}: the longest reach, so it strikes first on a soldier that walks in;</li>
 * <li>{@link #GREATAXE}: the hardest blow, which breaks the guards; it is the slowest, so a miss is paid.</li>
 * </ul>
 *
 * @since 11.0.0
 */
public enum Weapon
{
    /** The one-hand sword: fast and light. */
    SWORD(15.0, 1.7, 0.22, 0.1, 0.26, 12.0, 1.0),
    /** The one-hand axe: hard, the ruin of shields. */
    AXE(24.0, 1.7, 0.27, 0.1, 0.32, 15.0, 1.5),
    /** The two-hand sword: the longest reach. */
    GREATSWORD(31.0, 2.0, 0.34, 0.12, 0.37, 19.0, 2.3),
    /** The two-hand axe: the hardest blow and the slowest. */
    GREATAXE(46.0, 1.95, 0.38, 0.12, 0.42, 21.5, 2.6);

    /** Damage of a front attack. */
    private final double damage;
    /** Reach, in meters. */
    private final double reach;
    /** Windup of a front attack, in seconds. */
    private final double windup;
    /** Time a strike can land, in seconds. */
    private final double strike;
    /** Recovery after a strike, in seconds. */
    private final double recovery;
    /** Endurance of a front attack. */
    private final double cost;
    /** Weight. */
    private final double weight;

    /**
     * Creates a weapon.
     *
     * @param damage The damage of a front attack.
     * @param reach The reach, in meters.
     * @param windup The windup of a front attack, in seconds.
     * @param strike The time a strike can land, in seconds.
     * @param recovery The recovery after a strike, in seconds.
     * @param cost The endurance of a front attack.
     * @param weight The weight.
     */
    Weapon(double damage, double reach, double windup, double strike, double recovery, double cost, double weight)
    {
        this.damage = damage;
        this.reach = reach;
        this.windup = windup;
        this.strike = strike;
        this.recovery = recovery;
        this.cost = cost;
        this.weight = weight;
    }

    /**
     * Tells whether the weapon takes both hands, which leaves none for a shield.
     *
     * @return {@code true} for the greatsword and the greataxe.
     */
    public boolean isTwoHanded()
    {
        return this == GREATSWORD || this == GREATAXE;
    }

    /**
     * Tells whether the weapon is an axe, which wears a shield {@value Tuning#AXE_ON_SHIELD} times as fast as a sword.
     *
     * @return {@code true} for the axe and the greataxe.
     */
    public boolean isAxe()
    {
        return this == AXE || this == GREATAXE;
    }

    /**
     * Returns the weight of the weapon.
     *
     * @return The weight, on the scale of {@link Loadout#getWeight()}.
     */
    public double getWeight()
    {
        return weight;
    }

    /**
     * Returns the damage of a front attack.
     *
     * @return The damage, before any armor.
     */
    double getDamage()
    {
        return damage;
    }

    /**
     * Returns the reach.
     *
     * @return The distance between two soldiers a strike lands from, in meters.
     */
    double getReach()
    {
        return reach;
    }

    /**
     * Returns the windup of a front attack.
     *
     * @return The time, in seconds.
     */
    double getWindup()
    {
        return windup;
    }

    /**
     * Returns the time a strike can land.
     *
     * @return The time, in seconds.
     */
    double getStrike()
    {
        return strike;
    }

    /**
     * Returns the recovery after a strike.
     *
     * @return The time, in seconds.
     */
    double getRecovery()
    {
        return recovery;
    }

    /**
     * Returns the endurance of a front attack.
     *
     * @return The endurance, before the burden of the weight.
     */
    double getCost()
    {
        return cost;
    }
}
