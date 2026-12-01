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
package com.b3dgs.lionengine.showcase.reef;

/**
 * Skill of the computer: the speed of its jellies, how soon they leave their house, and how carefully its puffer keeps
 * away from the jellies in the reverse mode.
 */
enum Difficulty
{
    /** Slower jellies, released late; a reckless puffer. */
    EASY("EASY", 0.9, 1.4, 0),
    /** The reference. */
    NORMAL("NORMAL", 1.0, 1.0, 1),
    /** Faster jellies, released early; a careful puffer. */
    HARD("HARD", 1.08, 0.7, 2);

    /** Label shown in the menu. */
    private final String label;
    /** Speed factor of the jellies of the computer. */
    private final double speed;
    /** Factor of the delay between two releases. */
    private final double release;
    /** Tiles of margin the puffer of the computer keeps from the jellies. */
    private final int margin;

    /**
     * Creates a difficulty.
     *
     * @param label The label shown in the menu.
     * @param speed The speed factor of the jellies of the computer.
     * @param release The factor of the delay between two releases.
     * @param margin The tiles of margin the puffer of the computer keeps from the jellies.
     */
    Difficulty(String label, double speed, double release, int margin)
    {
        this.label = label;
        this.speed = speed;
        this.release = release;
        this.margin = margin;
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
     * Returns the speed factor of the jellies of the computer.
     *
     * @return The factor.
     */
    double getSpeed()
    {
        return speed;
    }

    /**
     * Returns the factor of the delay between two releases.
     *
     * @return The factor.
     */
    double getRelease()
    {
        return release;
    }

    /**
     * Returns the margin the puffer of the computer keeps from the jellies.
     *
     * @return The margin, in tiles.
     */
    int getMargin()
    {
        return margin;
    }
}
