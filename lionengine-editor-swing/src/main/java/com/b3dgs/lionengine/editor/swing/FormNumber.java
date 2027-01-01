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
package com.b3dgs.lionengine.editor.swing;

/**
 * What a number of a form is.
 * 
 * @param min The lowest value.
 * @param max The highest value.
 * @param step The step of the arrows.
 * @param unit The unit shown after it, empty for none.
 * @param tip The tool tip, empty for none.
 * @since 11.0.0
 */
public record FormNumber(double min, double max, double step, String unit, String tip)
{
    /** The pattern of the integers. */
    private static final String WHOLE = "0";
    /** The pattern of the others. */
    private static final String DECIMAL = "0.####";

    /**
     * Get a whole number.
     * 
     * @param min The lowest value.
     * @param max The highest value.
     * @param unit The unit shown after it, empty for none.
     * @param tip The tool tip, empty for none.
     * @return The number.
     * @since 11.0.0
     */
    public static FormNumber whole(int min, int max, String unit, String tip)
    {
        return new FormNumber(min, max, 1.0, unit, tip);
    }

    /**
     * Keep a value inside the limits.
     * 
     * @param value The value.
     * @return The value inside the limits.
     * @since 11.0.0
     */
    public double clamp(double value)
    {
        return Math.clamp(value, min, max);
    }

    /**
     * Get the pattern the number is written with.
     * 
     * @return The pattern: without decimal for a whole step.
     * @since 11.0.0
     */
    public String getPattern()
    {
        return Double.compare(step, Math.rint(step)) == 0 ? WHOLE : DECIMAL;
    }
}
