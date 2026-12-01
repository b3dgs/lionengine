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
package com.b3dgs.lionengine.examples.graphics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.ControllableClock;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.runtime.SceneManager;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Test of {@link DesertRun} with the desktop files of {@link DesertFiles}, on the headless platform: the packaged
 * JPEG and PNG decoded through the image cache, the backdrop and the animated runner drawn each frame, and the images
 * released when the scenes are cleared (REQ-SPRITE-009, REQ-RES-002, REQ-DOC-001, ADR-0116).
 */
final class DesertRunTest
{
    /** Duration of a frame at 60 Hz, in nanoseconds. */
    private static final long FRAME_NANOS = 16_666_667L;
    /** Largest difference per channel of a JPEG pixel. */
    private static final int TOLERANCE = 8;

    /**
     * Checks that a pixel is within the tolerance of the expected color on every channel.
     *
     * @param expected The expected pixel, packed {@code 0xAARRGGBB}.
     * @param actual The actual pixel.
     */
    private static void assertClose(int expected, int actual)
    {
        for (int shift = 0; shift < Integer.SIZE; shift += Byte.SIZE)
        {
            final int difference = Math.abs((expected >>> shift & 0xFF) - (actual >>> shift & 0xFF));
            assertTrue(difference <= TOLERANCE, () -> Integer.toHexString(actual));
        }
    }

    /**
     * The packaged images decode to their sizes and colors: the JPEG through ImageIO, the PNG sheet through the
     * built-in decoder, with its transparent background.
     */
    @Test
    void testImages()
    {
        final RecordingBackend backend = new RecordingBackend();
        final ImageCache cache = DesertFiles.createCache(backend.getTextureStore());
        final Image backdrop = cache.load(DesertRun.BACKDROP);
        final Image runner = cache.load(DesertRun.RUNNER_IMAGE);

        assertEquals(DesertRun.WIDTH, backdrop.getWidth());
        assertEquals(DesertRun.HEIGHT, backdrop.getHeight());
        // Top of the sky, then the sun.
        assertClose(0xFF3F76C6, backdrop.getPixel(0, 0));
        assertClose(0xFFFFF4C7, backdrop.getPixel(258, 48));
        assertEquals(DesertRun.CELL_WIDTH * DesertRun.RUN.getFrameCount(), runner.getWidth());
        assertEquals(DesertRun.CELL_HEIGHT, runner.getHeight());
        assertEquals(0x00000000, runner.getPixel(0, 0));
        assertEquals(0xFFC82830, runner.getPixel(12, 14));

        backdrop.release();
        runner.release();
        assertEquals(0, cache.size());
    }

    /**
     * The resources hold the two images only; a missing packaged file is a resource error, and a file that is not
     * packaged cannot be opened.
     */
    @Test
    void testResources()
    {
        final Resources resources = DesertFiles.createResources();
        final ResourceKey absent = new ResourceKey("absent.png");

        assertThrows(IOException.class, () -> DesertFiles.open(absent));
        assertTrue(resources.exists(DesertRun.BACKDROP));
        assertTrue(resources.exists(DesertRun.RUNNER_IMAGE));
        assertFalse(resources.exists(absent));
        assertThrows(ResourceException.class, () -> resources.open(absent));
    }

    /**
     * The runner crosses the frame and loops its poses over the backdrop; clearing the scenes releases the images
     * and their textures.
     */
    @Test
    void testRun()
    {
        final HeadlessPlatform platform = new HeadlessPlatform(DesertRun.WIDTH,
                                                               DesertRun.HEIGHT,
                                                               new DisplayRequest(ScreenMode.WINDOWED,
                                                                                  null,
                                                                                  null,
                                                                                  ScalingPolicy.FIT,
                                                                                  Collections.emptyList()),
                                                               new Log().getSink());
        final RecordingBackend backend = new RecordingBackend();
        platform.attach(backend);
        final ImageCache cache = DesertFiles.createCache(backend.getTextureStore());
        final CommandBuffer commands = new CommandBuffer(DesertRun.WIDTH, DesertRun.HEIGHT, 4);
        final DesertRun desert = new DesertRun(cache, commands);
        final SceneManager scenes = new SceneManager();
        scenes.switchTo(desert);
        final ControllableClock clock = new ControllableClock();
        final GameLoop loop = new GameLoop(LoopConfig.DEFAULT, clock, new Log(), scenes, (alpha, delta) ->
        {
            commands.clear();
            scenes.render(alpha, delta);
            backend.present(commands);
        });
        platform.start(loop, loop.getInbox());

        platform.iterate();
        for (int frame = 0; frame < 60; frame++)
        {
            clock.advance(FRAME_NANOS);
            platform.iterate();
        }

        assertEquals(2, cache.size());
        // The 60 Hz step is rounded to whole nanoseconds: 60 steps move the runner slightly more than 48 pixels.
        assertEquals(DesertRun.START + DesertRun.SPEED, desert.getX(), 1e-5);
        assertEquals(2, desert.getPose());
        final List<RecordedCommand> last = backend.getLastFrame();
        assertEquals(2, last.size());
        final RecordedCommand backdrop = last.get(0);
        assertEquals(DesertRun.WIDTH, backdrop.getSourceWidth());
        assertEquals(DesertRun.HEIGHT, backdrop.getSourceHeight());
        assertEquals(0.0F, backdrop.getX());
        assertEquals(0.0F, backdrop.getY());
        final RecordedCommand runner = last.get(1);
        assertEquals(2 * DesertRun.CELL_WIDTH, runner.getSourceX());
        assertEquals(DesertRun.CELL_WIDTH, runner.getSourceWidth());
        assertEquals(DesertRun.CELL_HEIGHT, runner.getSourceHeight());
        assertEquals((float) DesertRun.GROUND, runner.getY());
        assertTrue(backend.isAlive(runner.getTexture()));

        scenes.clear();
        assertEquals(0, cache.size());
        assertFalse(backend.isAlive(runner.getTexture()));
        assertFalse(backend.isAlive(backdrop.getTexture()));
    }

    /**
     * The runner comes back on the left once it has left the frame on the right.
     */
    @Test
    void testWrap()
    {
        final RecordingBackend backend = new RecordingBackend();
        final DesertRun desert = new DesertRun(DesertFiles.createCache(backend.getTextureStore()),
                                               new CommandBuffer(DesertRun.WIDTH, DesertRun.HEIGHT, 4));
        desert.enter();
        final double crossing = (DesertRun.WIDTH + DesertRun.CELL_WIDTH) / DesertRun.SPEED;
        desert.update(crossing - 0.5);
        final double before = desert.getX();
        desert.update(1.0);

        assertTrue(before < DesertRun.WIDTH + DesertRun.CELL_WIDTH / 2.0);
        assertEquals(before + DesertRun.SPEED - DesertRun.WIDTH - DesertRun.CELL_WIDTH, desert.getX(), 1e-9);
        desert.exit();
        desert.dispose();
    }
}
