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
package com.b3dgs.lionengine.showcase.bog.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.LockSupport;
import java.util.function.BooleanSupplier;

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
import com.b3dgs.lionengine.showcase.bog.Fixtures;
import com.b3dgs.lionengine.showcase.bog.Maps;

/**
 * Launches the game through the {@link DesktopLauncher} in a real window, once on each desktop platform: the platform
 * the launch argument chooses, the menu shown, the CRT offered, the system cursor hidden, and a match started on a
 * random map whose layers were made with the assets, which the loop of the platform draws on its own thread
 * (REQ-DOC-001, REQ-FILTER-001, REQ-PLATFORM-004, ADR-0138, ADR-0272, ADR-0277).
 *
 * <p>
 * Platform tests: they need a display and, on LWJGL, OpenGL, as under {@code xvfb-run} with Mesa llvmpipe in the Linux CI
 * job.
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

    /** The platform the game was created on. */
    private final AtomicReference<Platform> platform = new AtomicReference<>();
    /** The game. */
    private final AtomicReference<Game> game = new AtomicReference<>();
    /** What the watcher saw, {@code null} while all went well. */
    private final AtomicReference<String> failure = new AtomicReference<>();

    /**
     * Creates the options of the game without its saves.
     *
     * @return The options.
     */
    private static LaunchOptions options()
    {
        return DesktopLauncher.createOptions(BogAndBone.TITLE, Game.WIDTH, Game.HEIGHT, ICON).withStorage(null);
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
        final Game created = Game.create(context, Assets.createResources(),
                                         1L);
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
     * Tells whether the menu is the active scene.
     *
     * @return {@code true} once the loop ran.
     */
    private boolean isMenu()
    {
        return game.get() != null && game.get().getScenes().getActive() instanceof MenuScene;
    }

    /**
     * Chooses a random map and starts a match from the menu: the action of {@code PLAY} posted to the runtime thread,
     * since the pointer of a window may rest over another row of the menu.
     *
     * @return {@code true} once the match runs on a map that is not one of the two drawn.
     */
    private boolean plays()
    {
        final Game played = game.get();
        played.getSettings().changeMap(2);
        played.getInbox().post(() -> played.getPlay().start(false));
        final boolean entered = await(() -> played.getScenes().getActive() instanceof PlayScene);
        final Maps maps = played.getAssets().getMaps();
        return entered && await(() -> played.getScenes().getActive() instanceof final PlayScene scene
                                     && scene.getMatch().getLevel() != Fixtures.crossing(maps)
                                     && scene.getMatch().getLevel() != Fixtures.barrows(maps)
                                     && scene.getMatch().getTime() > 0.0);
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
                if (!await(this::isMenu))
                {
                    failure.set("The menu never opened");
                }
                else if (!game.get().getDisplay().hasCrt())
                {
                    failure.set("The CRT is not offered");
                }
                else if (!game.get().getPointer().isDrawn())
                {
                    failure.set("The system cursor is not hidden");
                }
                else if (!plays())
                {
                    failure.set("No match started on a random map");
                }
            }
            finally
            {
                if (game.get() != null)
                {
                    game.get().quit();
                }
            }
        });
        thread.start();
        return thread;
    }

    /**
     * With {@code --awt} the AWT platform runs the game, with the CRT offered.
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
            Assumptions.abort("No display here: " + exception.getMessage());
        }
        watcher.join();

        assertInstanceOf(AwtPlatform.class, platform.get());
        assertEquals(BogAndBone.TITLE, platform.get().getCapability(WindowAppearance.class).getTitle());
        assertSame(ICON, platform.get().getCapability(WindowAppearance.class).getIcon());
        assertNull(failure.get(), failure::get);
    }

    /**
     * With {@code --lwjgl} the LWJGL platform runs the game, with the CRT offered.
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
            game.set(null);
            watcher.join();
            Assumptions.abort("GLFW or OpenGL cannot start here: " + exception.getMessage());
        }
        watcher.join();

        assertInstanceOf(LwjglPlatform.class, platform.get());
        assertNull(failure.get(), failure::get);
    }
}
