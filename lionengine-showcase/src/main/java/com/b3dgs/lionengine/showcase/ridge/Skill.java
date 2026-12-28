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
package com.b3dgs.lionengine.showcase.ridge;

/**
 * How well the computer plays: the spread of its shots, and whether it plays with everything it has.
 *
 * @since 11.0.0
 */
public enum Skill
{
    /** Shoots far around its target, with the plain crop only, and never drives for a supply crate. */
    EASY(Tuning.EASY_POWER, Tuning.EASY_ANGLE, false),
    /** Shoots around its target, with every crop it knows. */
    NORMAL(Tuning.NORMAL_POWER, Tuning.NORMAL_ANGLE, true),
    /** Hits its target nearly always, with every crop it knows. */
    HARD(Tuning.HARD_POWER, Tuning.HARD_ANGLE, true);

    /** The spread of the power. */
    private final double power;
    /** The spread of the angle, in degrees. */
    private final double angle;
    /** Tells whether it uses the crops and the crates. */
    private final boolean full;

    /**
     * Creates the skill.
     *
     * @param power The spread of the power, a part of it.
     * @param angle The spread of the angle, in degrees.
     * @param full {@code true} if it uses the crops and the crates.
     */
    Skill(double power, double angle, boolean full)
    {
        this.power = power;
        this.angle = angle;
        this.full = full;
    }

    /**
     * Returns the spread of the power.
     *
     * @return The standard deviation, a part of the power.
     */
    double getPowerSpread()
    {
        return power;
    }

    /**
     * Returns the spread of the angle.
     *
     * @return The standard deviation, in degrees.
     */
    double getAngleSpread()
    {
        return angle;
    }

    /**
     * Tells whether the computer plays with everything it has.
     *
     * @return {@code false} if it only shoots the plain crop and leaves the supply crates.
     */
    boolean isFull()
    {
        return full;
    }
}
