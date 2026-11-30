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
package com.b3dgs.lionengine.showcase.rally;

/**
 * Skill of the computer opponent: how fast its paddle moves, how far it may miss its aim and how long it takes to react
 * to a ball coming at it.
 */
enum Difficulty
{
    /** Slow, imprecise and late. */
    EASY("EASY", Tuning.EASY_SPEED, Tuning.EASY_ERROR, Tuning.EASY_REACTION),
    /** A fair opponent. */
    NORMAL("NORMAL", Tuning.NORMAL_SPEED, Tuning.NORMAL_ERROR, Tuning.NORMAL_REACTION),
    /** Fast and precise. */
    HARD("HARD", Tuning.HARD_SPEED, Tuning.HARD_ERROR, Tuning.HARD_REACTION);

    /** Label shown in the menu. */
    private final String label;
    /** Paddle speed, in court units per second. */
    private final double speed;
    /** Largest aiming error, in court units. */
    private final double error;
    /** Reaction time, in seconds. */
    private final double reaction;

    /**
     * Creates a difficulty.
     *
     * @param label The label shown in the menu.
     * @param speed The paddle speed, in court units per second.
     * @param error The largest aiming error, in court units.
     * @param reaction The reaction time, in seconds.
     */
    Difficulty(String label, double speed, double error, double reaction)
    {
        this.label = label;
        this.speed = speed;
        this.error = error;
        this.reaction = reaction;
    }

    /**
     * Returns the label shown in the menu.
     *
     * @return The label.
     */
    String getLabel()
    {
        return label;
    }

    /**
     * Returns the paddle speed.
     *
     * @return The speed, in court units per second.
     */
    double getSpeed()
    {
        return speed;
    }

    /**
     * Returns the largest aiming error.
     *
     * @return The error, in court units.
     */
    double getError()
    {
        return error;
    }

    /**
     * Returns the reaction time.
     *
     * @return The time, in seconds.
     */
    double getReaction()
    {
        return reaction;
    }
}
