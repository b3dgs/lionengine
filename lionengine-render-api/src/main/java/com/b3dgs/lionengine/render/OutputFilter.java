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

import com.b3dgs.lionengine.RegistryIds;

/**
 * Identifier of an output filter: a registry id and its place in the chain (ADR-0006, ADR-0025, ADR-0033,
 * REQ-FILTER-001, REQ-FILTER-003).
 *
 * <p>
 * The standard filters are {@link #NONE}, {@link #BILINEAR}, {@link #HQ2X}, {@link #HQ3X} and {@link #CRT}. A custom
 * filter uses its
 * own id in the {@code namespace:name} form (each part starts with a lower-case letter, followed by lower-case
 * letters, digits, {@code _} or {@code -}) and is registered on the render backend through a {@link CustomFilter}.
 * Fallbacks, given by {@link #fallback()} (ADR-0006, ADR-0062, ADR-0169): CRT and every post filter are skipped;
 * {@code HQ3X} falls back to {@code HQ2X}, {@code HQ2X} to bilinear, bilinear and every custom scaling filter to
 * {@code NONE}; each is reported.
 * </p>
 *
 * <p>
 * Immutable and thread-safe.
 * </p>
 *
 * @param id The registry id in the {@code namespace:name} form.
 * @param kind The place of the filter in the chain.
 * @since 11.0.0
 */
public record OutputFilter(String id, FilterKind kind)
{
    /** Nearest-neighbor sampling when the logical frame is scaled. */
    public static final OutputFilter NONE = new OutputFilter("lionengine:none", FilterKind.SCALING);
    /** Bilinear sampling. */
    public static final OutputFilter BILINEAR = new OutputFilter("lionengine:bilinear", FilterKind.SCALING);
    /**
     * {@code HQ2X} pixel-art scaler of hqx ({@link Hqx}): each logical pixel becomes two by two pixels at a
     * presentation scale of 2 or more, the frame being drawn as {@link #NONE} below (ADR-0168, ADR-0169). It needs the
     * rules of {@link RenderBackend#registerHqx(HqxRules)} (ADR-0567).
     */
    public static final OutputFilter HQ2X = new OutputFilter("lionengine:hq2x", FilterKind.SCALING);
    /**
     * {@code HQ3X} pixel-art scaler of hqx ({@link Hqx}): each logical pixel becomes three by three pixels at a
     * presentation scale of 3 or more; between 2 and 3 the frame is drawn as {@link #HQ2X}, below 2 as {@link #NONE}
     * (ADR-0168, ADR-0169). It needs the rules of {@link RenderBackend#registerHqx(HqxRules)} (ADR-0567).
     */
    public static final OutputFilter HQ3X = new OutputFilter("lionengine:hq3x", FilterKind.SCALING);
    /**
     * CRT effect: scanlines on the rows of the logical frame, an aperture grille, a curvature and a vignette, tuned by
     * the parameters of {@link FilterParameter#standard(OutputFilter)} (ADR-0127, ADR-0131).
     */
    public static final OutputFilter CRT = new OutputFilter("lionengine:crt", FilterKind.POST);

    /** Ids of the standard filters. */
    private static final String[] STANDARD =
    {
        NONE.id(), BILINEAR.id(), HQ2X.id(), HQ3X.id(), CRT.id()
    };
    /** Error message of an invalid id. */
    private static final String ERROR_ID = "Invalid filter id: ";

    /**
     * Creates a filter identifier.
     *
     * @param id The registry id in the {@code namespace:name} form (never {@code null}).
     * @param kind The place of the filter in the chain (never {@code null}).
     * @throws IllegalArgumentException If {@code id} is not valid or {@code kind} is {@code null}.
     */
    public OutputFilter
    {
        if (!RegistryIds.isValid(id) || kind == null)
        {
            throw new IllegalArgumentException(ERROR_ID + id);
        }
    }

    /**
     * Returns the filter used in place of this one when a render backend does not implement it (ADR-0006, ADR-0062).
     *
     * @return {@link #HQ2X} for {@link #HQ3X}; {@link #BILINEAR} for {@link #HQ2X}; {@link #NONE} for
     *         {@link #BILINEAR} and every other scaling filter, custom ones included; {@code null} for {@link #NONE},
     *         which every backend implements, and for every post filter, which is skipped.
     */
    public OutputFilter fallback()
    {
        final OutputFilter fallback;
        if (kind == FilterKind.POST || NONE.equals(this))
        {
            fallback = null;
        }
        else if (HQ3X.equals(this))
        {
            fallback = HQ2X;
        }
        else if (HQ2X.equals(this))
        {
            fallback = BILINEAR;
        }
        else
        {
            fallback = NONE;
        }
        return fallback;
    }

    /**
     * Tells whether this has the identifier of a standard filter of the engine, whatever its kind; such an identifier
     * cannot be registered as a custom filter (ADR-0064).
     *
     * @return {@code true} for the ids of {@link #NONE}, {@link #BILINEAR}, {@link #HQ2X}, {@link #HQ3X} and
     *         {@link #CRT}, {@code false} for a custom filter.
     */
    public boolean isStandard()
    {
        boolean standard = false;
        for (int i = 0; i < STANDARD.length && !standard; i++)
        {
            standard = STANDARD[i].equals(id);
        }
        return standard;
    }
}
