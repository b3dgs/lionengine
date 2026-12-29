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
import com.b3dgs.lionengine.render.awt.AwtRenderBackend;
import com.b3dgs.lionengine.render.opengl.GlRenderBackend;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * The shaders of the showcase draw the same picture on the graphics card as without one (platform test, REQ-SPRITE-020,
 * ADR-0599).
 */
@Tag("platform")
@Tag("lwjgl")
@DisabledOnOs(value = OS.MAC, disabledReason = "AWT and GLFW cannot share a JVM on macOS (ADR-0167)")
final class GameShaderParityTest
{
    /** Side of the picture drawn. */
    private static final int SIDE = 48;
    /** Amounts of the effects drawn. */
    private static final float[] AMOUNTS =
    {
        0.0F, 0.3F, 0.7F, 1.0F
    };
    /** Width of the frame. */
    private static final int WIDTH = SIDE * 8;
    /** Height of the frame. */
    private static final int HEIGHT = SIDE * 4;
    /** Largest difference allowed per channel. */
    private static final int TOLERANCE = 2;
    /** Color of the effects. */
    private static final int COLOR = 0xFF8020;

    /**
     * Creates the picture: a disc whose colors change from texel to texel, its border translucent.
     *
     * @return The colors, row by row.
     */
    private static int[] picture()
    {
        final int[] picture = new int[SIDE * SIDE];
        final double middle = (SIDE - 1) / 2.0;
        for (int i = 0; i < picture.length; i++)
        {
            final double away = Math.hypot(i % SIDE - middle, i / SIDE - middle);
            final int alpha = (int) Math.clamp((middle - 3.0 - away) * 64.0, 0.0, 255.0);
            picture[i] = alpha << 24 | (i * 7 & 0xFF) << 16 | (i * 3 & 0xFF) << 8 | 255 - i % 256;
        }
        return picture;
    }

    /**
     * Draws every shader at every amount, then reads the logical frame.
     *
     * @param platform The platform.
     * @param backend The renderer, attached to it.
     * @return The frame.
     */
    private static int[] run(Platform platform, RenderBackend backend)
    {
        GameShader.register(backend);
        final int texture = backend.getTextureStore().create(SIDE, SIDE, picture());
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 16);
        final int[] frame = new int[WIDTH * HEIGHT];
        final GameLoop[] loop = new GameLoop[1];
        loop[0] = new GameLoop(LoopConfig.DEFAULT, new Log(), step ->
        {
            // Nothing to update: the frame is fixed.
        }, (alpha, delta) ->
        {
            commands.clear();
            for (final GameShader shader : GameShader.values())
            {
                for (int i = 0; i < AMOUNTS.length; i++)
                {
                    commands.add(texture, 0, 0, SIDE, SIDE)
                            .position((float) i * SIDE, (float) shader.ordinal() * SIDE)
                            .material(shader.createMaterial(COLOR, AMOUNTS[i]));
                }
            }
            backend.present(commands);
            backend.capture(FrameSource.LOGICAL, frame);
            loop[0].stop();
        });
        platform.start(loop[0], loop[0].getInbox());
        return frame;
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
        final GlRenderBackend glBackend = new GlRenderBackend(glPlatform, PackagedResources.create(GameShader.class));
        glPlatform.attach(glBackend);
        final int[] gl = run(glPlatform, glBackend);
        final List<String> mismatches = new ArrayList<>();
        for (int i = 0; i < awt.length; i++)
        {
            if (difference(awt[i], gl[i]) > TOLERANCE)
            {
                mismatches.add(i % WIDTH + "," + i / WIDTH + ": awt " + Integer.toHexString(awt[i]) + " gl "
                               + Integer.toHexString(gl[i]));
            }
        }
        assertEquals(List.of(), mismatches);
    }
}
