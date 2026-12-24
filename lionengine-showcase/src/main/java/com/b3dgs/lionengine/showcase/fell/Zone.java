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
 * The three heights of a duel: where an attack strikes, and what a guard covers. An attack is stopped only by the guard
 * of its zone.
 *
 * @since 11.0.0
 */
public enum Zone
{
    /** The top attack, down on the head: the strongest and the slowest. */
    HIGH(1.2, 1.2, 1.15, 1.6),
    /** The front attack, at the chest. */
    MID(1.0, 1.0, 1.0, 1.15),
    /** The down attack, a sweep at the legs: the weakest and the fastest, and a hop passes over it. */
    LOW(0.8, 0.85, 0.9, 0.45);

    /** Factor of the damage of a weapon. */
    private final double power;
    /** Factor of the windup of a weapon. */
    private final double tempo;
    /** Factor of the endurance an attack costs. */
    private final double effort;
    /** Height of the zone on a standing soldier, in meters. */
    private final double height;

    /**
     * Creates a zone.
     *
     * @param power The factor of the damage of a weapon.
     * @param tempo The factor of the windup of a weapon.
     * @param effort The factor of the endurance an attack costs.
     * @param height The height of the zone on a standing soldier, in meters.
     */
    Zone(double power, double tempo, double effort, double height)
    {
        this.power = power;
        this.tempo = tempo;
        this.effort = effort;
        this.height = height;
    }

    /**
     * Returns the height of the zone on a standing soldier.
     *
     * @return The height above the feet, in meters.
     */
    public double getHeight()
    {
        return height;
    }

    /**
     * Returns the piece of armor that protects the zone.
     *
     * @return The piece.
     */
    public ArmorSlot getArmor()
    {
        return switch (this)
        {
            case HIGH -> ArmorSlot.HELMET;
            case LOW -> ArmorSlot.GREAVES;
            default -> ArmorSlot.CUIRASS;
        };
    }

    /**
     * Returns the factor of the damage of a weapon.
     *
     * @return The factor.
     */
    double getPower()
    {
        return power;
    }

    /**
     * Returns the factor of the windup of a weapon.
     *
     * @return The factor.
     */
    double getTempo()
    {
        return tempo;
    }

    /**
     * Returns the factor of the endurance an attack costs.
     *
     * @return The factor.
     */
    double getEffort()
    {
        return effort;
    }
}
