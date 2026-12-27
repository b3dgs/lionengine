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
package com.b3dgs.lionengine.launcher.lwjgl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.PlatformRequirement;
import com.b3dgs.lionengine.composition.GameContext;
import com.b3dgs.lionengine.composition.GameFactory;
import com.b3dgs.lionengine.composition.LaunchOptions;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.glfw.GlfwInput;
import com.b3dgs.lionengine.platform.EffectiveResult;
import com.b3dgs.lionengine.platform.WindowAppearance;
import com.b3dgs.lionengine.platform.WindowIcon;
import com.b3dgs.lionengine.platform.lwjgl.LwjglPlatform;
import com.b3dgs.lionengine.render.CustomFilter;
import com.b3dgs.lionengine.render.FilterKind;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.LoopState;
import com.b3dgs.lionengine.runtime.Scene;

/**
 * Tests {@link LwjglLauncher}: a game run in a real window from its options to its close, the shaders of its options, and
 * the refusals (ADR-0487, ADR-0490).
 *
 * <p>
 * Platform tests, but for the refusals: they need a display and OpenGL, as under {@code xvfb-run} in the Linux CI job.
 * </p>
 */
final class LwjglLauncherTest
{
    /** Title of the game. */
    private static final String TITLE = "Launcher";
    /** Logical width. */
    private static final int WIDTH = 32;
    /** Logical height. */
    private static final int HEIGHT = 16;
    /** Steps played before the game stops its loop. */
    private static final int STEPS = 5;
    /** Filter of the game. */
    private static final OutputFilter INVERT = new OutputFilter("game:invert", FilterKind.POST);
    /** Shader of {@link #INVERT}. */
    private static final ResourceKey SHADER = new ResourceKey("shaders/invert.frag");
    /** Source of {@link #SHADER}. */
    private static final String SOURCE = """
        uniform sampler2D u_source;
        varying vec2 v_texCoord;
        void main() { gl_FragColor = vec4(vec3(1.0) - texture2D(u_source, v_texCoord).rgb, 1.0); }
        """;

    /** What happened, in order. */
    private final List<String> events = new ArrayList<>();
    /** What the launcher gave the game. */
    private final AtomicReference<GameContext> given = new AtomicReference<>();
    /** The options. */
    private final LaunchOptions options = LaunchOptions.of(TITLE, WIDTH, HEIGHT).withUpdateRate(50);

    /**
     * Creates the test.
     */
    LwjglLauncherTest()
    {
        super();
    }

    /**
     * Creates the game: an input state, a sound output, a task at the end and a scene that stops the loop.
     *
     * @param context What the launcher gives.
     * @return The scene.
     */
    private Scene create(GameContext context)
    {
        given.set(context);
        context.addInput(new InputState(new BindingsBuilder().build()));
        context.getAudio();
        context.onClose(() -> events.add("released"));
        return new StoppingScene(context, events);
    }

    /**
     * Launches the game, or skips the test where GLFW cannot start.
     *
     * @param launched The options.
     * @param factory The factory of the game.
     */
    private static void launch(LaunchOptions launched, GameFactory factory)
    {
        try
        {
            LwjglLauncher.launch(launched, factory);
        }
        catch (final IllegalStateException exception)
        {
            PlatformRequirement.require(false, "GLFW cannot start here: " + exception.getMessage());
        }
    }

    /**
     * The game gets the platform, the renderer and the devices of this front-end, its window has the title and the icon
     * of the options, and once it stops its loop, its scene is left before its task runs.
     */
    @Test
    @Tag("platform")
    @Tag("lwjgl")
    void testLaunch()
    {
        final WindowIcon icon = new WindowIcon(1, 1, new int[1]);
        launch(options.withIcon(icon), this::create);

        final GameContext context = given.get();
        assertInstanceOf(LwjglPlatform.class, context.getPlatform());
        assertInstanceOf(GlfwInput.class, context.getDevice());
        assertTrue(context.getDevice().isAttached());
        final WindowAppearance appearance = context.getPlatform().getCapability(WindowAppearance.class);
        assertEquals(TITLE, appearance.getTitle());
        assertSame(icon, appearance.getIcon());
        assertEquals(LoopState.STOPPED, context.getWiring().getLoop().getState());
        assertEquals(List.of("enter", "0.02", "exit", "released"), events);
    }

    /**
     * The renderer reads the shaders from the resources of the options: a filter the factory registers is in the first
     * frames, compiled by the driver, and the chain is not degraded.
     *
     * @throws IOException If the shader cannot be written in memory.
     */
    @Test
    @Tag("platform")
    @Tag("lwjgl")
    void testShaders() throws IOException
    {
        final MemoryProvider files = new MemoryProvider();
        try (OutputStream output = files.openWrite(SHADER))
        {
            output.write(SOURCE.getBytes(StandardCharsets.UTF_8));
        }
        final List<OutputFilter> chain = List.of(INVERT);
        final LaunchOptions shaded = options.withDisplay(options.display().withFilters(chain))
                                            .withShaders(new Resources(files));

        launch(shaded, context ->
        {
            context.getRenderer().register(new InvertFilter());
            return create(context);
        });

        final EffectiveResult result = given.get().getPlatform().getEffectiveResult();
        assertEquals(LoopState.STOPPED, given.get().getWiring().getLoop().getState());
        assertEquals(chain, result.effective().filters(), result::reason);
    }

    /**
     * Without the gamepads, the game runs from its options to its close and sees no gamepad slot, while no class of the
     * SDL adapter can be loaded for the launcher.
     *
     * @throws ReflectiveOperationException If the launcher cannot be called or fails.
     */
    @Test
    @Tag("platform")
    @Tag("lwjgl")
    void testWithoutGamepads() throws ReflectiveOperationException
    {
        final GameFactory factory = this::create;
        final Class<?> launcher = new NoSdlLoader().loadClass(LwjglLauncher.class.getName());
        launcher.getMethod("launch", LaunchOptions.class, GameFactory.class)
                .invoke(null, options.withGamepads(false), factory);

        assertNotSame(LwjglLauncher.class, launcher);
        assertEquals(0, given.get().getGamepads().getGamepadCount());
        assertEquals(List.of("enter", "0.02", "exit", "released"), events);
    }

    /**
     * The options alone decide whether the gamepads are opened: without them nothing is asked, with them the platform
     * they need is.
     */
    @Test
    void testOpenGamepads()
    {
        final LaunchOptions without = options.withGamepads(false);

        assertNull(LwjglLauncher.openGamepads(without, null, null));
        assertThrows(IllegalArgumentException.class, () -> LwjglLauncher.openGamepads(options, null, null));
    }

    /**
     * A missing argument is refused before any window opens.
     */
    @Test
    void testRefusals()
    {
        assertThrows(IllegalArgumentException.class, () -> LwjglLauncher.launch(null, this::create));
        assertThrows(IllegalArgumentException.class, () -> LwjglLauncher.launch(options, null));
        assertTrue(events.isEmpty());
    }

    /**
     * The filter of the game, with a shader only.
     */
    private static final class InvertFilter implements CustomFilter
    {
        /**
         * Creates the filter.
         */
        InvertFilter()
        {
            super();
        }

        @Override
        public OutputFilter getFilter()
        {
            return INVERT;
        }

        @Override
        public ResourceKey getFragmentShader()
        {
            return SHADER;
        }
    }

    /**
     * Loads the launcher again, without the SDL adapter: any class of it the launcher needs is missing.
     */
    private static final class NoSdlLoader extends ClassLoader
    {
        /** Package of the SDL adapter. */
        private static final String SDL = "com.b3dgs.lionengine.input.sdl.";

        /**
         * Creates the loader.
         */
        NoSdlLoader()
        {
            super(LwjglLauncherTest.class.getClassLoader());
        }

        @Override
        protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException
        {
            if (name.startsWith(SDL))
            {
                throw new ClassNotFoundException(name);
            }
            if (!name.equals(LwjglLauncher.class.getName()))
            {
                return super.loadClass(name, resolve);
            }
            try (InputStream input = getResourceAsStream(name.replace('.', '/') + ".class"))
            {
                final byte[] content = input.readAllBytes();
                return defineClass(name, content, 0, content.length);
            }
            catch (final IOException exception)
            {
                throw new ClassNotFoundException(name, exception);
            }
        }
    }

    /**
     * Scene that stops the loop after a few steps.
     */
    private static final class StoppingScene implements Scene
    {
        /** What the launcher gave the game. */
        private final GameContext context;
        /** What happened. */
        private final List<String> events;
        /** The steps played. */
        private int steps;

        /**
         * Creates the scene.
         *
         * @param context What the launcher gave the game.
         * @param events What happened.
         */
        StoppingScene(GameContext context, List<String> events)
        {
            this.context = context;
            this.events = events;
        }

        @Override
        public void enter()
        {
            events.add("enter");
        }

        @Override
        public void update(double stepSeconds)
        {
            steps++;
            if (steps == STEPS)
            {
                events.add(Double.toString(stepSeconds));
                context.getWiring().stop();
            }
        }

        @Override
        public void render(double alpha, double unscaledDeltaSeconds)
        {
            // Nothing to draw.
        }

        @Override
        public void exit()
        {
            events.add("exit");
        }
    }
}
