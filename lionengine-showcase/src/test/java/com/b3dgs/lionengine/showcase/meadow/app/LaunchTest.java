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
package com.b3dgs.lionengine.showcase.meadow.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.LockSupport;
import java.util.function.BooleanSupplier;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.composition.GameContext;
import com.b3dgs.lionengine.composition.LaunchOptions;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.WindowAppearance;
import com.b3dgs.lionengine.platform.WindowIcon;
import com.b3dgs.lionengine.platform.awt.AwtPlatform;
import com.b3dgs.lionengine.platform.lwjgl.LwjglPlatform;
import com.b3dgs.lionengine.showcase.DesktopLauncher;
import com.b3dgs.lionengine.showcase.GameIcon;
import com.b3dgs.lionengine.showcase.meadow.StageState;

/**
 * Launches the game through the {@link DesktopLauncher} in a real window, once on each desktop platform: the platform
 * the launch argument chooses, the menu shown over the background in perspective, then a game started and drawn with
 * its raster effects, the colors of the tiles line by line and the water under its surface, by the loop of the
 * platform on its own thread (REQ-DOC-001, REQ-RASTER-004, REQ-FLOOR-001, ADR-0138, ADR-0301).
 *
 * <p>
 * Platform tests: they need a display and, on LWJGL, OpenGL, as under {@code xvfb-run} with Mesa llvmpipe in the Linux
 * CI job. They prove that the renderer of each platform takes what the game draws, the line palette, the line scroll
 * and the planes in perspective created with the assets (ADR-0018); the pixels of those effects are those of the
 * engine tests of each renderer.
 * </p>
 */
@Tag("platform")
final class LaunchTest
{
    /** Icon of the game. */
    private static final WindowIcon ICON = GameIcon.load(Game.class);
    /** Longest wait, in nanoseconds. */
    private static final long TIMEOUT = TimeUnit.SECONDS.toNanos(20L);
    /** Pause between two checks, in nanoseconds. */
    private static final long PAUSE_NANOS = TimeUnit.MILLISECONDS.toNanos(2L);
    /** Seconds of a game drawn before the test is satisfied. */
    private static final double PLAYED = 0.5;

    /** The platform the game was created on. */
    private final AtomicReference<Platform> platform = new AtomicReference<>();
    /** The game. */
    private final AtomicReference<Game> game = new AtomicReference<>();
    /** What the watcher saw, {@code null} while all went well. */
    private final AtomicReference<String> failure = new AtomicReference<>();
    /** Set when the launch failed for want of a display: no game will come, the watcher stops waiting. */
    private final AtomicBoolean givenUp = new AtomicBoolean();

    /**
     * Creates the test.
     */
    LaunchTest()
    {
        super();
    }

    /**
     * Creates the options of the game without its saves.
     *
     * @return The options.
     */
    private static LaunchOptions options()
    {
        return DesktopLauncher.createOptions(FoxHop.TITLE, Game.WIDTH, Game.HEIGHT, ICON).withStorage(null);
    }

    /**
     * Creates the game on the platform of the launcher.
     *
     * @param context What the launcher gives the game.
     * @return The game.
     */
    private Game create(GameContext context)
    {
        platform.set(context.getPlatform());
        final Game created = FoxHop.create(context, false, false);
        game.set(created);
        return created;
    }

    /**
     * Waits for a condition.
     *
     * @param condition The condition.
     * @return {@code true} if it held before the timeout.
     */
    private static boolean await(BooleanSupplier condition)
    {
        final long end = System.nanoTime() + TIMEOUT;
        boolean holds = condition.getAsBoolean();
        while (!holds && System.nanoTime() < end)
        {
            LockSupport.parkNanos(PAUSE_NANOS);
            holds = condition.getAsBoolean();
        }
        return holds;
    }

    /**
     * Tells whether the menu is the active scene and was drawn.
     *
     * @return {@code true} once the loop drew the menu.
     */
    private boolean isMenu()
    {
        final Game shown = game.get();
        return shown != null && shown.getScenes().getActive() instanceof MenuScene
               && shown.getBackdrop().getTime() > 0.0;
    }

    /**
     * Starts a game from the menu and lets the loop draw it.
     *
     * @return {@code true} once the game is played and its water was drawn for half a second.
     */
    private boolean plays()
    {
        final Game played = game.get();
        played.getInbox().post(() -> played.getInput().press(Key.ENTER));
        final boolean entered = await(() -> played.getScenes().getActive() instanceof PlayScene);
        played.getInbox().post(() -> played.getInput().release(Key.ENTER));
        final double start = played.getBackdrop().getTime();
        return entered && await(() -> played.getScenes().getActive() instanceof final PlayScene scene
                                     && scene.getStage().getState() == StageState.PLAYING
                                     && played.getRaster().getWaterLine() < Game.HEIGHT
                                     && played.getBackdrop().getTime() > start + PLAYED);
    }

    /**
     * Throws a failure of the launch again when the game was created: it then comes from the game or its loop, not
     * from a missing display, and the test must fail on it.
     *
     * @param exception The failure of the launch.
     */
    private void rethrowIfLaunched(IllegalStateException exception)
    {
        if (game.get() != null)
        {
            throw exception;
        }
    }

    /**
     * Runs the body of a watcher on its own thread, then quits the game.
     *
     * @return The thread, started.
     */
    private Thread watch()
    {
        final Thread thread = new Thread(() ->
        {
            try
            {
                if (!await(() -> givenUp.get() || isMenu()))
                {
                    failure.set("The menu never opened");
                }
                else if (!givenUp.get() && !plays())
                {
                    failure.set("No game was drawn with its water");
                }
            }
            finally
            {
                final Game launched = game.get();
                if (launched != null)
                {
                    launched.quit();
                }
            }
        });
        thread.start();
        return thread;
    }

    /**
     * With {@code --awt} the AWT platform runs the game.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    void testAwt() throws InterruptedException
    {
        final Thread watcher = watch();
        try
        {
            DesktopLauncher.launch(new String[]
            {
                DesktopLauncher.AWT_ARGUMENT
            }, options(), this::create);
        }
        catch (final IllegalStateException exception)
        {
            givenUp.set(true);
            watcher.join();
            rethrowIfLaunched(exception);
            Assumptions.abort("No display here: " + exception.getMessage());
        }
        watcher.join();

        assertInstanceOf(AwtPlatform.class, platform.get());
        assertEquals(FoxHop.TITLE, platform.get().getCapability(WindowAppearance.class).getTitle());
        assertSame(ICON, platform.get().getCapability(WindowAppearance.class).getIcon());
        assertNull(failure.get(), failure::get);
    }

    /**
     * With {@code --lwjgl} the LWJGL platform runs the game.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    @Tag("lwjgl")
    void testLwjgl() throws InterruptedException
    {
        final Thread watcher = watch();
        try
        {
            DesktopLauncher.launch(new String[]
            {
                DesktopLauncher.LWJGL_ARGUMENT
            }, options(), this::create);
        }
        catch (final IllegalStateException exception)
        {
            givenUp.set(true);
            watcher.join();
            rethrowIfLaunched(exception);
            Assumptions.abort("GLFW or OpenGL cannot start here: " + exception.getMessage());
        }
        watcher.join();

        assertInstanceOf(LwjglPlatform.class, platform.get());
        assertNull(failure.get(), failure::get);
    }
}
