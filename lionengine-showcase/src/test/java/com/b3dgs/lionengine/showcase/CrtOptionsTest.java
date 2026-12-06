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
package com.b3dgs.lionengine.showcase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.FilterParameter;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Test the CRT choices of {@link CrtOptions} and of {@link DisplayOptions}: the default look, every level inside the
 * range of its parameter, the wrap-around and the request of the filter (REQ-FILTER-001, REQ-FILTER-005, ADR-0131,
 * ADR-0138).
 */
final class CrtOptionsTest
{
    /** The texts, in English. */
    private static final GameStrings STRINGS = TestStrings.create();
    /** Logical frame width. */
    private static final int WIDTH = 320;
    /** Logical frame height. */
    private static final int HEIGHT = 180;
    /** Labels of the default values. */
    private static final List<String> DEFAULT_LABELS = List.of("30%", "0%", "3%", "20%");

    /** The platform. */
    private HeadlessPlatform platform;
    /** The renderer, which implements the CRT and refuses a value out of range. */
    private RecordingBackend renderer;
    /** The display options. */
    private DisplayOptions display;

    /**
     * Creates the platform, the renderer and the display options of each test.
     */
    @BeforeEach
    void prepare()
    {
        platform = new HeadlessPlatform(WIDTH,
                                        HEIGHT,
                                        DisplayOptions.initialRequest(WIDTH, HEIGHT),
                                        new Log().getSink());
        platform.setDisplayModes(List.of(new DisplayMode(1280, 720, 60, 32)));
        renderer = new RecordingBackend(OutputFilter.CRT);
        platform.attach(renderer);
        final GameLoop loop = new GameLoop(LoopConfig.DEFAULT, () -> 0L, new Log(), step ->
        {
            // Nothing is updated.
        }, (alpha, delta) -> renderer.present(new CommandBuffer(WIDTH, HEIGHT, 1)));
        platform.start(loop, loop.getInbox());
        display = new DisplayOptions(platform, WIDTH, HEIGHT);
    }

    /**
     * The CRT is not offered until it is enabled: no label, no value and no effect.
     */
    @Test
    void testNotOffered()
    {
        assertFalse(display.hasCrt());
        assertFalse(display.isCrtOn());
        assertEquals("OFF", display.getCrtLabel(STRINGS));
        assertEquals("", display.getCrtParameterLabel(DisplayOptions.CRT_MASK));

        display.toggleCrt();
        display.cycleCrtParameter(DisplayOptions.CRT_MASK, 1);

        assertFalse(display.isCrtOn());
        assertEquals(0.0F, renderer.getParameter(OutputFilter.CRT, FilterParameter.CRT_MASK.name()), 0.0F);
    }

    /**
     * Enabled, the CRT is off and at the default look of the engine: the levels give the defaults of the parameters
     * exactly.
     */
    @Test
    void testDefaults()
    {
        display.enableCrt(renderer);
        final CrtOptions options = new CrtOptions(renderer);

        assertTrue(display.hasCrt());
        assertFalse(display.isCrtOn());
        for (int parameter = 0; parameter < CrtOptions.COUNT; parameter++)
        {
            assertEquals(DEFAULT_LABELS.get(parameter), display.getCrtParameterLabel(parameter));
            assertEquals(FilterParameter.standard(OutputFilter.CRT).get(parameter).defaultValue(),
                         options.getValue(parameter),
                         0.0F);
        }
    }

    /**
     * Every level of every parameter is accepted by the renderer, in the range of the parameter, and going on past the
     * last level comes back to the first.
     */
    @Test
    void testEveryLevel()
    {
        final CrtOptions options = new CrtOptions(renderer);
        for (int parameter = 0; parameter < CrtOptions.COUNT; parameter++)
        {
            final FilterParameter standard = FilterParameter.standard(OutputFilter.CRT).get(parameter);
            final float start = options.getValue(parameter);
            int levels = 0;
            do
            {
                options.cycle(parameter, 1);
                levels++;
                assertTrue(standard.accepts(options.getValue(parameter)), standard.name() + " " + levels);
            }
            while (Float.compare(options.getValue(parameter), start) != 0 && levels < 100);

            assertEquals(parameter == 2 ? 26 : 11, levels, standard.name());
            options.cycle(parameter, -1);
            assertTrue(standard.accepts(options.getValue(parameter)));
        }
    }

    /**
     * A value set from the menu reaches the renderer at once, the label is a percentage, and going back from the first
     * level gives the last.
     */
    @Test
    void testCycle()
    {
        display.enableCrt(renderer);

        display.cycleCrtParameter(DisplayOptions.CRT_SCANLINE, 1);
        assertEquals("40%", display.getCrtParameterLabel(DisplayOptions.CRT_SCANLINE));
        assertEquals(0.4F, renderer.getParameter(OutputFilter.CRT, "scanline"), 0.0F);

        display.cycleCrtParameter(DisplayOptions.CRT_MASK, -1);
        assertEquals("100%", display.getCrtParameterLabel(DisplayOptions.CRT_MASK));
        assertEquals(1.0F, renderer.getParameter(OutputFilter.CRT, "mask"), 0.0F);

        display.cycleCrtParameter(DisplayOptions.CRT_CURVATURE, -3);
        assertEquals("0%", display.getCrtParameterLabel(DisplayOptions.CRT_CURVATURE));
        display.cycleCrtParameter(DisplayOptions.CRT_CURVATURE, -1);
        assertEquals("25%", display.getCrtParameterLabel(DisplayOptions.CRT_CURVATURE));
        assertEquals(0.25F, renderer.getParameter(OutputFilter.CRT, "curvature"), 0.0F);
    }

    /**
     * Switching the CRT on requests it with the display, and off requests none; the other display choices keep it.
     */
    @Test
    void testRequest()
    {
        display.enableCrt(renderer);

        display.toggleCrt();
        platform.iterate();
        assertTrue(display.isCrtOn());
        assertEquals("ON", display.getCrtLabel(STRINGS));
        assertEquals(List.of(OutputFilter.CRT), platform.getEffectiveResult().effective().filters());

        display.cycleResolution(1);
        platform.iterate();
        assertEquals(List.of(OutputFilter.CRT), platform.getEffectiveResult().effective().filters());

        display.toggleCrt();
        platform.iterate();
        assertEquals("OFF", display.getCrtLabel(STRINGS));
        assertTrue(platform.getEffectiveResult().effective().filters().isEmpty());
    }
}
