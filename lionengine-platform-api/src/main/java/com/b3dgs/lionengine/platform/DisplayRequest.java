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
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.render.FilterKind;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.render.ScalingPolicy;

/**
 * Display settings requested from the platform, or applied by it (ADR-0002, ADR-0006, ADR-0046, ADR-0459,
 * REQ-DISPLAY-008).
 *
 * <p>
 * The platform owns the display state: screen mode, display mode, scaling policy, the ordered output filter chain,
 * from the logical frame to the output surface, and the vertical synchronization (ADR-0525). A request is best effort;
 * what was actually applied is reported as an {@link EffectiveResult}. Immutable and thread-safe.
 * </p>
 *
 * <p>
 * Most games start from {@link #of(ScreenMode)} and change what they need with the {@code with} methods, which return a
 * copy with one value changed and every other one kept. A settings menu changes {@link Platform#getDisplayRequest()}
 * the same way, so that it never loses a setting it does not show:
 * {@code platform.apply(platform.getDisplayRequest().withFilters(filters))}.
 * </p>
 *
 * @param screenMode The screen mode.
 * @param displayMode The display mode, {@code null} to keep the current one.
 * @param windowSize The size of the {@link ScreenMode#WINDOWED} window content, {@code null} for the logical frame
 *            size; kept by the other screen modes for the return to {@code WINDOWED} (ADR-0102).
 * @param scalingPolicy The scaling policy.
 * @param filters The ordered output filter chain, unmodifiable.
 * @param verticalSync The vertical synchronization.
 * @since 11.0.0
 */
public record DisplayRequest(ScreenMode screenMode,
                             DisplayMode displayMode,
                             WindowSize windowSize,
                             ScalingPolicy scalingPolicy,
                             List<OutputFilter> filters,
                             VerticalSync verticalSync)
{
    /** Error message of a chain of another shape. */
    private static final String ERROR_CHAIN = "Invalid filter chain, at most one scaling filter before the post "
                                              + "filters and no filter twice: ";

    /**
     * Creates the usual request of a screen mode: the current display mode, a window content of the logical frame size,
     * {@link ScalingPolicy#FIT} scaling, no filter and the vertical synchronization of the platform.
     *
     * @param screenMode The screen mode (never {@code null}).
     * @return The request.
     * @throws IllegalArgumentException If {@code screenMode} is {@code null}.
     */
    public static DisplayRequest of(ScreenMode screenMode)
    {
        return new DisplayRequest(screenMode, null, null, ScalingPolicy.FIT, Collections.emptyList());
    }

    /**
     * Creates a request with the vertical synchronization of the platform ({@link VerticalSync#DEFAULT}).
     *
     * @param screenMode The screen mode (never {@code null}).
     * @param displayMode The display mode, {@code null} to keep the current one.
     * @param windowSize The size of the {@link ScreenMode#WINDOWED} window content, {@code null} for the logical
     *            frame size.
     * @param scalingPolicy The scaling policy (never {@code null}).
     * @param filters The ordered output filter chain, copied (never {@code null}, no {@code null} element; empty for
     *            {@link OutputFilter#NONE} alone): at most one scaling filter, before every post filter, and no filter
     *            twice (ADR-0062); without a scaling filter the frame is scaled with {@link OutputFilter#NONE}.
     * @throws IllegalArgumentException If a non-nullable argument is {@code null}, a filter is {@code null}, or the
     *             chain has another shape.
     */
    public DisplayRequest(ScreenMode screenMode,
                          DisplayMode displayMode,
                          WindowSize windowSize,
                          ScalingPolicy scalingPolicy,
                          List<OutputFilter> filters)
    {
        this(screenMode, displayMode, windowSize, scalingPolicy, filters, VerticalSync.DEFAULT);
    }

    /**
     * Creates a request.
     *
     * @param screenMode The screen mode (never {@code null}).
     * @param displayMode The display mode, {@code null} to keep the current one.
     * @param windowSize The size of the {@link ScreenMode#WINDOWED} window content, {@code null} for the logical
     *            frame size.
     * @param scalingPolicy The scaling policy (never {@code null}).
     * @param filters The ordered output filter chain, copied (never {@code null}, no {@code null} element; empty for
     *            {@link OutputFilter#NONE} alone): at most one scaling filter, before every post filter, and no filter
     *            twice (ADR-0062); without a scaling filter the frame is scaled with {@link OutputFilter#NONE}.
     * @param verticalSync The vertical synchronization (never {@code null}).
     * @throws IllegalArgumentException If a non-nullable argument is {@code null}, a filter is {@code null}, or the
     *             chain has another shape.
     */
    public DisplayRequest(ScreenMode screenMode,
                          DisplayMode displayMode,
                          WindowSize windowSize,
                          ScalingPolicy scalingPolicy,
                          List<OutputFilter> filters,
                          VerticalSync verticalSync)
    {
        Checks.notNull(screenMode, "Screen mode");
        Checks.notNull(scalingPolicy, "Scaling policy");
        Checks.notNull(filters, "Filters");
        Checks.notNull(verticalSync, "Vertical synchronization");
        final List<OutputFilter> copy = new ArrayList<>(filters.size());
        final Set<OutputFilter> seen = new HashSet<>();
        boolean scaling = false;
        boolean post = false;
        for (final OutputFilter filter : filters)
        {
            Checks.notNull(filter, "Filter");
            if (filter.kind() == FilterKind.SCALING && (scaling || post) || !seen.add(filter))
            {
                throw new IllegalArgumentException(ERROR_CHAIN + filters);
            }
            scaling |= filter.kind() == FilterKind.SCALING;
            post |= filter.kind() == FilterKind.POST;
            copy.add(filter);
        }
        this.screenMode = screenMode;
        this.displayMode = displayMode;
        this.windowSize = windowSize;
        this.scalingPolicy = scalingPolicy;
        this.filters = Collections.unmodifiableList(copy);
        this.verticalSync = verticalSync;
    }

    /**
     * Returns this request with another screen mode.
     *
     * @param mode The screen mode (never {@code null}).
     * @return The changed copy.
     * @throws IllegalArgumentException If {@code mode} is {@code null}.
     */
    public DisplayRequest withScreenMode(ScreenMode mode)
    {
        return new DisplayRequest(mode, displayMode, windowSize, scalingPolicy, filters, verticalSync);
    }

    /**
     * Returns this request with another display mode.
     *
     * @param mode The display mode, {@code null} to keep the current one of the monitor.
     * @return The changed copy.
     */
    public DisplayRequest withDisplayMode(DisplayMode mode)
    {
        return new DisplayRequest(screenMode, mode, windowSize, scalingPolicy, filters, verticalSync);
    }

    /**
     * Returns this request with another window size.
     *
     * @param size The size of the {@link ScreenMode#WINDOWED} window content in device pixels, {@code null} for the
     *            logical frame size.
     * @return The changed copy.
     */
    public DisplayRequest withWindowSize(WindowSize size)
    {
        return new DisplayRequest(screenMode, displayMode, size, scalingPolicy, filters, verticalSync);
    }

    /**
     * Returns this request with another scaling policy.
     *
     * @param policy The scaling policy (never {@code null}).
     * @return The changed copy.
     * @throws IllegalArgumentException If {@code policy} is {@code null}.
     */
    public DisplayRequest withScalingPolicy(ScalingPolicy policy)
    {
        return new DisplayRequest(screenMode, displayMode, windowSize, policy, filters, verticalSync);
    }

    /**
     * Returns this request with another filter chain.
     *
     * @param chain The ordered output filter chain, copied (never {@code null}, no {@code null} element, empty for no
     *            filter): at most one scaling filter, before every post filter, and no filter twice (ADR-0062).
     * @return The changed copy.
     * @throws IllegalArgumentException If {@code chain} or a filter is {@code null}, or the chain has another shape.
     */
    public DisplayRequest withFilters(List<OutputFilter> chain)
    {
        return new DisplayRequest(screenMode, displayMode, windowSize, scalingPolicy, chain, verticalSync);
    }

    /**
     * Returns this request with another vertical synchronization.
     *
     * @param sync The vertical synchronization (never {@code null}).
     * @return The changed copy.
     * @throws IllegalArgumentException If {@code sync} is {@code null}.
     */
    public DisplayRequest withVerticalSync(VerticalSync sync)
    {
        return new DisplayRequest(screenMode, displayMode, windowSize, scalingPolicy, filters, sync);
    }
}
