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
package com.b3dgs.lionengine.showcase;

import java.util.List;

import com.b3dgs.lionengine.render.FilterParameter;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.render.RenderBackend;

/**
 * The CRT choices of a game menu: the standard CRT on or off, and its four parameters stepped over their range
 * (REQ-FILTER-001, REQ-FILTER-005, REQ-DOC-001, ADR-0127, ADR-0131, ADR-0138).
 *
 * <p>
 * A parameter takes whole levels, each worth a fixed step of its value (a tenth for the scanlines, the mask and the
 * vignette, a hundredth for the curvature), from {@code 0} to its maximum; the first levels are those of the defaults
 * of {@link FilterParameter}, so that the CRT looks as the engine gives it until the player changes a value. A change
 * is sent to the renderer at once with {@link RenderBackend#setParameter(OutputFilter, String, float)}, whether the CRT
 * is on or not. The labels (a percentage of the step, such as {@code 30%}) are built when a value changes, so a menu
 * draws them without allocation. The CRT itself is requested by the display request ({@link DisplayOptions}). Runtime
 * thread.
 * </p>
 *
 * @since 11.0.0
 */
final class CrtOptions
{
    /** Number of parameters of the standard CRT. */
    static final int COUNT = 4;

    /** The standard parameters, in the order of the menu: scanline, mask, curvature, vignette. */
    private static final List<FilterParameter> PARAMETERS = FilterParameter.standard(OutputFilter.CRT);
    /** Step of each parameter, in thousandths of its value. */
    private static final int[] STEPS = {100, 100, 10, 100};
    /** Thousandths in one unit. */
    private static final double THOUSAND = 1000.0;
    /** Thousandths in one percent. */
    private static final int PER_PERCENT = 10;
    /** Suffix of a label. */
    private static final String PERCENT = "%";

    /** The renderer given the values. */
    private final RenderBackend renderer;
    /** Level of each parameter. */
    private final int[] levels = new int[COUNT];
    /** Largest level of each parameter. */
    private final int[] maxima = new int[COUNT];
    /** Menu label of each parameter. */
    private final String[] labels = new String[COUNT];
    /** Whether the CRT is requested. */
    private boolean on;

    /**
     * Creates the choices at the default values, the CRT off.
     *
     * @param renderer The renderer the values are given to.
     */
    CrtOptions(RenderBackend renderer)
    {
        this.renderer = renderer;
        for (int parameter = 0; parameter < COUNT; parameter++)
        {
            final FilterParameter standard = PARAMETERS.get(parameter);
            maxima[parameter] = (int) Math.round(standard.maximum() * THOUSAND / STEPS[parameter]);
            levels[parameter] = (int) Math.round(standard.defaultValue() * THOUSAND / STEPS[parameter]);
            labels[parameter] = label(parameter);
        }
    }

    /**
     * Tells whether the CRT is requested.
     *
     * @return {@code true} if on.
     */
    boolean isOn()
    {
        return on;
    }

    /**
     * Switches the CRT on or off.
     */
    void toggle()
    {
        on = !on;
    }

    /**
     * Moves a parameter to the next or previous level, from the last to the first and back, and gives it to the
     * renderer.
     *
     * @param parameter The parameter, from {@code 0}.
     * @param step {@code 1} for the next level, {@code -1} for the previous one.
     * @throws IllegalArgumentException If the renderer refuses the value.
     */
    void cycle(int parameter, int step)
    {
        levels[parameter] = Math.floorMod(levels[parameter] + step, maxima[parameter] + 1);
        labels[parameter] = label(parameter);
        renderer.setParameter(OutputFilter.CRT, PARAMETERS.get(parameter).name(), getValue(parameter));
    }

    /**
     * Returns the value of a parameter.
     *
     * @param parameter The parameter, from {@code 0}.
     * @return The value, within the range of the parameter.
     */
    float getValue(int parameter)
    {
        return (float) (levels[parameter] * STEPS[parameter] / THOUSAND);
    }

    /**
     * Returns the menu label of a parameter.
     *
     * @param parameter The parameter, from {@code 0}.
     * @return The value as a percentage, such as {@code 30%}.
     */
    String getLabel(int parameter)
    {
        return labels[parameter];
    }

    /**
     * Builds the label of a parameter.
     *
     * @param parameter The parameter.
     * @return The label.
     */
    private String label(int parameter)
    {
        return levels[parameter] * STEPS[parameter] / PER_PERCENT + PERCENT;
    }
}
