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

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogSink;
import com.b3dgs.lionengine.composition.GameContext;
import com.b3dgs.lionengine.composition.LaunchOptions;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.lwjgl.LwjglPlatform;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.CustomFilter;
import com.b3dgs.lionengine.render.FilterKind;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.render.opengl.GlRenderBackend;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.ControllableClock;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests {@link LibretroLwjgl}: its options and its factory without a window, and the game launched in a real GLFW window
 * on the test thread until the square has moved, where the two libretro passes of the glow preset compile and run on
 * the OpenGL 2.1 context (REQ-DOC-001, REQ-FILTER-007, REQ-FILTER-008, ADR-0135, ADR-0490); and the driver tells
 * whether it compiles a filter before a game requests it, its error in the log (ADR-0479, ADR-0490).
 */
final class LibretroLwjglTest
{
    /** Filter whose shader no driver compiles. */
    private static final OutputFilter BROKEN = new OutputFilter("game:broken", FilterKind.POST);
    /** Shader of {@link #BROKEN}. */
    private static final ResourceKey BROKEN_SHADER = new ResourceKey("shaders/broken.frag");

    /**
     * The options ask for the chain and hold the files of the preset; the factory registers the glow.
     */
    @Test
    void testCreate()
    {
        final LaunchOptions options = LibretroLwjgl.createOptions();
        assertEquals(LibretroExample.CHAIN, options.display().filters());
        assertTrue(options.shaders().exists(LibretroExample.PRESET));

        final RecordingBackend renderer = new RecordingBackend();
        final HeadlessPlatform platform = new HeadlessPlatform(options.size().width(), options.size().height());
        final GameContext context = new GameContext(options, platform, renderer, new ControllableClock());
        assertInstanceOf(MovingRectangle.class, LibretroLwjgl.createScene(context));
        assertTrue(renderer.isSupported(LibretroExample.GLOW));
    }

    /**
     * The game runs with the glow in the effective chain, not degraded, until it is stopped.
     */
    @Test
    @Tag("platform")
    @Tag("lwjgl")
    void testRun()
    {
        new SquareLaunch(LibretroLwjgl::createScene).check(LibretroLwjgl.createOptions(), LibretroExample.CHAIN);
    }

    /**
     * Opens a platform, or skips the test where GLFW cannot start.
     *
     * @param sink The log sink of the platform.
     * @return The platform, not started.
     */
    private static LwjglPlatform open(LogSink sink)
    {
        try
        {
            return new LwjglPlatform(MovingRectangleDesktop.WIDTH,
                                     MovingRectangleDesktop.HEIGHT,
                                     DisplayRequest.of(ScreenMode.WINDOWED),
                                     sink);
        }
        catch (final IllegalStateException exception)
        {
            return Assumptions.abort("GLFW cannot start here: " + exception.getMessage());
        }
    }

    /**
     * Creates the renderer of a platform with {@link #BROKEN} registered.
     *
     * @param platform The platform.
     * @return The renderer.
     * @throws IOException If the shader cannot be written in memory.
     */
    private static GlRenderBackend createBroken(LwjglPlatform platform) throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(BROKEN_SHADER))
        {
            output.write("void main() { gl_FragColor = undeclared; }".getBytes(StandardCharsets.UTF_8));
        }
        final GlRenderBackend renderer = new GlRenderBackend(platform, new Resources(memory));
        renderer.register(new CustomFilter()
        {
            @Override
            public OutputFilter getFilter()
            {
                return BROKEN;
            }

            @Override
            public ResourceKey getFragmentShader()
            {
                return BROKEN_SHADER;
            }
        });
        return renderer;
    }

    /**
     * On the driver of the desktop, a shader that does not compile is told by the preparation, after which the frames
     * go on, and its error is in the log once, with the name the shader does not declare; the two passes of the glow
     * are accepted and write nothing.
     *
     * @throws IOException If the shader cannot be written in memory.
     */
    @Test
    @Tag("platform")
    @Tag("lwjgl")
    void testPrepare() throws IOException
    {
        final List<String> messages = new ArrayList<>();
        final LwjglPlatform platform = open((level, message, error) -> messages.add(level + ": " + message));
        final GlRenderBackend renderer = createBroken(platform);
        platform.attach(renderer);
        final Resources resources = LibretroExample.createResources();
        final GlRenderBackend glowing = new GlRenderBackend(platform, resources);
        LibretroExample.register(glowing, resources);
        final CommandBuffer commands = new CommandBuffer(MovingRectangleDesktop.WIDTH, MovingRectangleDesktop.HEIGHT, 1);
        final List<Boolean> answers = new ArrayList<>();
        final GameLoop[] loop = new GameLoop[1];
        loop[0] = new GameLoop(LoopConfig.DEFAULT, new Log(), step ->
        {
            // Nothing to update: the renderers are asked between two frames.
        }, (alpha, delta) ->
        {
            answers.add(Boolean.valueOf(renderer.prepare(BROKEN)));
            answers.add(Boolean.valueOf(glowing.prepare(LibretroExample.GLOW)));
            renderer.present(commands);
            if (answers.size() > 2)
            {
                loop[0].stop();
            }
        });

        platform.start(loop[0], loop[0].getInbox());

        assertEquals(List.of(Boolean.FALSE, Boolean.TRUE, Boolean.FALSE, Boolean.TRUE), answers);
        assertTrue(renderer.isSupported(BROKEN));
        assertEquals(1, messages.size(), messages::toString);
        final String message = messages.get(0);
        assertTrue(message.startsWith("WARNING: Output filter game:broken refused by the graphics driver: Fragment "
                                      + "shader not compiled: "),
                   message);
        assertTrue(message.contains("undeclared"), message);
    }
}
