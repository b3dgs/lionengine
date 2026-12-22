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

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Custom filters registered on a render backend, with the values of their parameters and those of the standard CRT
 * (ADR-0064, ADR-0131, ADR-0460, REQ-FILTER-003, REQ-FILTER-005): the rules of
 * {@link RenderBackend#register(CustomFilter)} every backend follows.
 *
 * <p>
 * A backend keeps one instance. It registers a filter in two steps, so that nothing is registered when its
 * implementation cannot be made: {@link #check(CustomFilter)} refuses an invalid filter and gives the values of its
 * parameters, then, its implementation ready (the shaders read, for a GPU backend), {@link #add(CustomFilter,
 * FilterValues)} registers it. The backend keeps the implementations itself, by identifier, and tells from them which
 * registered filters it supports. Thread: the runtime thread, not thread-safe.
 * </p>
 *
 * @since 11.0.0
 */
public final class FilterRegistry
{
    /**
     * Checks a filter argument.
     *
     * @param filter The filter.
     * @throws IllegalArgumentException If {@code filter} is {@code null}.
     */
    private static void checkFilter(OutputFilter filter)
    {
        if (filter == null)
        {
            throw new IllegalArgumentException("Filter must not be null");
        }
    }

    /** Identifiers registered, whatever their kind. */
    private final Set<String> identifiers = new HashSet<>();
    /** Values of the parameters of the CRT and of the registered filters, by identifier and kind. */
    private final Map<OutputFilter, FilterValues> values = new HashMap<>();

    /**
     * Creates a registry without custom filter, the parameters of the standard CRT at their defaults.
     */
    public FilterRegistry()
    {
        super();
        values.put(OutputFilter.CRT, new FilterValues(FilterParameter.standard(OutputFilter.CRT)));
    }

    /**
     * Checks a custom filter before its registration; nothing is registered.
     *
     * @param filter The custom filter.
     * @return The values of its parameters, each at its default, to give to {@link #add(CustomFilter, FilterValues)}.
     * @throws IllegalArgumentException If {@code filter} or its identifier is {@code null}, the identifier is a
     *             standard one, a filter with the same identifier is already registered, its parameters are
     *             {@code null}, hold {@code null} or two of the same name, its passes are refused
     *             ({@link FilterPass#check(CustomFilter)}), or it has no implementation at all: no fragment shader, no
     *             pass and no {@link CpuFilter}.
     */
    public FilterValues check(CustomFilter filter)
    {
        final OutputFilter id = filter == null ? null : filter.getFilter();
        if (id == null || id.isStandard() || identifiers.contains(id.id()))
        {
            throw new IllegalArgumentException("Invalid custom filter: " + id);
        }
        final FilterValues parameters = new FilterValues(filter.getParameters());
        final List<FilterPass> passes = FilterPass.check(filter);
        if (passes.isEmpty() && filter.getFragmentShader() == null && filter.getCpuFilter() == null)
        {
            throw new IllegalArgumentException("Custom filter without shader, pass nor CPU implementation: " + id);
        }
        return parameters;
    }

    /**
     * Registers a custom filter checked.
     *
     * @param filter The custom filter, accepted by {@link #check(CustomFilter)}.
     * @param parameters The values {@link #check(CustomFilter)} returned for it (never {@code null}).
     * @throws IllegalArgumentException If a filter with the same identifier is already registered, or
     *             {@code parameters} is {@code null}.
     */
    public void add(CustomFilter filter, FilterValues parameters)
    {
        final OutputFilter id = filter.getFilter();
        if (parameters == null || !identifiers.add(id.id()))
        {
            throw new IllegalArgumentException("Custom filter registered twice or without parameters: " + id);
        }
        values.put(id, parameters);
    }

    /**
     * Tells whether a filter is a custom filter registered with the same identifier and kind.
     *
     * @param filter The filter (never {@code null}).
     * @return {@code true} if registered, {@code false} for a standard filter.
     * @throws IllegalArgumentException If {@code filter} is {@code null}.
     */
    public boolean isRegistered(OutputFilter filter)
    {
        checkFilter(filter);
        return !filter.isStandard() && values.containsKey(filter);
    }

    /**
     * Returns the values of the parameters of a filter.
     *
     * @param filter The filter (never {@code null}).
     * @return The values of the standard CRT, or of the registered custom filter with the same identifier and kind;
     *         {@link FilterValues#NONE} for every other filter.
     * @throws IllegalArgumentException If {@code filter} is {@code null}.
     */
    public FilterValues getValues(OutputFilter filter)
    {
        checkFilter(filter);
        return values.getOrDefault(filter, FilterValues.NONE);
    }
}
