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
package com.b3dgs.lionengine.examples.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Canvas;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.ManualLoopDriver;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.EffectiveResult;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.WindowSize;
import com.b3dgs.lionengine.platform.awt.AwtSurface;
import com.b3dgs.lionengine.render.CustomFilter;
import com.b3dgs.lionengine.render.FilterParameter;
import com.b3dgs.lionengine.render.FilterPass;
import com.b3dgs.lionengine.render.PassScale;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.awt.AwtRenderBackend;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs {@link LibretroExample} headless on the GPU fake and on the CPU renderer: the glow loaded from its packaged
 * preset, kept on a GPU backend with the parameter value of the preset, replaced by {@code NONE} and reported on the
 * CPU renderer (REQ-DOC-001, REQ-FILTER-007, REQ-FILTER-008, ADR-0135).
 */
final class LibretroExampleTest
{
    /** Window size of the current request. */
    private static final WindowSize WINDOW = new WindowSize(960, 720);
    /** Glow value of the preset. */
    private static final float PRESET_GLOW = 0.4F;

    /**
     * Creates a headless platform.
     *
     * @return The platform, not started.
     */
    private static HeadlessPlatform platform()
    {
        return new HeadlessPlatform(320,
                                    240,
                                    new DisplayRequest(ScreenMode.WINDOWED,
                                                       null,
                                                       WINDOW,
                                                       ScalingPolicy.FIT,
                                                       Collections.emptyList()),
                                    new Log().getSink());
    }

    /**
     * Installs the filter on a started platform and returns the result the listener receives.
     *
     * @param platform The platform, with its backend attached.
     * @param backend The backend.
     * @return The effective result of the request.
     */
    private static EffectiveResult install(HeadlessPlatform platform, RenderBackend backend)
    {
        final InboxSpy inbox = new InboxSpy();
        platform.start(new ManualLoopDriver(), inbox);
        final List<EffectiveResult> results = new ArrayList<>();
        LibretroExample.install(backend, LibretroExample.createResources(), platform, results::add);
        platform.iterate();
        inbox.deliverAll();
        assertEquals(WINDOW, results.get(0).requested().windowSize(), "The window size of the player is kept");
        return results.get(0);
    }

    /**
     * On a GPU backend (the recording fake), the glow is kept; its parameter starts at the value of the preset and the
     * game changes it within its range.
     */
    @Test
    void testGpuBackend()
    {
        final HeadlessPlatform platform = platform();
        final RecordingBackend backend = new RecordingBackend();
        platform.attach(backend);

        final EffectiveResult result = install(platform, backend);

        assertEquals(LibretroExample.CHAIN, result.effective().filters());
        assertFalse(result.degraded(), result::reason);
        assertEquals(List.of(new FilterParameter(LibretroExample.GLOW_PARAMETER, PRESET_GLOW, 0.0F, 1.0F)),
                     backend.getParameters(LibretroExample.GLOW));

        LibretroExample.setGlow(backend, 0.75F);

        assertEquals(0.75F, backend.getParameter(LibretroExample.GLOW, LibretroExample.GLOW_PARAMETER));
        assertThrows(IllegalArgumentException.class, () -> LibretroExample.setGlow(backend, 1.5F));
    }

    /**
     * A settings menu requests the glow when the backend can run it, and keeps the filters of the player when its
     * driver refuses the shaders (ADR-0479).
     */
    @Test
    void testChoose()
    {
        final HeadlessPlatform platform = platform();
        final RecordingBackend backend = new RecordingBackend();
        platform.attach(backend);
        LibretroExample.register(backend, LibretroExample.createResources());

        assertTrue(LibretroExample.choose(backend, platform));
        assertEquals(LibretroExample.CHAIN, platform.getDisplayRequest().filters());

        final HeadlessPlatform other = platform();
        final RecordingBackend refusing = new RecordingBackend();
        other.attach(refusing);
        LibretroExample.register(refusing, LibretroExample.createResources());
        refusing.refuse(LibretroExample.GLOW);

        assertFalse(LibretroExample.choose(refusing, other));
        assertEquals(List.of(), other.getDisplayRequest().filters());
    }

    /**
     * On the CPU renderer of the desktop, which has no version of the passes, the glow is replaced by {@code NONE} and
     * reported.
     */
    @Test
    void testCpuRenderer()
    {
        final HeadlessPlatform platform = platform();
        final Canvas canvas = new Canvas();
        platform.setCapability(AwtSurface.class, () -> canvas);
        final AwtRenderBackend backend = new AwtRenderBackend(platform);
        platform.attach(backend);

        final EffectiveResult result = install(platform, backend);

        assertEquals(Collections.emptyList(), result.effective().filters());
        assertTrue(result.degraded());
        assertTrue(result.reason().contains(LibretroExample.GLOW.id()), result.reason());
        assertEquals(PRESET_GLOW, backend.getParameter(LibretroExample.GLOW, LibretroExample.GLOW_PARAMETER));
    }

    /**
     * The packaged preset gives two libretro passes: the softened frame at the size of the logical frame, read
     * nearest-neighbor and named {@code Blur}, then the mix at the output size, reading it with linear filtering.
     */
    @Test
    void testPreset()
    {
        final RecordingBackend backend = new RecordingBackend();
        final Resources resources = LibretroExample.createResources();

        final CustomFilter filter = LibretroExample.register(backend, resources);

        assertEquals(LibretroExample.GLOW, filter.getFilter());
        assertNull(filter.getCpuFilter());
        assertEquals(List.of(new FilterPass(FilterPass.Format.LIBRETRO,
                                            LibretroExample.BLUR_SHADER,
                                            null,
                                            PassScale.SOURCE_SIZE,
                                            false,
                                            0,
                                            "Blur"),
                             new FilterPass(FilterPass.Format.LIBRETRO,
                                            LibretroExample.MIX_SHADER,
                                            null,
                                            PassScale.OUTPUT_SIZE,
                                            true,
                                            0,
                                            null)),
                     filter.getPasses());
        assertTrue(backend.isSupported(LibretroExample.GLOW));
    }
}
