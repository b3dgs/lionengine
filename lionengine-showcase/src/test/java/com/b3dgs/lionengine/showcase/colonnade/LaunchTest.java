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
package com.b3dgs.lionengine.showcase.colonnade;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.LockSupport;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.WindowAppearance;
import com.b3dgs.lionengine.platform.WindowIcon;
import com.b3dgs.lionengine.platform.awt.AwtPlatform;
import com.b3dgs.lionengine.platform.lwjgl.LwjglPlatform;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.showcase.DesktopLauncher;
import com.b3dgs.lionengine.showcase.GameIcon;

/**
 * Launches the demo through the {@link DesktopLauncher} in a real window, once on each desktop platform, lets it draw
 * frames and ends it (REQ-DOC-001, ADR-0304).
 *
 * <p>
 * Platform tests: they need a display and, on LWJGL, OpenGL, as under {@code xvfb-run} with Mesa llvmpipe in the Linux
 * CI job.
 * </p>
 */
@Tag("platform")
final class LaunchTest
{
    /** Icon of the demo. */
    private static final WindowIcon ICON = GameIcon.load(Game.class);
    /** Longest wait, in nanoseconds. */
    private static final long TIMEOUT = TimeUnit.SECONDS.toNanos(20L);
    /** Pause between two checks, in nanoseconds. */
    private static final long PAUSE_NANOS = TimeUnit.MILLISECONDS.toNanos(2L);
    /** Frames the demo draws before it is ended. */
    private static final long FRAMES = 30L;

    /** The platform the demo was created on. */
    private final AtomicReference<Platform> platform = new AtomicReference<>();
    /** The demo. */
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
     * Creates the demo on the platform of the launcher.
     *
     * @param given The platform.
     * @param renderer The renderer.
     * @param log The log.
     * @return The demo.
     */
    private Game create(Platform given, RenderBackend renderer, Log log)
    {
        platform.set(given);
        final Game created = Game.create(given, renderer, System::nanoTime, log);
        game.set(created);
        return created;
    }

    /**
     * Tells whether the demo has drawn its frames.
     *
     * @return {@code true} once the loop ran long enough.
     */
    private boolean hasDrawn()
    {
        return game.get() != null && game.get().getFrameTimes().getCount() >= FRAMES;
    }

    /**
     * Starts a thread that waits for the demo to draw its frames, then ends it.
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
                failure.set("The demo never drew its frames");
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
     * Without argument the AWT platform runs the demo, in a window with its title and its icon.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    void testAwt() throws InterruptedException
    {
        final Thread watcher = watch();
        try
        {
            DesktopLauncher.launch(new String[0],
                                   Game.WIDTH,
                                   Game.HEIGHT,
                                   MoonlitColonnade.TITLE,
                                   ICON,
                                   null,
                                   this::create);
        }
        catch (final IllegalStateException exception)
        {
            aborted.set(true);
            watcher.join();
            Assumptions.abort("No display here: " + exception.getMessage());
        }
        watcher.join();

        assertInstanceOf(AwtPlatform.class, platform.get());
        assertEquals(MoonlitColonnade.TITLE, platform.get().getCapability(WindowAppearance.class).getTitle());
        assertSame(ICON, platform.get().getCapability(WindowAppearance.class).getIcon());
        assertNull(failure.get(), failure::get);
    }

    /**
     * With {@code --lwjgl} the LWJGL platform runs the demo.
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
            }, Game.WIDTH, Game.HEIGHT, MoonlitColonnade.TITLE, ICON, null, this::create);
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
