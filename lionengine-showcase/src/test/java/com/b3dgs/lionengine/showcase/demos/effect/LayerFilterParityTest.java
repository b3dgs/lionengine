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
package com.b3dgs.lionengine.showcase.demos.effect;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.GraphicsEnvironment;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.PlatformRequirement;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.awt.AwtPlatform;
import com.b3dgs.lionengine.platform.lwjgl.LwjglPlatform;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.FrameSource;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.Viewport;
import com.b3dgs.lionengine.render.awt.AwtRenderBackend;
import com.b3dgs.lionengine.render.opengl.GlRenderBackend;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.PackagedResources;
import com.b3dgs.lionengine.showcase.demos.DemoKit;

/**
 * The filters of the demo Filters on a layer draw the same picture on the graphics card as without one (platform test,
 * ADR-0642).
 */
@Tag("platform")
@Tag("lwjgl")
@DisabledOnOs(value = OS.MAC, disabledReason = "AWT and GLFW cannot share a JVM on macOS (ADR-0167)")
final class LayerFilterParityTest
{
    /** Width of the frame, more than the part filtered. */
    private static final int WIDTH = 100;
    /** Height of the frame. */
    private static final int HEIGHT = 60;
    /** Width of the part filtered, no whole number of blocks of the mosaic. */
    private static final int PART = 75;
    /** Largest difference allowed per channel. */
    private static final int TOLERANCE = 2;

    /**
     * Creates the picture: opaque, its colors changing from a pixel to the next.
     *
     * @return The colors, row by row.
     */
    private static int[] picture()
    {
        final int[] picture = new int[WIDTH * HEIGHT];
        for (int i = 0; i < picture.length; i++)
        {
            picture[i] = 0xFF000000 | (i * 7 & 0xFF) << 16 | (i / WIDTH * 4 & 0xFF) << 8 | i % WIDTH * 2;
        }
        return picture;
    }

    /**
     * Draws the picture under each filter, one frame each, and reads the logical frames.
     *
     * @param platform The platform.
     * @param backend The renderer, attached to it.
     * @return The frames, one after the other.
     */
    private static int[] run(Platform platform, RenderBackend backend)
    {
        LayerFilter.register(backend);
        final int texture = backend.getTextureStore().create(WIDTH, HEIGHT, picture());
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 16);
        final LayerFilter[] filters = LayerFilter.values();
        final int[] frame = new int[WIDTH * HEIGHT];
        final int[] frames = new int[frame.length * filters.length];
        final GameLoop[] loop = new GameLoop[1];
        loop[0] = new GameLoop(LoopConfig.DEFAULT, new Log(), step ->
        {
            // Nothing to update: the frames are fixed.
        }, (alpha, delta) ->
        {
            for (int i = 0; i < filters.length; i++)
            {
                commands.clear();
                commands.add(texture, 0, 0, WIDTH, HEIGHT);
                commands.setViewport(new Viewport(0, 0, PART, HEIGHT));
                commands.effect(1, filters[i].getFilter());
                commands.resetViewport();
                backend.present(commands);
                backend.capture(FrameSource.LOGICAL, frame);
                System.arraycopy(frame, 0, frames, i * frame.length, frame.length);
            }
            loop[0].stop();
        });
        platform.start(loop[0], loop[0].getInbox());
        return frames;
    }

    /**
     * Returns the largest difference between two colors.
     *
     * @param first The first color.
     * @param second The second color.
     * @return The difference of their most different channel.
     */
    private static int difference(int first, int second)
    {
        int most = 0;
        for (int shift = 0; shift < 32; shift += 8)
        {
            most = Math.max(most, Math.abs((first >>> shift & 0xFF) - (second >>> shift & 0xFF)));
        }
        return most;
    }

    /**
     * Both renderers draw the same frame.
     */
    @Test
    void testParity()
    {
        PlatformRequirement.require(!GraphicsEnvironment.isHeadless(), "No display: headless graphics environment");
        final DisplayRequest request = DisplayOptions.initialRequest(WIDTH, HEIGHT);
        final AwtPlatform awtPlatform = new AwtPlatform(WIDTH, HEIGHT, request, new Log().getSink());
        final AwtRenderBackend awtBackend = new AwtRenderBackend(awtPlatform);
        awtPlatform.attach(awtBackend);
        final int[] awt = run(awtPlatform, awtBackend);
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
        final GlRenderBackend glBackend = new GlRenderBackend(glPlatform, PackagedResources.create(DemoKit.class));
        glPlatform.attach(glBackend);
        final int[] gl = run(glPlatform, glBackend);
        final List<String> mismatches = new ArrayList<>();
        for (int i = 0; i < awt.length; i++)
        {
            if (difference(awt[i], gl[i]) > TOLERANCE)
            {
                mismatches.add(LayerFilter.values()[i / (WIDTH * HEIGHT)] + " " + i % WIDTH + ","
                               + i / WIDTH % HEIGHT + ": awt " + Integer.toHexString(awt[i]) + " gl "
                               + Integer.toHexString(gl[i]));
            }
        }
        assertEquals(List.of(), mismatches);
        final int[] picture = picture();
        for (int i = 0; i < awt.length; i += WIDTH)
        {
            final int row = i % picture.length;
            assertEquals(picture[row + PART], awt[i + PART], "The filter covers its part only");
        }
    }
}
