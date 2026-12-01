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
package com.b3dgs.lionengine.render;

import java.util.Arrays;
import java.util.List;

/**
 * Current values of the parameters an output filter declares, as a render backend keeps them (ADR-0131,
 * REQ-FILTER-005).
 *
 * <p>
 * Each value starts at the default of its parameter and changes only through {@link #setValue(String, float)}, which
 * refuses a value outside the range. A backend keeps one instance per filter with parameters: the standard CRT
 * ({@link FilterParameter#standard(OutputFilter)}) and each registered custom filter
 * ({@link CustomFilter#getParameters()}). Reading and setting allocate nothing. Thread: the runtime thread, not
 * thread-safe.
 * </p>
 *
 * @since 11.0.0
 */
public final class FilterValues
{
    /** Values of a filter without parameters. */
    public static final FilterValues NONE = new FilterValues(List.of());

    /** Parameters, in their declaration order. */
    private final List<FilterParameter> parameters;
    /** Current values, by parameter index. */
    private final float[] values;

    /**
     * Creates the values of a filter, each at the default of its parameter.
     *
     * @param parameters The parameters the filter declares (never {@code null}, no {@code null} element, no two with
     *            the same name); copied.
     * @throws IllegalArgumentException If the list or one of its elements is {@code null}, or two parameters have the
     *             same name.
     */
    public FilterValues(List<FilterParameter> parameters)
    {
        if (parameters == null)
        {
            throw new IllegalArgumentException("Parameters must not be null");
        }
        for (int i = 0; i < parameters.size(); i++)
        {
            if (parameters.get(i) == null)
            {
                throw new IllegalArgumentException("Parameter must not be null: " + parameters);
            }
        }
        this.parameters = List.copyOf(parameters);
        values = new float[this.parameters.size()];
        for (int i = 0; i < values.length; i++)
        {
            final FilterParameter parameter = this.parameters.get(i);
            if (indexOf(parameter.name()) != i)
            {
                throw new IllegalArgumentException("Parameter declared twice: " + parameter.name());
            }
            values[i] = parameter.defaultValue();
        }
    }

    /**
     * Returns the parameters.
     *
     * @return The parameters, in their declaration order (unmodifiable, never {@code null}).
     */
    public List<FilterParameter> getParameters()
    {
        return parameters;
    }

    /**
     * Returns the index of a parameter.
     *
     * @param name The name of the parameter.
     * @return Its index in {@link #getParameters()}, {@code -1} if no parameter has that name.
     */
    public int indexOf(String name)
    {
        for (int i = 0; i < parameters.size(); i++)
        {
            if (parameters.get(i).name().equals(name))
            {
                return i;
            }
        }
        return -1;
    }

    /**
     * Returns the current value of a parameter.
     *
     * @param index The index of the parameter in {@link #getParameters()}.
     * @return The value.
     * @throws IndexOutOfBoundsException If the index is outside the parameters.
     */
    public float getValue(int index)
    {
        return values[index];
    }

    /**
     * Returns the current value of a parameter.
     *
     * @param name The name of the parameter.
     * @return The value.
     * @throws IllegalArgumentException If no parameter has that name.
     */
    public float getValue(String name)
    {
        return values[check(name)];
    }

    /**
     * Sets the value of a parameter.
     *
     * @param name The name of the parameter.
     * @param value The value, within the range of the parameter.
     * @throws IllegalArgumentException If no parameter has that name, or the value is {@code NaN} or outside the range;
     *             nothing changes then.
     */
    public void setValue(String name, float value)
    {
        final int index = check(name);
        final FilterParameter parameter = parameters.get(index);
        if (!parameter.accepts(value))
        {
            throw new IllegalArgumentException("Value "
                                               + value
                                               + " outside ["
                                               + parameter.minimum()
                                               + ", "
                                               + parameter.maximum()
                                               + "] of the parameter "
                                               + name);
        }
        values[index] = value;
    }

    /**
     * Returns the index of a declared parameter.
     *
     * @param name The name of the parameter.
     * @return The index.
     * @throws IllegalArgumentException If no parameter has that name.
     */
    private int check(String name)
    {
        final int index = indexOf(name);
        if (index < 0)
        {
            throw new IllegalArgumentException("No filter parameter " + name + " among " + parameters);
        }
        return index;
    }

    @Override
    public String toString()
    {
        return parameters + "=" + Arrays.toString(values);
    }
}
