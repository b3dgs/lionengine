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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Canvas;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.PngDecoder;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.awt.AwtSurface;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.awt.AwtRenderBackend;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.file.FileStorageProvider;
import com.b3dgs.lionengine.runtime.ControllableClock;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;

/**
 * Saves screenshots headless, over the AWT renderer drawing into images in memory, and reads the files back with
 * {@link PngDecoder} (REQ-FE-004, REQ-DOC-001, ADR-0199).
 */
final class ScreenshotExampleTest
{
    /** Duration of one display frame at 60 Hz, in nanoseconds. */
    private static final long FRAME_NANOS = 16_666_667L;
    /** Color of the bars and of the cleared frame. */
    private static final int BLACK = 0xFF000000;

    /**
     * Creates a headless platform with an AWT surface whose canvas is never shown.
     *
     * @return The platform.
     */
    private static HeadlessPlatform platform()
    {
        final HeadlessPlatform platform = new HeadlessPlatform(MovingRectangleDesktop.WIDTH,
                                                               MovingRectangleDesktop.HEIGHT,
                                                               new DisplayRequest(ScreenMode.WINDOWED,
                                                                                  null,
                                                                                  null,
                                                                                  ScalingPolicy.FIT,
                                                                                  Collections.emptyList()),
                                                               new Log().getSink());
        final Canvas canvas = new Canvas();
        platform.setCapability(AwtSurface.class, () -> canvas);
        return platform;
    }

    /**
     * Reads a screenshot back.
     *
     * @param folder The folder of the files.
     * @param key The key written.
     * @return The image.
     * @throws IOException If the file cannot be read.
     */
    private static PixelBuffer read(File folder, ResourceKey key) throws IOException
    {
        try (InputStream input = new Resources(new FileStorageProvider(folder)).open(key))
        {
            return new PngDecoder().decode(input);
        }
    }

    /**
     * Two saves write {@code screenshot-1.png} and {@code screenshot-2.png}, which read back to the pixels of the
     * frame: the square on the bars-free cleared frame.
     *
     * @param folder The folder of the files.
     * @throws IOException If a file cannot be read.
     */
    @Test
    void testSave(@TempDir File folder) throws IOException
    {
        final HeadlessPlatform platform = platform();
        final AwtRenderBackend backend = new AwtRenderBackend(platform);
        platform.attach(backend);
        final Resources resources = new Resources(new FileStorageProvider(folder));
        final ScreenshotExample example = new ScreenshotExample(resources, backend, platform);
        final CommandBuffer commands =
                new CommandBuffer(MovingRectangleDesktop.WIDTH,
                                                              MovingRectangleDesktop.HEIGHT,
                                                              2);
        final MovingRectangle square = new MovingRectangle(backend.getTextureStore(),
                                                           commands,
                                                           MovingRectangleDesktop.WIDTH,
                                                           MovingRectangleDesktop.HEIGHT);
        square.enter();
        assertThrows(IllegalStateException.class, example::save);
        square.render(0.0, 0.0);
        backend.present(commands);

        final ResourceKey first = example.save();
        final ResourceKey second = example.save();

        assertEquals(ScreenshotExample.getKey(1), first);
        assertEquals(ScreenshotExample.getKey(2), second);
        final PixelBuffer image = read(folder, first);
        assertEquals(platform.getSurfaceWidth(), image.getWidth());
        assertEquals(platform.getSurfaceHeight(), image.getHeight());
        final int centerY = image.getHeight() / 2;
        final int squareX = (int) Math.round(image.getWidth() * square.getX() / MovingRectangleDesktop.WIDTH);
        assertEquals(MovingRectangle.COLOR, image.getPixel(squareX + 1, centerY));
        assertEquals(BLACK, image.getPixel(image.getWidth() - 1, 0));
        assertEquals(image.getPixel(squareX + 1, centerY), read(folder, second).getPixel(squareX + 1, centerY));
        square.dispose();
    }

    /**
     * The game saves a screenshot on {@code F12}, after the present, and not before the key.
     *
     * @param folder The folder of the files.
     * @throws IOException If a file cannot be read.
     */
    @Test
    void testKey(@TempDir File folder) throws IOException
    {
        final HeadlessPlatform platform = platform();
        final AwtRenderBackend backend = new AwtRenderBackend(platform);
        platform.attach(backend);
        final Resources resources = new Resources(new FileStorageProvider(folder));
        final ControllableClock clock = new ControllableClock();
        final ScreenshotDesktop.Game game = ScreenshotDesktop.Game.wire(platform,
                                                                        backend,
                                                                        resources,
                                                                        clock,
                                                                        new Log());
        platform.start(game.loop(), game.loop().getInbox());
        platform.iterate();
        clock.advance(FRAME_NANOS);
        platform.iterate();
        assertFalse(resources.exists(ScreenshotExample.getKey(1)));

        game.input().press(Key.F12);
        clock.advance(FRAME_NANOS);
        platform.iterate();
        game.input().release(Key.F12);
        clock.advance(FRAME_NANOS);
        platform.iterate();

        assertTrue(resources.exists(ScreenshotExample.getKey(1)));
        assertFalse(resources.exists(ScreenshotExample.getKey(2)));
        assertEquals(platform.getSurfaceWidth(), read(folder, ScreenshotExample.getKey(1)).getWidth());
        game.scenes().clear();
    }
}
