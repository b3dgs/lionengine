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
package com.b3dgs.lionengine.examples.raster;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.awt.GraphicsEnvironment;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.PlatformRequirement;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.WindowSize;
import com.b3dgs.lionengine.platform.awt.AwtPlatform;
import com.b3dgs.lionengine.platform.lwjgl.LwjglPlatform;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.FrameSource;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.awt.AwtRenderBackend;
import com.b3dgs.lionengine.render.opengl.GlContext;
import com.b3dgs.lionengine.render.opengl.GlRenderBackend;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * Runs the LWJGL launcher of the raster effects example in a real GLFW window drawn with OpenGL, and compares the
 * frames of the scene drawn by the OpenGL renderer with those of the AWT renderer, pixel by pixel (platform test,
 * REQ-RASTER-001, REQ-RASTER-002, REQ-RASTER-004, REQ-RASTER-005, REQ-DOC-001, ADR-0124, ADR-0245, ADR-0249).
 *
 * <p>
 * Neither frame is read from the screen: each is the logical frame read through the capture of its renderer right
 * after a present (ADR-0199). Without GLFW the tests are skipped, as the other LWJGL examples are.
 * </p>
 */
@Tag("platform")
@Tag("lwjgl")
final class RasterEffectsLwjglTest
{
    /** Width of the frame. */
    private static final int WIDTH = RasterEffectsExample.WIDTH;
    /** Height of the frame. */
    private static final int HEIGHT = RasterEffectsExample.HEIGHT;
    /** Frames compared. */
    private static final int FRAMES = 12;
    /** Steps played between two frames compared: the twelve frames cover the way out and the way back of the hero. */
    private static final int STRIDE = 53;
    /** Mask of the red, green and blue of a pixel. */
    private static final int RGB = 0xFFFFFF;

    /**
     * Creates the test.
     */
    RasterEffectsLwjglTest()
    {
        super();
    }

    /**
     * Presents frames of the scene on a platform and reads each logical frame through the capture of its renderer,
     * the scene playing {@link #STRIDE} steps between two of them.
     *
     * @param platform The platform with the renderer attached.
     * @param backend The renderer.
     * @return The frames.
     */
    private static List<int[]> frames(Platform platform, RenderBackend backend)
    {
        final Resources resources = RasterArt.createResources();
        final ImageCache cache = new ImageCache(resources, backend.getTextureStore());
        final RasterEffectsExample scene = new RasterEffectsExample(resources, cache, backend.getTextureStore());
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, RasterEffectsDesktop.COMMANDS);
        final List<int[]> frames = new ArrayList<>();
        final GameLoop[] loop = new GameLoop[1];
        loop[0] = new GameLoop(LoopConfig.DEFAULT, new Log(), step ->
        {
            // Nothing to update: the scene is stepped between two captures.
        }, (alpha, delta) ->
        {
            commands.clear();
            scene.render(commands);
            backend.present(commands);
            final int[] frame = new int[WIDTH * HEIGHT];
            backend.capture(FrameSource.LOGICAL, frame);
            frames.add(frame);
            for (int step = 0; step < STRIDE; step++)
            {
                scene.update();
            }
            if (frames.size() == FRAMES)
            {
                loop[0].stop();
            }
        });
        platform.start(loop[0], loop[0].getInbox());
        scene.close();
        return frames;
    }

    /**
     * The scene plays in a window drawn with OpenGL, the game ends when its loop is stopped, and the context is gone
     * with the window.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    @Timeout(RasterEffectsDesktopTest.TIMEOUT_SECONDS)
    void testRun() throws InterruptedException
    {
        final RasterEffectsDesktop.Game game;
        try
        {
            game = RasterEffectsLwjgl.create(new Log());
        }
        catch (final IllegalStateException exception)
        {
            Assumptions.abort("GLFW cannot start here: " + exception.getMessage());
            return;
        }
        final GlContext context = game.platform().getCapability(GlContext.class);

        RasterEffectsDesktopTest.run(game);

        assertEquals(0, context.getGeneration());
    }

    /**
     * The three effects show the same pixels on both renderers: over twelve frames of the scene, on the way out and on
     * the way back of the hero, mirrored then, no pixel of the frame of the OpenGL renderer differs from the frame of
     * the AWT renderer, without tolerance: the bands of the sky, the tiles and the hero recolored under a water line
     * that moves, the lines shifted under it, the heads-up display above.
     */
    @Test
    @DisabledOnOs(value = OS.MAC,
                  disabledReason = "AWT and GLFW cannot share a JVM on macOS: "
                                   + "AWT deadlocks under -XstartOnFirstThread, GLFW hangs once AWT started (ADR-0167)")
    void testSamePixelsAsAwt()
    {
        PlatformRequirement.require(!GraphicsEnvironment.isHeadless(), "No display: headless graphics environment");
        final DisplayRequest request = new DisplayRequest(ScreenMode.WINDOWED,
                                                          null,
                                                          new WindowSize(WIDTH, HEIGHT),
                                                          ScalingPolicy.INTEGER,
                                                          List.of());
        final AwtPlatform awtPlatform = new AwtPlatform(WIDTH, HEIGHT, request, new Log().getSink());
        final AwtRenderBackend awtBackend = new AwtRenderBackend(awtPlatform);
        awtPlatform.attach(awtBackend);
        final List<int[]> awt = frames(awtPlatform, awtBackend);
        final LwjglPlatform glPlatform;
        try
        {
            glPlatform = new LwjglPlatform(WIDTH, HEIGHT, request, new Log().getSink());
        }
        catch (final IllegalStateException exception)
        {
            Assumptions.abort("GLFW cannot start here: " + exception.getMessage());
            return;
        }
        final GlRenderBackend glBackend = new GlRenderBackend(glPlatform);
        glPlatform.attach(glBackend);
        final List<int[]> gl = frames(glPlatform, glBackend);

        assertEquals(FRAMES, awt.size());
        assertEquals(FRAMES, gl.size());
        for (int frame = 0; frame < FRAMES; frame++)
        {
            int different = 0;
            final List<String> mismatches = new ArrayList<>();
            for (int i = 0; i < WIDTH * HEIGHT; i++)
            {
                final int expected = awt.get(frame)[i] & RGB;
                final int actual = gl.get(frame)[i] & RGB;
                if (expected != actual)
                {
                    different++;
                    if (mismatches.size() < 10)
                    {
                        mismatches.add(i % WIDTH + "," + i / WIDTH + ": awt " + Integer.toHexString(expected)
                                       + " gl " + Integer.toHexString(actual));
                    }
                }
            }
            assertEquals(0, different, "Frame " + frame + ": " + mismatches);
            assertFalse(Arrays.equals(awt.get(frame), awt.get((frame + 1) % FRAMES)), "Frame " + frame);
        }
    }
}
