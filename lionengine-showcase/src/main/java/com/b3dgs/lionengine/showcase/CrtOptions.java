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

import com.b3dgs.lionengine.JsonWriter;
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
 * draws them without allocation. The CRT itself is requested by the display request ({@link DisplayOptions}). The
 * choices are kept in the settings file of a game as an object of the on or off state and the level of each parameter
 * ({@link #write(JsonWriter)}, {@link #read(SettingsReader)}, ADR-0193); they may be read before a renderer is attached
 * ({@link #attach(RenderBackend)}), which is given the values that differ from its defaults. Runtime thread.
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
    /** Member of the settings file: the object of the CRT. */
    private static final String MEMBER_CRT = "crt";
    /** Member of the settings file: whether the CRT is requested. */
    private static final String MEMBER_ON = "on";

    /** The renderer given the values, {@code null} until it is attached. */
    private RenderBackend renderer;
    /** Level of each parameter. */
    private final int[] levels = new int[COUNT];
    /** Level of each parameter at the defaults of the renderer. */
    private final int[] defaults = new int[COUNT];
    /** Largest level of each parameter. */
    private final int[] maxima = new int[COUNT];
    /** Menu label of each parameter. */
    private final String[] labels = new String[COUNT];
    /** Whether the CRT is requested. */
    private boolean on;

    /**
     * Creates the choices at the default values, the CRT off, with no renderer: the values are given to the renderer
     * once {@link #attach(RenderBackend)} is called.
     */
    CrtOptions()
    {
        for (int parameter = 0; parameter < COUNT; parameter++)
        {
            final FilterParameter standard = PARAMETERS.get(parameter);
            maxima[parameter] = (int) Math.round(standard.maximum() * THOUSAND / STEPS[parameter]);
            defaults[parameter] = (int) Math.round(standard.defaultValue() * THOUSAND / STEPS[parameter]);
            levels[parameter] = defaults[parameter];
            labels[parameter] = label(parameter);
        }
    }

    /**
     * Creates the choices at the default values, the CRT off.
     *
     * @param renderer The renderer the values are given to.
     */
    CrtOptions(RenderBackend renderer)
    {
        this();
        attach(renderer);
    }

    /**
     * Attaches the renderer given the values from now on, and gives it those that differ from its defaults.
     *
     * @param backend The renderer.
     * @throws IllegalArgumentException If the renderer refuses a value.
     */
    void attach(RenderBackend backend)
    {
        renderer = backend;
        for (int parameter = 0; parameter < COUNT; parameter++)
        {
            if (levels[parameter] != defaults[parameter])
            {
                send(parameter);
            }
        }
    }

    /**
     * Writes the choices as the object {@code crt}: {@code on}, then the level of each parameter by its name.
     *
     * @param writer The writer, inside an object of a settings file.
     */
    void write(JsonWriter writer)
    {
        writer.name(MEMBER_CRT).beginObject().name(MEMBER_ON).value(on);
        for (int parameter = 0; parameter < COUNT; parameter++)
        {
            writer.name(PARAMETERS.get(parameter).name()).value(levels[parameter]);
        }
        writer.endObject();
    }

    /**
     * Takes the choices of the object {@code crt} of a settings file: what is missing or outside its range keeps its
     * value (a warning is logged for the second case). The levels go to the renderer when it is attached.
     *
     * @param reader The reader of the object holding {@code crt}.
     */
    void read(SettingsReader reader)
    {
        final SettingsReader crt = reader.getObject(MEMBER_CRT);
        on = crt.getBoolean(MEMBER_ON, on);
        for (int parameter = 0; parameter < COUNT; parameter++)
        {
            levels[parameter] = crt.getInt(PARAMETERS.get(parameter).name(), levels[parameter], 0, maxima[parameter]);
            labels[parameter] = label(parameter);
            if (renderer != null)
            {
                send(parameter);
            }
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
        send(parameter);
    }

    /**
     * Gives the value of a parameter to the renderer.
     *
     * @param parameter The parameter, from {@code 0}.
     */
    private void send(int parameter)
    {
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
