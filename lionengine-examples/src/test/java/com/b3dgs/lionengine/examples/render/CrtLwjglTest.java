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
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.composition.GameContext;
import com.b3dgs.lionengine.composition.LaunchOptions;
import com.b3dgs.lionengine.render.FilterParameter;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.runtime.ControllableClock;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests {@link CrtLwjgl}: its options and its factory without a window, and the game launched in a real GLFW window on
 * the test thread until the square has moved, where the shaders of the interlace, its vertex stage included, and the
 * tuned CRT compile and run on the OpenGL 2.1 context (REQ-DOC-001, REQ-FILTER-005, REQ-FILTER-006, ADR-0131,
 * ADR-0490).
 */
final class CrtLwjglTest
{
    /**
     * The options ask for the chain and hold the files of its shaders; the factory registers the interlace and tunes
     * the CRT.
     */
    @Test
    void testCreate()
    {
        final LaunchOptions options = CrtLwjgl.createOptions();
        assertEquals(CrtExample.CHAIN, options.display().filters());
        assertTrue(options.shaders().exists(CrtExample.VERTEX_SHADER));
        assertTrue(options.shaders().exists(CrtExample.FRAGMENT_SHADER));

        final RecordingBackend renderer = new RecordingBackend();
        final HeadlessPlatform platform = new HeadlessPlatform(options.size().width(), options.size().height());
        final GameContext context = new GameContext(options, platform, renderer, new ControllableClock());
        assertInstanceOf(MovingRectangle.class, CrtLwjgl.createScene(context));
        assertTrue(renderer.isSupported(CrtExample.INTERLACE));
        assertEquals(CrtExample.MASK, renderer.getParameter(OutputFilter.CRT, FilterParameter.CRT_MASK.name()));
    }

    /**
     * The game runs with the interlace and the CRT in the effective chain, not degraded, until it is stopped.
     */
    @Test
    @Tag("platform")
    @Tag("lwjgl")
    void testRun()
    {
        new SquareLaunch(CrtLwjgl::createScene).check(CrtLwjgl.createOptions(),
                                                      List.of(CrtExample.INTERLACE, OutputFilter.CRT));
    }
}
