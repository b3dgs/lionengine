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
package com.b3dgs.lionengine.launcher.awt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.GraphicsEnvironment;
import java.io.IOException;
import java.io.InputStream;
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
import com.b3dgs.lionengine.input.awt.AwtInput;
import com.b3dgs.lionengine.platform.WindowAppearance;
import com.b3dgs.lionengine.platform.WindowIcon;
import com.b3dgs.lionengine.platform.awt.AwtPlatform;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.LoopState;
import com.b3dgs.lionengine.runtime.Scene;

/**
 * Tests {@link AwtLauncher}: a game run in a real window from its options to its close, and the refusals (ADR-0487).
 *
 * <p>
 * Platform tests, but for the refusals: they need a display, as under {@code xvfb-run} in the Linux CI job.
 * </p>
 */
final class AwtLauncherTest
{
    /** Title of the game. */
    private static final String TITLE = "Launcher";
    /** Logical width. */
    private static final int WIDTH = 32;
    /** Logical height. */
    private static final int HEIGHT = 16;
    /** Steps played before the game stops its loop. */
    private static final int STEPS = 5;

    /** What happened, in order. */
    private final List<String> events = new ArrayList<>();
    /** What the launcher gave the game. */
    private final AtomicReference<GameContext> given = new AtomicReference<>();
    /** The options. */
    private final LaunchOptions options = LaunchOptions.of(TITLE, WIDTH, HEIGHT).withUpdateRate(50);

    /**
     * Creates the test.
     */
    AwtLauncherTest()
    {
        super();
    }

    /**
     * Aborts the test, or fails it where the platform tests are required, without a display.
     */
    private static void require()
    {
        PlatformRequirement.require(!GraphicsEnvironment.isHeadless(), "No display: headless graphics environment");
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
     * The game gets the platform, the renderer and the devices of this front-end, its window has the title and the icon
     * of the options, and once it stops its loop, its scene is left before its task runs. The resources of the shaders,
     * which this front-end does not use, change nothing (ADR-0490).
     */
    @Test
    @Tag("platform")
    void testLaunch()
    {
        final WindowIcon icon = new WindowIcon(1, 1, new int[1]);
        require();
        AwtLauncher.launch(options.withIcon(icon).withShaders(new Resources(new MemoryProvider())), this::create);

        final GameContext context = given.get();
        assertInstanceOf(AwtPlatform.class, context.getPlatform());
        assertInstanceOf(AwtInput.class, context.getDevice());
        assertTrue(context.getDevice().isAttached());
        final WindowAppearance appearance = context.getPlatform().getCapability(WindowAppearance.class);
        assertEquals(TITLE, appearance.getTitle());
        assertSame(icon, appearance.getIcon());
        assertEquals(LoopState.STOPPED, context.getWiring().getLoop().getState());
        assertEquals(List.of("enter", "0.02", "exit", "released"), events);
    }

    /**
     * A failure of the creation of the game reaches the caller, once what the game asked for is released.
     */
    @Test
    @Tag("platform")
    void testFactoryFailure()
    {
        require();
        final IllegalStateException failure = new IllegalStateException("load");
        final GameFactory factory = context ->
        {
            create(context);
            throw failure;
        };

        assertSame(failure, assertThrows(IllegalStateException.class, () -> AwtLauncher.launch(options, factory)));
        assertEquals(List.of("released"), events);
        assertFalse(given.get().getWiring().getLoop().isRunning());
    }

    /**
     * Without the gamepads, the game runs from its options to its close and sees no gamepad slot, while no class of the
     * SDL adapter can be loaded for the launcher.
     *
     * @throws ReflectiveOperationException If the launcher cannot be called or fails.
     */
    @Test
    @Tag("platform")
    void testWithoutGamepads() throws ReflectiveOperationException
    {
        final GameFactory factory = this::create;
        require();
        final Class<?> launcher = new NoSdlLoader().loadClass(AwtLauncher.class.getName());
        launcher.getMethod("launch", LaunchOptions.class, GameFactory.class)
                .invoke(null, options.withGamepads(false), factory);

        assertNotSame(AwtLauncher.class, launcher);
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

        assertNull(AwtLauncher.openGamepads(without, null, null));
        assertThrows(IllegalArgumentException.class, () -> AwtLauncher.openGamepads(options, null, null));
    }

    /**
     * A missing argument is refused before any window opens.
     */
    @Test
    void testRefusals()
    {
        assertThrows(IllegalArgumentException.class, () -> AwtLauncher.launch(null, this::create));
        assertThrows(IllegalArgumentException.class, () -> AwtLauncher.launch(options, null));
        assertTrue(events.isEmpty());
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
            super(AwtLauncherTest.class.getClassLoader());
        }

        @Override
        protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException
        {
            if (name.startsWith(SDL))
            {
                throw new ClassNotFoundException(name);
            }
            if (!name.equals(AwtLauncher.class.getName()))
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
