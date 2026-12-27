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
package com.b3dgs.lionengine.launcher.desktop;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.GraphicsEnvironment;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.PlatformRequirement;
import com.b3dgs.lionengine.composition.GameContext;
import com.b3dgs.lionengine.composition.LaunchOptions;
import com.b3dgs.lionengine.platform.awt.AwtPlatform;
import com.b3dgs.lionengine.platform.lwjgl.LwjglPlatform;
import com.b3dgs.lionengine.runtime.LoopState;
import com.b3dgs.lionengine.runtime.Scene;

/**
 * Tests {@link DesktopLauncher}: the choice of the window by the launch arguments and the machine, a game run in each
 * one, and the refusals (ADR-0487, ADR-0523).
 *
 * <p>
 * The tests that open a window are platform tests: they need a display, as under {@code xvfb-run} in the Linux CI job.
 * </p>
 */
final class DesktopLauncherTest
{
    /** A machine with OpenGL. */
    private static final BooleanSupplier AVAILABLE = () -> true;
    /** A machine without OpenGL. */
    private static final BooleanSupplier MISSING = () -> false;
    /** A machine that must not be asked. */
    private static final BooleanSupplier UNASKED = () ->
    {
        throw new IllegalStateException("The launch arguments choose the window");
    };

    /** What the launcher gave the game. */
    private final AtomicReference<GameContext> given = new AtomicReference<>();
    /** The options. */
    private final LaunchOptions options = LaunchOptions.of("Launcher", 32, 16);

    /**
     * Creates the test.
     */
    DesktopLauncherTest()
    {
        super();
    }

    /**
     * Creates the game: a scene that stops the loop.
     *
     * @param context What the launcher gives.
     * @return The scene.
     */
    private Scene create(GameContext context)
    {
        given.set(context);
        return new StoppingScene(context);
    }

    /**
     * Without {@code --awt}, whatever the other arguments, OpenGL is taken where it is available, AWT elsewhere.
     */
    @Test
    void testMachine()
    {
        assertTrue(DesktopLauncher.isOpenGl(AVAILABLE));
        assertFalse(DesktopLauncher.isOpenGl(MISSING));
        assertTrue(DesktopLauncher.isOpenGl(AVAILABLE, "--debug", "level-2"));
        assertFalse(DesktopLauncher.isOpenGl(MISSING, "--debug"));
    }

    /**
     * {@code --awt} takes the AWT window, wherever it stands, without asking the machine.
     */
    @Test
    void testArgument()
    {
        assertFalse(DesktopLauncher.isOpenGl(UNASKED, DesktopLauncher.AWT_ARGUMENT));
        assertFalse(DesktopLauncher.isOpenGl(UNASKED, "--debug", DesktopLauncher.AWT_ARGUMENT));
        assertFalse(DesktopLauncher.isOpenGl(options, DesktopLauncher.AWT_ARGUMENT));
    }

    /**
     * A missing argument is refused before any window opens.
     */
    @Test
    void testRefusals()
    {
        final String[] missing = null;

        assertThrows(IllegalArgumentException.class, () -> DesktopLauncher.launch(null, this::create));
        assertThrows(IllegalArgumentException.class, () -> DesktopLauncher.launch(options, null));
        assertThrows(IllegalArgumentException.class, () -> DesktopLauncher.launch(options, this::create, missing));
        assertThrows(IllegalArgumentException.class, () -> DesktopLauncher.isOpenGl((LaunchOptions) null));
        assertThrows(IllegalArgumentException.class, () -> DesktopLauncher.isOpenGl(options, missing));
    }

    /**
     * With {@code --awt} the game runs in the AWT window until it stops.
     */
    @Test
    @Tag("platform")
    void testLaunchAwt()
    {
        PlatformRequirement.require(!GraphicsEnvironment.isHeadless(), "No display: headless graphics environment");
        DesktopLauncher.launch(options, this::create, DesktopLauncher.AWT_ARGUMENT);

        assertInstanceOf(AwtPlatform.class, given.get().getPlatform());
        assertEquals(LoopState.STOPPED, given.get().getWiring().getLoop().getState());
    }

    /**
     * Without argument, on a machine with OpenGL, the game runs in the OpenGL window until it stops.
     */
    @Test
    @Tag("platform")
    @Tag("lwjgl")
    void testLaunchOpenGl()
    {
        PlatformRequirement.require(DesktopLauncher.isOpenGl(options), "OpenGL is not available here");
        DesktopLauncher.launch(options, this::create);

        assertInstanceOf(LwjglPlatform.class, given.get().getPlatform());
        assertEquals(LoopState.STOPPED, given.get().getWiring().getLoop().getState());
    }

    /**
     * Scene that stops the loop at its first step.
     */
    private static final class StoppingScene implements Scene
    {
        /** What the launcher gave the game. */
        private final GameContext context;

        /**
         * Creates the scene.
         *
         * @param context What the launcher gave the game.
         */
        StoppingScene(GameContext context)
        {
            this.context = context;
        }

        @Override
        public void enter()
        {
            // Nothing to prepare.
        }

        @Override
        public void update(double stepSeconds)
        {
            context.getWiring().stop();
        }

        @Override
        public void render(double alpha, double unscaledDeltaSeconds)
        {
            // Nothing to draw.
        }

        @Override
        public void exit()
        {
            // Nothing to release.
        }
    }
}
