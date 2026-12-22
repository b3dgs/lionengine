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
package com.b3dgs.lionengine.showcase.hollow;

/**
 * What the soldier fights with: the values of the weapon in its hand and whether it wears a shield, read from the bag
 * at each step. Bare hands and no shield by default.
 *
 * @since 11.0.0
 */
public final class Arm
{
    /** Damage of a blow or of a shot. */
    private int damage = Tuning.FIST_DAMAGE;
    /** Endurance a swing costs. */
    private int effort = Tuning.FIST_EFFORT;
    /** Duration of a swing, in seconds. */
    private double swing = Tuning.SWING_TIME;
    /** Rest after a shot, in seconds. */
    private double reload;
    /** {@code true} for a bow or a crossbow. */
    private boolean ranged;
    /** {@code true} if the bag holds what the weapon shoots. */
    private boolean loaded;
    /** {@code true} if a shield is worn beside the weapon. */
    private boolean shield;

    /**
     * Creates bare hands.
     */
    public Arm()
    {
        super();
    }

    /**
     * Sets a weapon that strikes at arm's length.
     *
     * @param blow The damage of a blow.
     * @param cost The endurance a swing costs.
     * @param seconds The duration of a swing.
     */
    public void setMelee(int blow, int cost, double seconds)
    {
        damage = blow;
        effort = cost;
        swing = seconds;
        reload = 0.0;
        ranged = false;
        loaded = false;
    }

    /**
     * Sets a weapon that shoots.
     *
     * @param shot The damage of a shot.
     * @param cost The endurance a shot costs.
     * @param seconds The time to draw, in seconds.
     * @param rest The rest after a shot, in seconds.
     * @param ready {@code true} if the bag holds what it shoots.
     */
    public void setRanged(int shot, int cost, double seconds, double rest, boolean ready)
    {
        damage = shot;
        effort = cost;
        swing = seconds;
        reload = rest;
        ranged = true;
        loaded = ready;
    }

    /**
     * Sets whether a shield is worn beside the weapon.
     *
     * @param worn {@code true} if a shield is worn, which can then be raised.
     */
    public void setShield(boolean worn)
    {
        shield = worn;
    }

    /**
     * Tells whether a shield is worn beside the weapon.
     *
     * @return {@code true} if a shield can be raised.
     */
    public boolean hasShield()
    {
        return shield;
    }

    /**
     * Returns the damage of a blow or of a shot.
     *
     * @return The damage, before anything weakens it.
     */
    public int getDamage()
    {
        return damage;
    }

    /**
     * Returns the endurance a swing costs.
     *
     * @return The cost.
     */
    public int getEffort()
    {
        return effort;
    }

    /**
     * Returns the duration of a swing.
     *
     * @return The duration, in seconds.
     */
    public double getSwing()
    {
        return swing;
    }

    /**
     * Returns the rest after a shot.
     *
     * @return The rest, in seconds; {@code 0} for a weapon that does not shoot.
     */
    public double getReload()
    {
        return reload;
    }

    /**
     * Tells whether the weapon shoots.
     *
     * @return {@code true} for a bow or a crossbow.
     */
    public boolean isRanged()
    {
        return ranged;
    }

    /**
     * Tells whether the weapon can be used now.
     *
     * @return {@code false} for a bow or a crossbow without anything to shoot.
     */
    public boolean isReady()
    {
        return !ranged || loaded;
    }
}
