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
 * What a piece of armor is made of: the more it protects, the more it weighs.
 *
 * @since 11.0.0
 */
public enum ArmorGrade
{
    /** No armor: no protection and no weight. */
    NONE(0.0, 0.0),
    /** Boiled leather: some protection for a little weight. */
    LEATHER(0.2, 1.0),
    /** Steel plate: the best protection, heavy. */
    PLATE(0.33, 2.5);

    /** Share of the damage taken away. */
    private final double protection;
    /** Weight of a piece. */
    private final double weight;

    /**
     * Creates a grade.
     *
     * @param protection The share of the damage taken away, in {@code [0, 1)}.
     * @param weight The weight of a piece.
     */
    ArmorGrade(double protection, double weight)
    {
        this.protection = protection;
        this.weight = weight;
    }

    /**
     * Returns the protection of a piece.
     *
     * @return The share of the damage of its zone taken away, in {@code [0, 1)}.
     */
    public double getProtection()
    {
        return protection;
    }

    /**
     * Returns the weight of a piece.
     *
     * @return The weight, on the scale of {@link Loadout#getWeight()}.
     */
    public double getWeight()
    {
        return weight;
    }
}
