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
package com.b3dgs.lionengine.showcase.demos.app;

import java.util.Locale;

/**
 * A family of demos: a column of the menu. A new family needs its text {@code family.<constant>} in the six strings
 * files of the demos.
 */
enum DemoFamily
{
    /** Backgrounds and effects by line of the screen. */
    BACKGROUNDS(0xFF6FC3FF),
    /** Lights, particles and filters. */
    EFFECTS(0xFFFFC857),
    /** Sprites, figures and text. */
    SPRITES(0xFFFF7A9C),
    /** Maps and cameras. */
    WORLD(0xFF8FE07A),
    /** Collisions, bodies, paths and steering. */
    PHYSICS(0xFFFF9A4A),
    /** Interface, input, sound, time and network. */
    SYSTEMS(0xFFC79BFF);

    /** The key of the name in the strings files. */
    private final String key = "family." + name().toLowerCase(Locale.ROOT);
    /** The color. */
    private final int color;

    /**
     * Creates a family.
     *
     * @param color The color.
     */
    DemoFamily(int color)
    {
        this.color = color;
    }

    /**
     * Returns the key of the name in the strings files.
     *
     * @return The key.
     */
    String getKey()
    {
        return key;
    }

    /**
     * Returns the color.
     *
     * @return The color.
     */
    int getColor()
    {
        return color;
    }
}
