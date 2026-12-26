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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.render.FilterKind;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.render.ScalingPolicy;

/**
 * Test {@link DisplayRequest} and {@link EffectiveResult} (REQ-DISPLAY-008, ADR-0046).
 */
final class DisplayRequestTest
{
    /**
     * The filter chain is copied and cannot be modified.
     */
    @Test
    void testFiltersCopied()
    {
        final List<OutputFilter> filters = new ArrayList<>(Arrays.asList(OutputFilter.BILINEAR, OutputFilter.CRT));
        final DisplayRequest request = new DisplayRequest(ScreenMode.WINDOWED, null, null, ScalingPolicy.FIT, filters);
        filters.clear();

        assertEquals(List.of(OutputFilter.BILINEAR, OutputFilter.CRT), request.filters());
        assertNull(request.displayMode());
        final List<OutputFilter> chain = request.filters();
        assertThrows(UnsupportedOperationException.class, chain::clear);
    }

    /**
     * Requests with the same fields are equal.
     */
    @Test
    void testEquality()
    {
        final DisplayMode mode = new DisplayMode(1280, 720, 60, 32);

        assertEquals(new DisplayRequest(ScreenMode.FULL_SCREEN, mode, null, ScalingPolicy.INTEGER, List.of()),
                     new DisplayRequest(ScreenMode.FULL_SCREEN, mode, null, ScalingPolicy.INTEGER, List.of()));
    }

    /**
     * Missing mandatory fields and {@code null} filters are rejected.
     */
    @Test
    void testInvalid()
    {
        final List<OutputFilter> empty = List.of();
        final List<OutputFilter> withNull = Collections.singletonList(null);

        assertThrows(IllegalArgumentException.class, () -> new DisplayRequest(null,
                                                                              null,
                                                                              null,
                                                                              ScalingPolicy.FIT,
                                                                              empty));
        assertThrows(IllegalArgumentException.class,
                     () -> new DisplayRequest(ScreenMode.WINDOWED, null, null, null, empty));
        assertThrows(IllegalArgumentException.class,
                     () -> new DisplayRequest(ScreenMode.WINDOWED, null, null, ScalingPolicy.FIT, null));
        assertThrows(IllegalArgumentException.class,
                     () -> new DisplayRequest(ScreenMode.WINDOWED, null, null, ScalingPolicy.FIT, withNull));
    }

    /**
     * A chain holds at most one scaling filter, before the post filters, and no filter twice (ADR-0062); a chain of
     * post filters alone is valid.
     */
    @Test
    void testChainShape()
    {
        final OutputFilter glow = new OutputFilter("game:glow", FilterKind.POST);
        final List<OutputFilter> twoScaling = List.of(OutputFilter.HQ2X, OutputFilter.BILINEAR);
        final List<OutputFilter> postFirst = List.of(OutputFilter.CRT, OutputFilter.BILINEAR);
        final List<OutputFilter> twice = List.of(OutputFilter.CRT, OutputFilter.CRT);
        final List<OutputFilter> noneTwice = List.of(OutputFilter.NONE, OutputFilter.NONE);

        final List<OutputFilter> posts = List.of(OutputFilter.CRT, glow);
        final List<OutputFilter> scaled = List.of(OutputFilter.NONE, OutputFilter.CRT);

        assertEquals(posts, new DisplayRequest(ScreenMode.WINDOWED, null, null, ScalingPolicy.FIT, posts).filters());
        assertEquals(scaled, new DisplayRequest(ScreenMode.WINDOWED, null, null, ScalingPolicy.FIT, scaled).filters());
        assertThrows(IllegalArgumentException.class,
                     () -> new DisplayRequest(ScreenMode.WINDOWED, null, null, ScalingPolicy.FIT, twoScaling));
        assertThrows(IllegalArgumentException.class,
                     () -> new DisplayRequest(ScreenMode.WINDOWED, null, null, ScalingPolicy.FIT, postFirst));
        assertThrows(IllegalArgumentException.class,
                     () -> new DisplayRequest(ScreenMode.WINDOWED, null, null, ScalingPolicy.FIT, twice));
        assertThrows(IllegalArgumentException.class,
                     () -> new DisplayRequest(ScreenMode.WINDOWED, null, null, ScalingPolicy.FIT, noneTwice));
    }

    /**
     * The vertical synchronization is the one of the platform unless given, is kept by the other changes, and cannot be
     * {@code null} (ADR-0525).
     */
    @Test
    void testVerticalSync()
    {
        final DisplayRequest request = DisplayRequest.of(ScreenMode.WINDOWED);
        assertEquals(VerticalSync.DEFAULT, request.verticalSync());

        final DisplayRequest off = request.withVerticalSync(VerticalSync.OFF);
        assertEquals(VerticalSync.OFF, off.verticalSync());
        assertEquals(request, off.withVerticalSync(VerticalSync.DEFAULT));
        assertEquals(VerticalSync.OFF,
                     off.withScreenMode(ScreenMode.FULL_SCREEN)
                        .withDisplayMode(new DisplayMode(1280, 720, 60, 32))
                        .withWindowSize(new WindowSize(640, 480))
                        .withScalingPolicy(ScalingPolicy.INTEGER)
                        .withFilters(List.of(OutputFilter.CRT))
                        .verticalSync());
        assertThrows(IllegalArgumentException.class, () -> request.withVerticalSync(null));
    }

    /**
     * An effective result keeps both requests, the flag and the reason.
     */
    @Test
    void testEffectiveResult()
    {
        final List<OutputFilter> none = List.of();
        final DisplayRequest requested = new DisplayRequest(ScreenMode.FULL_SCREEN,
                                                            null,
                                                            null,
                                                            ScalingPolicy.INTEGER,
                                                            none);
        final DisplayRequest effective = new DisplayRequest(ScreenMode.FULL_WINDOW,
                                                            null,
                                                            null,
                                                            ScalingPolicy.FIT,
                                                            none);
        final EffectiveResult result = new EffectiveResult(requested, effective, true, "exclusive mode refused");

        assertEquals(requested, result.requested());
        assertEquals(effective, result.effective());
        assertTrue(result.degraded());
        assertEquals("exclusive mode refused", result.reason());
        assertThrows(IllegalArgumentException.class, () -> new EffectiveResult(requested, effective, false, null));
        assertThrows(IllegalArgumentException.class, () -> new EffectiveResult(null, effective, false, ""));
        assertThrows(IllegalArgumentException.class, () -> new EffectiveResult(requested, null, false, ""));
    }

    /**
     * The usual request of a screen mode keeps the display mode, opens a window of the logical frame size, and scales
     * with {@code FIT}, without filter (ADR-0459).
     */
    @Test
    void testOf()
    {
        assertEquals(new DisplayRequest(ScreenMode.FULL_WINDOW, null, null, ScalingPolicy.FIT, List.of()),
                     DisplayRequest.of(ScreenMode.FULL_WINDOW));
        assertThrows(IllegalArgumentException.class, () -> DisplayRequest.of(null));
    }

    /**
     * Each {@code with} method changes one value and keeps the others (ADR-0459).
     */
    @Test
    void testWith()
    {
        final DisplayMode mode = new DisplayMode(1280, 720, 60, 32);
        final WindowSize size = new WindowSize(640, 480);
        final List<OutputFilter> filters = List.of(OutputFilter.HQ2X, OutputFilter.CRT);
        final DisplayRequest request = new DisplayRequest(ScreenMode.FULL_SCREEN,
                                                          mode,
                                                          size,
                                                          ScalingPolicy.STRETCH,
                                                          filters);

        assertEquals(request,
                     DisplayRequest.of(ScreenMode.WINDOWED)
                                   .withScreenMode(ScreenMode.FULL_SCREEN)
                                   .withDisplayMode(mode)
                                   .withWindowSize(size)
                                   .withScalingPolicy(ScalingPolicy.STRETCH)
                                   .withFilters(filters));
        assertEquals(DisplayRequest.of(ScreenMode.WINDOWED),
                     request.withScreenMode(ScreenMode.WINDOWED)
                            .withDisplayMode(null)
                            .withWindowSize(null)
                            .withScalingPolicy(ScalingPolicy.FIT)
                            .withFilters(List.of()));
        assertThrows(IllegalArgumentException.class, () -> request.withScreenMode(null));
        assertThrows(IllegalArgumentException.class, () -> request.withScalingPolicy(null));
        assertThrows(IllegalArgumentException.class, () -> request.withFilters(null));
    }
}
