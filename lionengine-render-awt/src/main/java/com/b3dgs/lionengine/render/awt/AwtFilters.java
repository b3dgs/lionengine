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
package com.b3dgs.lionengine.render.awt;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.platform.PresentationGeometry;
import com.b3dgs.lionengine.render.CpuFilter;
import com.b3dgs.lionengine.render.CustomFilter;
import com.b3dgs.lionengine.render.FilterKind;
import com.b3dgs.lionengine.render.FilterParameter;
import com.b3dgs.lionengine.render.FilterPass;
import com.b3dgs.lionengine.render.FilterValues;
import com.b3dgs.lionengine.render.OutputFilter;

/**
 * Output filters of the AWT renderer: the standard filters, the registered custom filters, the values of their
 * parameters, and the presentation of the logical frame with the effective chain (ADR-0062, ADR-0063, ADR-0064,
 * ADR-0127, ADR-0131, REQ-FILTER-001, REQ-FILTER-002, REQ-FILTER-003, REQ-FILTER-004, REQ-FILTER-005).
 *
 * <p>
 * Implemented: {@link OutputFilter#NONE}, {@link OutputFilter#BILINEAR}, {@link OutputFilter#HQ2X} and
 * {@link OutputFilter#HQ3X} (drawn by {@link com.b3dgs.lionengine.render.Hqx}, ADR-0169),
 * the post filter {@link OutputFilter#CRT} ({@link AwtCrt}), and every registered custom filter that has a CPU
 * implementation, read once at its registration, whatever its shaders and its passes (ADR-0135: a filter of passes
 * without a CPU implementation is skipped and reported). A chain of standard scaling filters is drawn by
 * {@link AwtPresenter}, a chain holding a custom filter or a post filter by {@link AwtCpuChain}. The values of the
 * parameters of the CRT and of every registered custom filter are kept here and given to its CPU implementation: each
 * default at the registration, then each change at once, before the next frame. Thread: the runtime thread.
 * </p>
 */
final class AwtFilters
{
    /**
     * Tells whether a chain runs on the CPU: it holds a custom filter or a post filter.
     *
     * @param chain The chain.
     * @return {@code true} if one of its filters is not standard or is a post filter.
     */
    private static boolean hasPasses(List<OutputFilter> chain)
    {
        for (int i = 0; i < chain.size(); i++)
        {
            final OutputFilter filter = chain.get(i);
            if (!filter.isStandard() || filter.kind() == FilterKind.POST)
            {
                return true;
            }
        }
        return false;
    }

    /** Registered custom filters by registry id. */
    private final Map<String, CustomFilter> custom = new HashMap<>();
    /** CPU implementations of the CRT and of the registered custom filters by registry id. */
    private final Map<String, CpuFilter> cpuFilters = new HashMap<>();
    /** Values of the parameters of the CRT and of the registered custom filters, by identifier and kind. */
    private final Map<OutputFilter, FilterValues> values = new HashMap<>();
    /** CPU implementation of the standard CRT. */
    private final AwtCrt crt;
    /** Presenter of the standard scaling filters, of the current logical frame size. */
    private AwtPresenter presenter;
    /** Chain run on the CPU when a custom filter or a post filter is present, of the current logical frame size. */
    private AwtCpuChain cpu;

    /**
     * Creates the filters of a logical frame.
     *
     * @param width The logical frame width in pixels.
     * @param height The logical frame height in pixels.
     */
    AwtFilters(int width, int height)
    {
        presenter = new AwtPresenter(width, height);
        cpu = new AwtCpuChain(presenter, width, height);
        crt = new AwtCrt(height);
        cpuFilters.put(OutputFilter.CRT.id(), crt);
        values.put(OutputFilter.CRT, new FilterValues(FilterParameter.standard(OutputFilter.CRT)));
    }

    /**
     * Follows a switch of the logical frame size (ADR-0451): the presenter and the CPU chain are made for the new size,
     * the CRT follows its rows; the registered filters and the values of their parameters are kept.
     *
     * @param width The logical frame width in pixels.
     * @param height The logical frame height in pixels.
     */
    void resize(int width, int height)
    {
        presenter = new AwtPresenter(width, height);
        cpu = new AwtCpuChain(presenter, width, height);
        crt.setFrameHeight(height);
    }

    /**
     * Registers a custom filter, then gives its CPU implementation, if it has one, the default value of each of its
     * parameters. Nothing is registered when it is refused.
     *
     * @param filter The custom filter.
     * @throws IllegalArgumentException If {@code filter} or its identifier is {@code null}, the identifier is a
     *             standard one, a filter with the same identifier is already registered, its parameters are
     *             {@code null}, hold {@code null} or two of the same name, or its passes are refused (ADR-0135).
     */
    void register(CustomFilter filter)
    {
        final OutputFilter id = filter == null ? null : filter.getFilter();
        if (id == null || id.isStandard() || custom.containsKey(id.id()))
        {
            throw new IllegalArgumentException("Invalid custom filter: " + id);
        }
        final FilterValues parameters = new FilterValues(filter.getParameters());
        FilterPass.check(filter);
        custom.put(id.id(), filter);
        values.put(id, parameters);
        final CpuFilter implementation = filter.getCpuFilter();
        if (implementation != null)
        {
            cpuFilters.put(id.id(), implementation);
            for (final FilterParameter parameter : parameters.getParameters())
            {
                implementation.setParameter(parameter.name(), parameter.defaultValue());
            }
        }
    }

    /**
     * Returns the CPU implementation of the filter of an effect stage (ADR-0209).
     *
     * @param filter The filter of the effect, a custom post filter.
     * @return The CPU implementation, {@code null} if the filter is not supported: not registered, of another kind, or
     *         without a CPU implementation.
     */
    CpuFilter getEffect(OutputFilter filter)
    {
        if (isSupported(filter))
        {
            return cpuFilters.get(filter.id());
        }
        return null;
    }

    /**
     * Returns the values of the parameters of a filter.
     *
     * @param filter The filter (not {@code null}).
     * @return The values of the CRT, or of the registered custom filter with the same identifier and kind;
     *         {@link FilterValues#NONE} for every other filter.
     */
    FilterValues getValues(OutputFilter filter)
    {
        return values.getOrDefault(filter, FilterValues.NONE);
    }

    /**
     * Sets the value of a parameter of a filter, then gives it to the CPU implementation of the filter, if it has one.
     *
     * @param filter The filter (not {@code null}).
     * @param name The name of the parameter.
     * @param value The value.
     * @throws IllegalArgumentException If the filter does not declare that parameter, or the value is {@code NaN} or
     *             outside its range; nothing changes then.
     */
    void setParameter(OutputFilter filter, String name, float value)
    {
        getValues(filter).setValue(name, value);
        final CpuFilter implementation = cpuFilters.get(filter.id());
        if (implementation != null)
        {
            implementation.setParameter(name, value);
        }
    }

    /**
     * Tells whether a filter is implemented.
     *
     * @param filter The filter (not {@code null}).
     * @return {@code true} for every standard filter, and for the registered custom filters, of the same kind, with a
     *         CPU implementation.
     */
    boolean isSupported(OutputFilter filter)
    {
        if (filter.isStandard())
        {
            return true;
        }
        final CustomFilter registered = custom.get(filter.id());
        return registered != null && filter.equals(registered.getFilter()) && cpuFilters.containsKey(filter.id());
    }

    /**
     * Draws the logical frame into the geometry with the effective chain; nothing for an empty geometry.
     *
     * @param graphics The graphics of the surface, in device pixels.
     * @param frame The logical frame.
     * @param geometry The presentation geometry.
     * @param chain The effective chain, filters this renderer implements.
     */
    void draw(Graphics2D graphics, BufferedImage frame, PresentationGeometry geometry, List<OutputFilter> chain)
    {
        if (geometry.width() > 0 && geometry.height() > 0)
        {
            if (hasPasses(chain))
            {
                cpu.draw(graphics, frame, geometry, chain, cpuFilters);
            }
            else
            {
                presenter.draw(graphics, frame, geometry, AwtPresenter.getScalingFilter(chain));
            }
        }
    }
}
