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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Canvas;
import java.util.HashSet;
import java.util.Set;
import java.util.function.BiConsumer;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.platform.awt.AwtSurface;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.FrameSource;
import com.b3dgs.lionengine.render.TextureSampling;
import com.b3dgs.lionengine.render.awt.AwtRenderBackend;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs {@link SmoothTextureExample} and {@link SmoothPanel}: the sampling of its textures, and the colors drawn at a
 * zoom of 0.75 by the AWT renderer, headless (REQ-DOC-001, REQ-SPRITE-025, ADR-0643).
 */
final class SmoothTextureExampleTest
{
    /** Width of the frame. */
    private static final int WIDTH = 220;
    /** Height of the frame. */
    private static final int HEIGHT = 100;
    /** Zoom of the view. */
    private static final float ZOOM = 0.75F;
    /** Width of a picture under the zoom. */
    private static final int DRAWN = 96;

    /**
     * Draws a frame with the software renderer.
     *
     * @param scene Adds the entries of the frame.
     * @return The pixels of the logical frame.
     */
    private static int[] draw(BiConsumer<AwtRenderBackend, CommandBuffer> scene)
    {
        final HeadlessPlatform platform = new HeadlessPlatform(WIDTH, HEIGHT);
        final Canvas canvas = new Canvas();
        platform.setCapability(AwtSurface.class, () -> canvas);
        final AwtRenderBackend backend = new AwtRenderBackend(platform);
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 8);
        scene.accept(backend, commands);
        backend.present(commands);
        final int[] frame = new int[WIDTH * HEIGHT];
        backend.capture(FrameSource.LOGICAL, frame);
        return frame;
    }

    /**
     * One texture is smooth, the other one sharp as any.
     */
    @Test
    void testSampling()
    {
        final RecordingBackend backend = new RecordingBackend();
        final SmoothTextureExample example = new SmoothTextureExample(backend);

        assertEquals(TextureSampling.SHARP, backend.getSampling(example.getSharp()));
        assertEquals(TextureSampling.SMOOTH, backend.getSampling(example.getSmooth()));
    }

    /**
     * Under the zoom the sharp picture shows the colors of the drawing only, and the smooth one many between them.
     */
    @Test
    void testColors()
    {
        final int[] frame = draw((backend, commands) -> new SmoothTextureExample(backend.getTextureStore())
                .render(commands, ZOOM));
        final Set<Integer> sharp = new HashSet<>();
        final Set<Integer> smooth = new HashSet<>();
        for (int i = 0; i < frame.length; i++)
        {
            (i % WIDTH < DRAWN ? sharp : smooth).add(Integer.valueOf(frame[i]));
        }

        assertEquals(3, sharp.size());
        assertTrue(smooth.size() > 100, () -> "Colors: " + smooth.size());
    }

    /**
     * The panel that the devices check is as expected with the software renderer, and an empty frame is not.
     */
    @Test
    void testPanel()
    {
        final int[] frame = draw((backend, commands) -> new SmoothPanel(backend).render(commands, 3, 5));

        assertEquals("", SmoothPanel.check(frame, WIDTH, 3, 5));
        assertNotEquals("", SmoothPanel.check(new int[frame.length], WIDTH, 3, 5));
    }
}
