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
package com.b3dgs.lionengine.platform;

import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;

import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.render.RenderBackend;

/**
 * Selection of the output filters the attached render backend implements, with the reason of each replaced or skipped
 * one (ADR-0006, ADR-0062, REQ-FILTER-002), for {@link DisplayState}. Runtime thread only.
 */
final class FilterSelection
{
    /** Reason of the filters requested without backend. */
    private static final String REASON_NO_BACKEND = "Output filters not applied: no render backend attached";
    /** Reason of a filter the backend does not implement, followed by its identifier. */
    private static final String REASON_SKIPPED = "Output filter not implemented by the render backend, skipped: ";
    /** Start of the reason of a replaced filter, followed by its identifier. */
    private static final String REASON_FILTER = "Output filter ";
    /** Middle of the reason of a replaced filter, followed by the identifier of the filter used. */
    private static final String REASON_REPLACED = " not implemented by the render backend, ";

    /**
     * Adds the effective filter of a requested one to the chain, and its reason when it differs.
     *
     * @param selected The effective chain, completed.
     * @param filter The requested filter.
     * @param effective The effective filter, {@code null} if skipped.
     * @param reasons The reasons, completed.
     */
    private static void add(List<OutputFilter> selected,
                            OutputFilter filter,
                            OutputFilter effective,
                            StringJoiner reasons)
    {
        if (effective == null)
        {
            reasons.add(REASON_SKIPPED + filter.id());
        }
        else
        {
            if (!effective.equals(filter))
            {
                reasons.add(REASON_FILTER + filter.id() + REASON_REPLACED + effective.id() + " used");
            }
            if (!OutputFilter.NONE.equals(effective))
            {
                selected.add(effective);
            }
        }
    }

    /** Attached render backend, {@code null} until attached. */
    private RenderBackend backend;

    /**
     * Creates the selection, without backend.
     */
    FilterSelection()
    {
        super();
    }

    /**
     * Sets the render backend that implements the filters.
     *
     * @param backend The backend.
     */
    void setBackend(RenderBackend backend)
    {
        this.backend = backend;
    }

    /**
     * Follows the fallbacks of a filter to the first one the attached backend implements.
     *
     * @param filter The requested filter, not {@code NONE}.
     * @return The effective filter, {@code NONE} at worst for a scaling filter, {@code null} for a skipped post filter.
     */
    private OutputFilter findSupported(OutputFilter filter)
    {
        OutputFilter effective = filter;
        while (effective != null && !OutputFilter.NONE.equals(effective) && !backend.isSupported(effective))
        {
            effective = effective.fallback();
        }
        return effective;
    }

    /**
     * Keeps, for each requested filter, the first one of its fallbacks the backend implements (ADR-0006, ADR-0062).
     *
     * @param requested The requested filters.
     * @param reasons The reasons, completed with each replaced or skipped filter.
     * @return The effective filters, without {@code NONE}.
     */
    List<OutputFilter> select(List<OutputFilter> requested, StringJoiner reasons)
    {
        final List<OutputFilter> selected = new ArrayList<>(requested.size());
        boolean missing = false;
        for (final OutputFilter filter : requested)
        {
            final boolean listed = !OutputFilter.NONE.equals(filter);
            if (listed && backend == null)
            {
                missing = true;
            }
            else if (listed)
            {
                add(selected, filter, findSupported(filter), reasons);
            }
        }
        if (missing)
        {
            reasons.add(REASON_NO_BACKEND);
        }
        return selected;
    }
}
