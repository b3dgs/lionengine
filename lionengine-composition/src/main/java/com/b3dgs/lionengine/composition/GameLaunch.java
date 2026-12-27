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
package com.b3dgs.lionengine.composition;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Clock;
import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.input.Gamepads;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.WindowAppearance;
import com.b3dgs.lionengine.platform.WindowIcon;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.runtime.Scene;

/**
 * The launch of a game, the part every front-end shares: for the author of a launcher, and for a headless test of a
 * game (ADR-0487). A game itself calls the launcher of its front-end and sees its {@link GameContext} only.
 *
 * <p>
 * Use, on the thread that creates the platform: create the platform and its render backend from the options, create the
 * launch, which attaches the renderer and gives the window its title and its icon, give it the devices, the audio
 * backend and the saves opened with {@link #getInbox()}, then {@link #start(GameFactory)}. Once the loop has stopped,
 * {@link #close()}, then close what the launcher opened, the audio backend and the gamepads, in that order: a
 * {@code try} with these three resources, the launch the last, does it, also when the start failed.
 * </p>
 *
 * <p>
 * A headless test creates the launch on the headless platform of {@code test-support} with its own clock, starts it
 * with the factory of the game, runs frames and closes it; what it does not give is silent, absent or in memory.
 * </p>
 *
 * @since 11.0.0
 */
public final class GameLaunch implements AutoCloseable
{
    /** Message logged where the platform has no window for the title and the icon. */
    private static final String NO_WINDOW = "No window here: the title and the icon of the game are not shown";

    /**
     * Gives the window its title and its icon, or logs that there is none.
     *
     * @param options The options.
     * @param platform The platform.
     */
    private static void setAppearance(LaunchOptions options, Platform platform)
    {
        final WindowAppearance appearance = platform.getCapability(WindowAppearance.class);
        if (appearance == null)
        {
            options.log().log(LogLevel.INFO, NO_WINDOW);
        }
        else
        {
            appearance.setTitle(options.title());
            final WindowIcon icon = options.icon();
            if (icon != null)
            {
                appearance.setIcon(icon);
            }
        }
    }

    /**
     * Runs a step of the close, keeping its failure for the end.
     *
     * @param step The step.
     * @param failure The first failure so far, {@code null} if none.
     * @return The first failure, the one of the step added to it.
     */
    private static RuntimeException run(Runnable step, RuntimeException failure)
    {
        RuntimeException first = failure;
        try
        {
            step.run();
        }
        // CHECKSTYLE IGNORE LINE: IllegalCatch
        catch (final RuntimeException exception)
        {
            if (first == null)
            {
                first = exception;
            }
            else
            {
                first.addSuppressed(exception);
            }
        }
        return first;
    }

    /** What the game gets. */
    private final GameContext context;

    /**
     * Creates the launch: the loop wiring of the game with the loop configuration of its options, the renderer attached
     * to the platform, and the title and the icon of the window.
     *
     * @param options The options of the game (never {@code null}).
     * @param platform The platform, created from the logical size, the display request and the log of the options, not
     *            started (never {@code null}).
     * @param renderer The render backend of the platform (never {@code null}).
     * @param clock The time source of the loop, {@code System::nanoTime} for a launcher (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If the platform is started.
     */
    public GameLaunch(LaunchOptions options, Platform platform, RenderBackend renderer, Clock clock)
    {
        super();
        context = new GameContext(options, platform, renderer, clock);
        setAppearance(options, platform);
    }

    /**
     * Returns the inbox of the loop, for the devices and the audio backend.
     *
     * @return The inbox (never {@code null}).
     */
    public Inbox getInbox()
    {
        return context.getWiring().getInbox();
    }

    /**
     * Returns what the game gets, for a test that reads it.
     *
     * @return The context (never {@code null}).
     */
    public GameContext getContext()
    {
        return context;
    }

    /**
     * Sets the built-in device of the platform: its keyboard and mouse, or its keys and touches.
     *
     * @param device The device, not attached (never {@code null}).
     * @throws IllegalArgumentException If {@code device} is {@code null}.
     */
    public void setDevice(InputDevice device)
    {
        Checks.notNull(device, "Device");
        context.setDevice(device);
    }

    /**
     * Sets the gamepads.
     *
     * @param gamepads The gamepads, closed by the launcher after the launch (never {@code null}).
     * @throws IllegalArgumentException If {@code gamepads} is {@code null}.
     */
    public void setGamepads(Gamepads gamepads)
    {
        Checks.notNull(gamepads, "Gamepads");
        context.setGamepads(gamepads);
    }

    /**
     * Sets the audio backend.
     *
     * @param backend The audio backend, closed by the launcher after the launch (never {@code null}).
     * @throws IllegalArgumentException If {@code backend} is {@code null}.
     */
    public void setAudioBackend(AudioBackend backend)
    {
        Checks.notNull(backend, "Audio backend");
        context.setAudioBackend(backend);
    }

    /**
     * Opens the saves under the name of the options, with their read limit. Without a name the opener is not called,
     * and the saves stay in memory. With one, a folder that cannot be used gives saves that are off
     * ({@link SaveStore#isOff()}), which the opener logs: the launch goes on (ADR-0481).
     *
     * @param opener The opener of the saves on this front-end (never {@code null}).
     * @throws IllegalArgumentException If {@code opener} is {@code null}.
     */
    public void openStorage(StorageOpener opener)
    {
        Checks.notNull(opener, "Opener");
        final LaunchOptions options = context.getOptions();
        final String name = options.storage();
        if (name == null)
        {
            context.setSaves(new SaveStore(new MemoryProvider(), options.readLimit()));
        }
        else
        {
            context.setSaves(opener.open(name, options.log(), options.readLimit()));
        }
    }

    /**
     * Creates the game, then starts the platform with its first scene. Whether this call returns at once or when the
     * loop stops depends on the platform ({@link Platform#start(com.b3dgs.lionengine.LoopDriver, Inbox)}). When it
     * fails, {@link #close()} still runs what the game asked for.
     *
     * @param factory The factory of the game (never {@code null}).
     * @throws IllegalArgumentException If {@code factory} is {@code null}.
     * @throws IllegalStateException If the launch is already started, or if the factory gave no scene and the scene
     *             manager has none.
     */
    public void start(GameFactory factory)
    {
        Checks.notNull(factory, "Factory");
        final GameWiring wiring = context.getWiring();
        final Scene first = factory.create(context);
        if (first == null)
        {
            wiring.start();
        }
        else
        {
            wiring.start(first);
        }
    }

    /**
     * Ends the game, once the loop has stopped: closes the inbox of the loop, whose waiting results are discarded
     * ({@link GameWiring#close()}), leaves every scene, stops the short sounds, then runs the tasks
     * of {@link GameContext#onClose(Runnable)}, the last one added first, where the game stops a long sound or a
     * playlist it kept across the scenes. A step that fails does not keep the next ones
     * from running: the first failure is thrown at the end, the others added to it. Idempotent.
     */
    @Override
    public void close()
    {
        RuntimeException failure = run(context.getWiring()::close, null);
        failure = run(context::stopSounds, failure);
        for (Runnable release = context.takeRelease(); release != null; release = context.takeRelease())
        {
            failure = run(release, failure);
        }
        if (failure != null)
        {
            throw failure;
        }
    }

    /**
     * Opens the saves of a game on a front-end: {@code SaveStore::openOrOff} on the desktop, the files folder of the
     * application on Android.
     *
     * @since 11.0.0
     */
    @FunctionalInterface
    public interface StorageOpener
    {
        /**
         * Opens the saves.
         *
         * @param name The name of the saves, valid ({@link LaunchOptions#storage()}).
         * @param log The log of the game, for the warning of saves that are off (never {@code null}).
         * @param readLimit The largest size of a save, in bytes, valid ({@link LaunchOptions#readLimit()}).
         * @return The saves, with this read limit (never {@code null}): off, and not an exception, when their folder
         *         cannot be used ({@link SaveStore#openOrOff(String, Log, int)}).
         */
        SaveStore open(String name, Log log, int readLimit);
    }
}
