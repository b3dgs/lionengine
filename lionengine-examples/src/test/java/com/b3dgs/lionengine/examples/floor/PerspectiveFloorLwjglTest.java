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
package com.b3dgs.lionengine.examples.floor;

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
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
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
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * Runs the LWJGL launcher of the perspective floor example in a real GLFW window drawn with OpenGL, and compares the
 * frames of the scene drawn by the OpenGL renderer with those of the AWT renderer, pixel by pixel (platform test,
 * REQ-FLOOR-002, REQ-FLOOR-003, REQ-DOC-001, ADR-0124, ADR-0256, ADR-0260, ADR-0289).
 *
 * <p>
 * Neither frame is read from the screen: each is the logical frame read through the capture of its renderer right
 * after a present (ADR-0199). The planes and the mountains are opaque or hold fully transparent texels only and the
 * font is opaque, so the comparison has no tolerance. Without GLFW the tests are skipped, as the other LWJGL examples
 * are.
 * </p>
 */
@Tag("platform")
@Tag("lwjgl")
final class PerspectiveFloorLwjglTest
{
    /** Width of the frame. */
    private static final int WIDTH = PerspectiveFloorExample.WIDTH;
    /** Height of the frame. */
    private static final int HEIGHT = PerspectiveFloorExample.HEIGHT;
    /** Step of the scene, a power of two. */
    private static final double STEP = 1.0 / 64.0;
    /** Frames compared. */
    private static final int FRAMES = 12;
    /** Steps played between two frames compared. */
    private static final int STRIDE = 37;
    /** Mask of the red, green and blue of a pixel. */
    private static final int RGB = 0xFFFFFF;
    /** Frames shown with the same key held. */
    private static final int PER_KEY = 3;
    /** The keys held during the frames, three frames each: the near scale, the far scale, the speed, the arrow. */
    private static final int[] KEYS =
    {
        Key.S, Key.W, Key.X, Key.LEFT
    };

    /**
     * Creates the test.
     */
    PerspectiveFloorLwjglTest()
    {
        super();
    }

    /**
     * Presents frames of the scene on a platform and reads each logical frame through the capture of its renderer. The
     * scene plays {@link #STRIDE} steps between two frames, with a key held for a few frames: several scrolls and
     * several values of the scales.
     *
     * @param platform The platform with the renderer attached.
     * @param backend The renderer.
     * @return The frames.
     */
    private static List<int[]> frames(Platform platform, RenderBackend backend)
    {
        final FloorFont font = FloorFont.load(backend.getTextureStore());
        final PerspectiveFloorExample scene = new PerspectiveFloorExample(FloorArt.createCache(backend.getTextureStore()),
                                                                             font.font());
        final InputState input = new InputState(FloorKeys.createBindings());
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, PerspectiveFloorDesktop.COMMANDS);
        final List<int[]> frames = new ArrayList<>();
        final GameLoop[] loop = new GameLoop[1];
        loop[0] = new GameLoop(LoopConfig.DEFAULT, new Log(), step ->
        {
            // Nothing to update: the scene is stepped between two captures.
        }, (alpha, delta) ->
        {
            commands.clear();
            scene.render(commands, 1.0);
            backend.present(commands);
            final int[] frame = new int[WIDTH * HEIGHT];
            backend.capture(FrameSource.LOGICAL, frame);
            frames.add(frame);
            for (final int key : KEYS)
            {
                input.release(key);
            }
            input.press(KEYS[Math.min(frames.size() / PER_KEY, KEYS.length - 1)]);
            for (int step = 0; step < STRIDE; step++)
            {
                input.advance();
                scene.update(input, STEP);
            }
            if (frames.size() == FRAMES)
            {
                loop[0].stop();
            }
        });
        platform.start(loop[0], loop[0].getInbox());
        scene.close();
        font.release();
        return frames;
    }

    /**
     * The scene plays in a window drawn with OpenGL, the game ends when its loop is stopped, and the context is gone
     * with the window.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    @Timeout(PerspectiveFloorDesktopTest.TIMEOUT_SECONDS)
    void testRun() throws InterruptedException
    {
        final PerspectiveFloorLwjgl.Game game;
        try
        {
            game = PerspectiveFloorLwjgl.create(new Log());
        }
        catch (final IllegalStateException exception)
        {
            Assumptions.abort("GLFW cannot start here: " + exception.getMessage());
            return;
        }
        final GlContext context = game.platform().getCapability(GlContext.class);

        PerspectiveFloorDesktopTest.run(game.scene(), game.wiring().getLoop(), game::run);

        assertEquals(0, context.getGeneration());
    }

    /**
     * The planes show the same pixels on both renderers: over twelve frames of the scene, at several scrolls and with
     * the scales and the speed of the near edge changed, no pixel of the frame of the OpenGL renderer differs from the
     * frame of the AWT renderer, without tolerance: the clouds, the mountains, the floor and the text.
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
        long different = 0L;
        for (int frame = 0; frame < FRAMES; frame++)
        {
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
            assertEquals(0L, different, "Frame " + frame + ": " + mismatches);
            assertFalse(Arrays.equals(awt.get(frame), awt.get((frame + 1) % FRAMES)), "Frame " + frame);
        }
    }
}
