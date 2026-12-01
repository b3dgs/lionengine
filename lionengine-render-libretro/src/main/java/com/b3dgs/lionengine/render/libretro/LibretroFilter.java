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
package com.b3dgs.lionengine.render.libretro;

import java.util.List;

import com.b3dgs.lionengine.render.CpuFilter;
import com.b3dgs.lionengine.render.CustomFilter;
import com.b3dgs.lionengine.render.FilterParameter;
import com.b3dgs.lionengine.render.FilterPass;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * A custom filter loaded from libretro files: passes of the libretro format and their parameters, no CPU
 * implementation (ADR-0135, REQ-FILTER-008).
 *
 * @param filter The identifier of the filter.
 * @param passes The passes (unmodifiable).
 * @param parameters The parameters, with the values of the preset as defaults (unmodifiable).
 */
record LibretroFilter(OutputFilter filter, List<FilterPass> passes, List<FilterParameter> parameters)
    implements CustomFilter
{
    /**
     * Creates the filter.
     *
     * @param filter The identifier of the filter.
     * @param passes The passes, copied.
     * @param parameters The parameters, copied.
     */
    LibretroFilter
    {
        passes = List.copyOf(passes);
        parameters = List.copyOf(parameters);
    }

    @Override
    public OutputFilter getFilter()
    {
        return filter;
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * None: the shaders are in the passes.
     * </p>
     */
    @Override
    public ResourceKey getFragmentShader()
    {
        return null;
    }

    @Override
    public List<FilterPass> getPasses()
    {
        return passes;
    }

    @Override
    public List<FilterParameter> getParameters()
    {
        return parameters;
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * None: a CPU backend skips the filter and reports it.
     * </p>
     */
    @Override
    public CpuFilter getCpuFilter()
    {
        return null;
    }
}
