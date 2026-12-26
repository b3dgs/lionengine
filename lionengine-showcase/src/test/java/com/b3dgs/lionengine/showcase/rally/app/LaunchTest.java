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
package com.b3dgs.lionengine.showcase.rally.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.LockSupport;
import java.util.function.BooleanSupplier;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.composition.GameContext;
import com.b3dgs.lionengine.composition.LaunchOptions;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.sdl.VirtualGamepad;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.WindowAppearance;
import com.b3dgs.lionengine.platform.WindowIcon;
import com.b3dgs.lionengine.platform.awt.AwtPlatform;
import com.b3dgs.lionengine.platform.lwjgl.LwjglPlatform;
import com.b3dgs.lionengine.showcase.DesktopLauncher;
import com.b3dgs.lionengine.showcase.GameIcon;
import com.b3dgs.lionengine.showcase.MenuOption;

/**
 * Launches the game through the {@link DesktopLauncher} in a real window, once on each desktop platform: the platform
 * the launch argument chooses, the CRT and the gamepads offered on both, a virtual gamepad starting a game
 * (REQ-DOC-001, REQ-IN-005, REQ-FILTER-001, ADR-0138).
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
    /** Longest wait for a press to start the game, in nanoseconds. */
    private static final long SHORT = TimeUnit.SECONDS.toNanos(2L);
    /** Number of tries to start the game with the gamepad. */
    private static final int ATTEMPTS = 5;
    /** Longest walk down the menu, in steps. */
    private static final int MAX_STEPS = 30;
    /** Time for the gamepad thread to see a release, in nanoseconds. */
    private static final long RELEASE_NANOS = TimeUnit.MILLISECONDS.toNanos(40L);
    /** Name of the virtual gamepad. */
    private static final String NAME = "Showcase gamepad";

    /** The platform the game was created on. */
    private final AtomicReference<Platform> platform = new AtomicReference<>();
    /** The game. */
    private final AtomicReference<Game> game = new AtomicReference<>();
    /** The number of gamepad slots the launcher gave, {@code 0} where SDL does not run. */
    private final AtomicInteger slots = new AtomicInteger();
    /** What the watcher saw, {@code null} while all went well. */
    private final AtomicReference<String> failure = new AtomicReference<>();

    /**
     * Creates the options of the game without its saves.
     *
     * @return The options.
     */
    private static LaunchOptions options()
    {
        return DesktopLauncher.createOptions(NeonRally.TITLE, Game.WIDTH, Game.HEIGHT, ICON).withStorage(null);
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
        slots.set(context.getGamepads().getGamepadCount());
        final Game created = Game.create(context, 1L);
        game.set(created);
        return created;
    }

    /**
     * Tells whether a game offers a seat to the gamepads exactly where its launcher has slots.
     *
     * <p>
     * The label of the seats belongs to the loop thread, which builds it while it draws the menu for the first time:
     * read from the thread of the watcher at that moment, it is still the empty label of a game without slots. So the
     * answer is awaited rather than read once.
     * </p>
     *
     * @param started The game.
     * @return {@code true} if it does.
     */
    private boolean hasSeats(Game started)
    {
        final boolean expected = slots.get() > 0;
        return await(() -> expected != started.getControls().getSeats().getLabel(started.getStrings()).isEmpty(),
                     SHORT);
    }

    /**
     * Waits for a condition.
     *
     * @param condition The condition.
     * @return {@code true} if it held before the timeout.
     */
    private static boolean await(BooleanSupplier condition)
    {
        return await(condition, TIMEOUT);
    }

    /**
     * Waits for a condition.
     *
     * @param condition The condition.
     * @param timeout The longest wait, in nanoseconds.
     * @return {@code true} if it held before the timeout.
     */
    private static boolean await(BooleanSupplier condition, long timeout)
    {
        final long end = System.nanoTime() + timeout;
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
     * Runs the body of a watcher on its own thread, then quits the game.
     *
     * @param watcher The body, run once the menu is active.
     * @return The thread, started.
     */
    private Thread watch(Runnable watcher)
    {
        final Thread thread = new Thread(() ->
        {
            try
            {
                if (await(this::isMenu))
                {
                    watcher.run();
                }
                else
                {
                    failure.set("The menu never opened");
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
     * With {@code --awt} the AWT platform runs the game: the CRT setting (on the CPU) is offered, and the gamepad seats
     * where SDL runs (ADR-0487).
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    void testAwt() throws InterruptedException
    {
        final Thread watcher = watch(() ->
        {
            final MenuScene menu = (MenuScene) game.get().getScenes().getActive();
            final Game started = game.get();
            if (!Options.CRT.isAvailable(started) || !hasSeats(started))
            {
                failure.set("The AWT platform lacks the CRT option or the gamepads: " + menu.getPage());
            }
        });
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
        assertEquals(NeonRally.TITLE, platform.get().getCapability(WindowAppearance.class).getTitle());
        assertSame(ICON, platform.get().getCapability(WindowAppearance.class).getIcon());
        assertNull(failure.get(), failure::get);
    }

    /**
     * With {@code --lwjgl} the LWJGL platform runs the game: the CRT is offered, and a virtual gamepad plugged in takes
     * the first seat and starts a game with {@code A}.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    @Tag("lwjgl")
    void testLwjgl() throws InterruptedException
    {
        final Thread watcher = watch(this::playWithGamepad);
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

    /**
     * Body of the watcher of the LWJGL launch: the CRT is offered, a virtual gamepad connects to the first seat, and
     * its {@code A} button starts a game.
     */
    private void playWithGamepad()
    {
        final Game running = game.get();
        final MenuScene menu = (MenuScene) running.getScenes().getActive();
        if (!running.getDisplay().hasCrt() || !Options.CRT.isAvailable(running))
        {
            failure.set("The CRT is not offered in the menu: " + menu.getPage());
            return;
        }
        if (slots.get() == 0 || !hasSeats(running))
        {
            return;
        }
        try (VirtualGamepad pad = new VirtualGamepad(NAME))
        {
            if (!await(() -> running.getControls().getSeats().isConnected(0)))
            {
                failure.set("The gamepad never connected: "
                            + running.getControls().getSeats().getLabel(running.getStrings()));
                return;
            }
            boolean started = false;
            for (int attempt = 0; attempt < ATTEMPTS && !started; attempt++)
            {
                started = select(pad, running) && press(pad, running);
            }
            if (!started)
            {
                failure.set("The gamepad did not start the game");
            }
        }
    }

    /**
     * Presses {@code A} on a virtual gamepad and waits for the game to start: the pointer of the display server may
     * move the choice off {@code PLAY} just before the press, which the caller then selects again.
     *
     * @param pad The virtual gamepad.
     * @param running The game.
     * @return {@code true} if the game started.
     */
    private static boolean press(VirtualGamepad pad, Game running)
    {
        pad.press(GamepadButton.A);
        final boolean started = await(() -> running.getScenes().getActive() instanceof MatchScene, SHORT);
        pad.release(GamepadButton.A);
        LockSupport.parkNanos(RELEASE_NANOS);
        return started;
    }

    /**
     * Moves the choice of the menu down with the D-pad of a virtual gamepad until it is on {@code PLAY}: the pointer of
     * the display server may have put it on another option.
     *
     * @param pad The virtual gamepad.
     * @param running The game.
     * @return {@code true} if the choice is on {@code PLAY}.
     */
    private static boolean select(VirtualGamepad pad, Game running)
    {
        final MenuScene menu = (MenuScene) running.getScenes().getActive();
        for (int i = 0; i < MAX_STEPS && menu.getSelected() != Options.PLAY; i++)
        {
            final MenuOption<Game> before = menu.getSelected();
            pad.press(GamepadButton.DPAD_DOWN);
            await(() -> menu.getSelected() != before);
            pad.release(GamepadButton.DPAD_DOWN);
            LockSupport.parkNanos(RELEASE_NANOS);
        }
        return menu.getSelected() == Options.PLAY;
    }

    /**
     * An unknown launch argument is refused before any window opens.
     */
    @Test
    void testUnknownArgument()
    {
        final String[] args =
        {
            "--vulkan"
        };
        final LaunchOptions options = options();

        assertThrows(IllegalArgumentException.class, () -> DesktopLauncher.launch(args, options, this::create));

        assertNull(game.get());
        assertNull(platform.get());
    }
}
