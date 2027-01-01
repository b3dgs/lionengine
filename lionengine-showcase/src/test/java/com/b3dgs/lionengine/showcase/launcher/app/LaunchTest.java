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
package com.b3dgs.lionengine.showcase.launcher.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.LockSupport;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.composition.GameContext;
import com.b3dgs.lionengine.composition.LaunchOptions;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.WindowAppearance;
import com.b3dgs.lionengine.platform.WindowIcon;
import com.b3dgs.lionengine.platform.awt.AwtPlatform;
import com.b3dgs.lionengine.platform.lwjgl.LwjglPlatform;
import com.b3dgs.lionengine.showcase.DesktopLauncher;
import com.b3dgs.lionengine.showcase.GameIcon;
import com.b3dgs.lionengine.showcase.launcher.CatalogGame;

/**
 * Runs the launcher through the {@link DesktopLauncher} in a real window, once on each desktop platform, lets it draw
 * frames and ends it (REQ-DOC-001, ADR-0634).
 *
 * <p>
 * Platform tests: they need a display and, on LWJGL, OpenGL, as under {@code xvfb-run} with Mesa llvmpipe in the Linux
 * CI job.
 * </p>
 */
@Tag("platform")
final class LaunchTest
{
    /** Icon of the launcher. */
    private static final WindowIcon ICON = GameIcon.load(Game.class);
    /** Longest wait, in nanoseconds. */
    private static final long TIMEOUT = TimeUnit.SECONDS.toNanos(20L);
    /** Pause between two checks, in nanoseconds. */
    private static final long PAUSE_NANOS = TimeUnit.MILLISECONDS.toNanos(2L);
    /** Frames the launcher draws before it is ended. */
    private static final long FRAMES = 30L;

    /** The platform the launcher was created on. */
    private final AtomicReference<Platform> platform = new AtomicReference<>();
    /** The launcher. */
    private final AtomicReference<Game> game = new AtomicReference<>();
    /** {@code true} once the launch failed for want of a display: the watcher stops waiting. */
    private final AtomicBoolean aborted = new AtomicBoolean();
    /** What the watcher saw, {@code null} while all went well. */
    private final AtomicReference<String> failure = new AtomicReference<>();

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
        return DesktopLauncher.createOptions(Game.TITLE, Game.WIDTH, Game.HEIGHT, ICON).withStorage(null);
    }

    /**
     * Creates the launcher on the platform of the launcher.
     *
     * @param context What the launcher gives the game.
     * @return The launcher.
     */
    private Game create(GameContext context)
    {
        platform.set(context.getPlatform());
        final Game created = Game.create(context, List.of(CatalogGame.values()));
        game.set(created);
        return created;
    }

    /**
     * Tells whether the launcher has drawn its frames.
     *
     * @return {@code true} once the loop ran long enough.
     */
    private boolean hasDrawn()
    {
        return game.get() != null && game.get().getFrameTimes().getCount() >= FRAMES;
    }

    /**
     * Starts a thread that waits for the launcher to draw its frames, then ends it.
     *
     * @return The thread, started.
     */
    private Thread watch()
    {
        final Thread thread = new Thread(() ->
        {
            final long end = System.nanoTime() + TIMEOUT;
            while (!hasDrawn() && !aborted.get() && System.nanoTime() < end)
            {
                LockSupport.parkNanos(PAUSE_NANOS);
            }
            if (!hasDrawn() && !aborted.get())
            {
                failure.set("The launcher never drew its frames");
            }
            if (game.get() != null)
            {
                game.get().quit();
            }
        });
        thread.start();
        return thread;
    }

    /**
     * With {@code --awt} the AWT platform runs the launcher, in a window with its title and its icon.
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
            aborted.set(true);
            watcher.join();
            Assumptions.abort("No display here: " + exception.getMessage());
        }
        watcher.join();

        assertInstanceOf(AwtPlatform.class, platform.get());
        assertEquals(Game.TITLE, platform.get().getCapability(WindowAppearance.class).getTitle());
        assertSame(ICON, platform.get().getCapability(WindowAppearance.class).getIcon());
        assertNull(failure.get(), failure::get);
    }

    /**
     * With {@code --lwjgl} the LWJGL platform runs the launcher.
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
            aborted.set(true);
            watcher.join();
            Assumptions.abort("GLFW or OpenGL cannot start here: " + exception.getMessage());
        }
        watcher.join();

        assertInstanceOf(LwjglPlatform.class, platform.get());
        assertNull(failure.get(), failure::get);
    }
}
