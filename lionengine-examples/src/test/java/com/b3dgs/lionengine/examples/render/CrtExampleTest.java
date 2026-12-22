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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Canvas;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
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
import com.b3dgs.lionengine.render.CpuFilter;
import com.b3dgs.lionengine.render.FilterParameter;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.awt.AwtRenderBackend;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs {@link CrtExample} headless on the GPU fake and on the CPU renderer: the tuned CRT and the interlace filter in
 * the effective chain, the values the game set kept by the backend, the interlace alternating its rows on the CPU, and
 * its shaders packaged with the classes (REQ-DOC-001, REQ-FILTER-005, REQ-FILTER-006, ADR-0131).
 */
final class CrtExampleTest
{
    /** Window size of the current request. */
    private static final WindowSize WINDOW = new WindowSize(960, 720);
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
     * Installs the filters on a started platform and returns the result the listener receives.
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
        CrtExample.install(backend, platform, results::add);
        platform.iterate();
        inbox.deliverAll();
        assertEquals(WINDOW, results.get(0).requested().windowSize(), "The window size of the player is kept");
        return results.get(0);
    }

    /**
     * Reads a packaged shader.
     *
     * @param resources The resources of the example.
     * @param key The shader.
     * @return The text.
     * @throws IOException If it cannot be read.
     */
    private static String read(Resources resources, ResourceKey key) throws IOException
    {
        try (InputStream input = resources.open(key))
        {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    /**
     * On a GPU backend (the recording fake), the interlace is kept, with the CRT after it; the backend keeps the CRT
     * values the game chose and the default strength of the interlace, which the game changes within its range.
     */
    @Test
    void testGpuBackend()
    {
        final HeadlessPlatform platform = platform();
        final RecordingBackend backend = new RecordingBackend(OutputFilter.CRT);
        platform.attach(backend);

        final EffectiveResult result = install(platform, backend);

        assertEquals(List.of(CrtExample.INTERLACE, OutputFilter.CRT), result.effective().filters());
        assertFalse(result.degraded());
        assertEquals(CrtExample.SCANLINE, backend.getParameter(OutputFilter.CRT, "scanline"));
        assertEquals(CrtExample.MASK, backend.getParameter(OutputFilter.CRT, "mask"));
        assertEquals(CrtExample.CURVATURE, backend.getParameter(OutputFilter.CRT, "curvature"));
        assertEquals(FilterParameter.CRT_VIGNETTE.defaultValue(), backend.getParameter(OutputFilter.CRT, "vignette"));
        assertEquals(List.of(CrtExample.STRENGTH), backend.getParameters(CrtExample.INTERLACE));
        assertEquals(0.25F, backend.getParameter(CrtExample.INTERLACE, "strength"));

        CrtExample.setStrength(backend, 0.75F);

        assertEquals(0.75F, backend.getParameter(CrtExample.INTERLACE, "strength"));
        assertThrows(IllegalArgumentException.class, () -> CrtExample.setStrength(backend, 1.5F));
    }

    /**
     * On the CPU renderer of the desktop, the interlace and the CRT are both applied.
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

        assertEquals(List.of(CrtExample.INTERLACE, OutputFilter.CRT), result.effective().filters());
        assertFalse(result.degraded());
        assertEquals(CrtExample.MASK, backend.getParameter(OutputFilter.CRT, "mask"));
    }

    /**
     * The CPU version darkens the odd rows at its first call and the even rows at the next one, by the strength it
     * receives, opaque.
     */
    @Test
    void testInterlace()
    {
        final CpuFilter interlace = new CrtExample().getCpuFilter();
        final int[] source =
        {
            0xFFFFFFFF, 0xFF808080,
            0xFFFFFFFF, 0xFF808080
        };
        final int[] target = new int[4];
        interlace.setParameter("strength", 0.25F);

        interlace.apply(source, 2, 2, target, 2, 2);
        assertArrayEquals(new int[]
        {
            0xFFFFFFFF, 0xFF808080, 0xFFBFBFBF, 0xFF606060
        }, target);

        interlace.setParameter("strength", 1.0F);
        interlace.setParameter("unknown", 0.5F);
        interlace.apply(source, 2, 2, target, 2, 2);
        assertArrayEquals(new int[]
        {
            0xFF000000, 0xFF000000, 0xFFFFFFFF, 0xFF808080
        }, target);
    }

    /**
     * The shaders are packaged with the classes: the vertex stage reads the frame count, the fragment stage the
     * strength; a shader that is not packaged is reported.
     *
     * @throws IOException If a shader cannot be read.
     */
    @Test
    void testShaders() throws IOException
    {
        final Resources resources = CrtExample.createResources();

        assertTrue(read(resources, CrtExample.VERTEX_SHADER).contains("uniform int u_frameCount;"));
        assertTrue(read(resources, CrtExample.FRAGMENT_SHADER).contains("uniform float strength;"));
        final ResourceKey missing = new ResourceKey("shaders/missing.frag");
        assertThrows(IOException.class, () -> CrtFiles.open(missing));
    }
}
