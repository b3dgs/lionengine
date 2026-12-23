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

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.audio.SilentAudioBackend;
import com.b3dgs.lionengine.input.Gamepads;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.runtime.Clock;

/**
 * What the launcher of a front-end gives a game: its wiring, its renderer, its devices, its sound output and its saves
 * (ADR-0487).
 *
 * <p>
 * Given to {@link GameFactory#create(GameContext)}; the game keeps it as long as it runs. Nothing in it is missing on
 * a front-end or a machine that lacks something: without a sound device the audio backend is silent, without gamepads
 * there is no slot, without a folder the saves stay in memory. Only the {@linkplain #getDevice() built-in device} may
 * be {@code null}, in a headless test.
 * </p>
 *
 * <p>
 * Ownership: the launcher closes the audio backend and the gamepads. The game releases what it loaded in the
 * {@code exit} of its scenes, or, for what its scenes share, in a task of {@link #onClose(Runnable)}.
 * </p>
 *
 * <p>
 * Threads: created on the thread that creates the platform; every method is called on that thread before the start, or
 * on the runtime thread (ADR-0018).
 * </p>
 *
 * @since 11.0.0
 */
public final class GameContext
{
    /** Initial capacity of the command buffer, in entries: it grows with the busiest frame. */
    private static final int COMMANDS = 1024;

    /** The options of the game. */
    private final LaunchOptions options;
    /** The platform. */
    private final Platform platform;
    /** The render backend. */
    private final RenderBackend renderer;
    /** The time source of the loop. */
    private final Clock clock;
    /** The loop wiring. */
    private final GameWiring wiring;
    /** The tasks run at the end, in the order they were added. */
    private final List<Runnable> releases = new ArrayList<>();
    /** The built-in device, {@code null} if none. */
    private InputDevice device;
    /** The gamepads. */
    private Gamepads gamepads = new NoGamepads();
    /** The audio backend. */
    private AudioBackend audioBackend = new SilentAudioBackend();
    /** The audio system, {@code null} until {@link #getAudio()}. */
    private Audio audio;
    /** The saves. */
    private SaveStore saves = new SaveStore(new MemoryProvider());

    /**
     * Creates the context and its wiring, which attaches the renderer to the platform: silent, without a device, its
     * saves in memory, until a {@link GameLaunch} gives it more. A launcher and the test of a whole game create the
     * {@link GameLaunch} instead, which starts the game and runs its release tasks; this constructor is for a game
     * played by other means than a launch, such as a script or the test of a part of it.
     *
     * @param options The options of the game (never {@code null}).
     * @param platform The platform, not started (never {@code null}).
     * @param renderer The render backend of the platform (never {@code null}).
     * @param clock The time source of the loop (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If the platform is started.
     */
    public GameContext(LaunchOptions options, Platform platform, RenderBackend renderer, Clock clock)
    {
        super();
        if (options == null)
        {
            throw new IllegalArgumentException("Options must not be null");
        }
        this.options = options;
        this.platform = platform;
        this.renderer = renderer;
        this.clock = clock;
        wiring = new GameWiring(platform, renderer, COMMANDS, options.loop(), clock, options.log());
    }

    /**
     * Sets the built-in device.
     *
     * @param device The device.
     */
    void setDevice(InputDevice device)
    {
        this.device = device;
    }

    /**
     * Sets the gamepads.
     *
     * @param gamepads The gamepads.
     */
    void setGamepads(Gamepads gamepads)
    {
        this.gamepads = gamepads;
    }

    /**
     * Sets the audio backend.
     *
     * @param backend The audio backend.
     */
    void setAudioBackend(AudioBackend backend)
    {
        audioBackend = backend;
    }

    /**
     * Sets the saves.
     *
     * @param saves The saves.
     */
    void setSaves(SaveStore saves)
    {
        this.saves = saves;
    }

    /**
     * Stops every sound of the audio system of {@link #getAudio()}, which ends the thread that decodes the streamed
     * ones; nothing if the game never asked for it.
     */
    void stopSounds()
    {
        if (audio != null)
        {
            audio.stopAll();
        }
    }

    /**
     * Takes the task to run next at the end: the last one added that was not taken.
     *
     * @return The task, {@code null} when none is left.
     */
    Runnable takeRelease()
    {
        final Runnable release;
        if (releases.isEmpty())
        {
            release = null;
        }
        else
        {
            release = releases.remove(releases.size() - 1);
        }
        return release;
    }

    /**
     * Adds a task run once at the end of the game, for what its scenes share: images, sounds, a map. The tasks run once
     * every scene is left and the sounds of {@link #getAudio()} are stopped, the last one added first, on the thread
     * that closes the launch, also when the creation of the game or its loop failed.
     *
     * @param release The task (never {@code null}).
     * @throws IllegalArgumentException If {@code release} is {@code null}.
     */
    public void onClose(Runnable release)
    {
        if (release == null)
        {
            throw new IllegalArgumentException("Release must not be null");
        }
        releases.add(release);
    }

    /**
     * Plays an input state with every device: attaches the built-in device and each gamepad slot to it, and has the
     * wiring advance it at the start of each step ({@link GameWiring#addInput(InputState)}). For a game of one player;
     * a game of several gives each {@link com.b3dgs.lionengine.input.Player} its devices, from {@link #getDevice()} and
     * {@link #getGamepads()}, and adds their states to the wiring.
     *
     * @param state The input state (never {@code null}).
     * @throws IllegalArgumentException If {@code state} is {@code null} or already added to the wiring.
     */
    public void addInput(InputState state)
    {
        wiring.addInput(state);
        if (device != null)
        {
            device.attach(state);
        }
        for (int slot = 0; slot < gamepads.getGamepadCount(); slot++)
        {
            gamepads.getGamepad(slot).attach(state);
        }
    }

    /**
     * Returns the audio system of the game, created at the first call over {@link #getAudioBackend()} with its default
     * settings: paused while the application is in the background, its sounds stopped at the end of the game. A game
     * that wants other settings creates its own {@link Audio} instead, gives it to
     * {@link GameWiring#attachAudio(Audio)}, and stops or releases its sounds in a task of {@link #onClose(Runnable)}.
     *
     * @return The audio system, the same at every call (never {@code null}).
     * @throws IllegalStateException If the game already gave the wiring an audio system of its own.
     */
    public Audio getAudio()
    {
        if (audio == null)
        {
            final Audio created = new Audio(audioBackend);
            wiring.attachAudio(created);
            audio = created;
        }
        return audio;
    }

    /**
     * Returns the audio backend, silent without a sound device.
     *
     * @return The audio backend, closed by the launcher (never {@code null}).
     */
    public AudioBackend getAudioBackend()
    {
        return audioBackend;
    }

    /**
     * Returns the built-in device of the platform: the keyboard and the mouse, or the keys and the touches.
     *
     * @return The device, not attached yet; {@code null} if the platform has none, as a headless one.
     */
    public InputDevice getDevice()
    {
        return device;
    }

    /**
     * Returns the gamepads.
     *
     * @return The gamepads, without a slot where the machine has no gamepad library (never {@code null}).
     */
    public Gamepads getGamepads()
    {
        return gamepads;
    }

    /**
     * Returns the saves of the game, kept under the name of its options.
     *
     * @return The saves, in memory for the session without a name or when their folder is not available (never
     *         {@code null}).
     */
    public SaveStore getSaves()
    {
        return saves;
    }

    /**
     * Returns the loop wiring: the render commands, the scenes, the loop and its stop.
     *
     * @return The wiring, started and closed by the launcher (never {@code null}).
     */
    public GameWiring getWiring()
    {
        return wiring;
    }

    /**
     * Returns the platform.
     *
     * @return The platform, started by the launcher (never {@code null}).
     */
    public Platform getPlatform()
    {
        return platform;
    }

    /**
     * Returns the render backend, whose texture store holds the images of the game.
     *
     * @return The render backend (never {@code null}).
     */
    public RenderBackend getRenderer()
    {
        return renderer;
    }

    /**
     * Returns the time source of the loop.
     *
     * @return The clock (never {@code null}).
     */
    public Clock getClock()
    {
        return clock;
    }

    /**
     * Returns the options of the game.
     *
     * @return The options (never {@code null}).
     */
    public LaunchOptions getOptions()
    {
        return options;
    }

    /**
     * The gamepads of a front-end that gave none.
     */
    private static final class NoGamepads implements Gamepads
    {
        /**
         * Creates the gamepads.
         */
        NoGamepads()
        {
            super();
        }

        @Override
        public int getGamepadCount()
        {
            return 0;
        }

        @Override
        public InputDevice getGamepad(int slot)
        {
            throw new IllegalArgumentException("No gamepad slot: " + slot);
        }
    }
}
