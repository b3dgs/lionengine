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
 * Game speed: a factor applied to the ball, the keyboard paddles and the computer, never to the clock.
 */
enum Speed
{
    /** The tuned speed. */
    STANDARD("STANDARD", 1.0),
    /** Everything moves faster. */
    FAST("FAST", Tuning.FAST_FACTOR);

    /** Label shown in the menu. */
    private final String label;
    /** Speed factor. */
    private final double factor;

    /**
     * Creates a speed.
     *
     * @param label The label shown in the menu.
     * @param factor The speed factor.
     */
    Speed(String label, double factor)
    {
        this.label = label;
        this.factor = factor;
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
     * Returns the speed factor.
     *
     * @return The factor.
     */
    double getFactor()
    {
        return factor;
    }
}
