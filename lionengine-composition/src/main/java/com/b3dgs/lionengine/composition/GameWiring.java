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
import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.runtime.SceneManager;

/**
 * The loop wiring of a game: the steps 2 to 6 of the startup wiring done for the game (ADR-0040, ADR-0151,
 * {@code interfaces.md} section 4, REQ-SCENE-001, REQ-RT-001).
 *
 * <p>
 * The constructor attaches the render backend to the platform and creates the {@link GameLoop}, its {@link
 * SceneManager} and the {@link CommandBuffer} of the logical frame of the platform. The update callback of the loop
 * advances every input state added with {@link #addInput(InputState)}, in the order they were added, then updates the
 * scene manager; the render callback sizes the command buffer to the logical frame of the platform when a scene
 * switched it (ADR-0451), clears it, renders the scene manager into it and presents it through the backend. An optional
 * {@link LoopHook} set with {@link #setLoopHook(LoopHook)} is called at the start of each step, before the input states
 * advance, at its end, once the scenes updated, around each render and between the render of the scenes and the
 * present (ADR-0153, ADR-0467, ADR-0542). The game creates its input
 * adapters, audio backend and loaders with {@link #getInbox()} (step 4), adds its input states, attaches its audio
 * system with {@link #attachAudio(Audio)}, then calls {@link #start(Scene)} with its first scene, or {@link #start()}
 * when a scene flow gives it, {@link #stop()} to quit and {@link #close()} once the loop has stopped.
 * </p>
 *
 * <p>
 * A game that needs nothing special of its front-end leaves the platform, the renderer, the devices, the saves and the
 * close to the launcher of that front-end, which creates this wiring and gives it to the game in a {@link GameContext}
 * (ADR-0487).
 * </p>
 *
 * <p>
 * Ownership: the game owns the platform, the render backend, the resources, the audio system and every loaded image,
 * map and sound, and releases them itself; this wiring holds references only. {@link #close()} leaves the scenes and
 * removes the {@link BackgroundAudioPause} it attached, the only things it created that outlive a frame.
 * </p>
 *
 * <p>
 * Threads: created on the thread that creates the platform, before the loop starts; every other method is called on
 * that thread before {@link #start(Scene)}, or on the runtime thread (ADR-0018). The loop callbacks allocate nothing of
 * their own.
 * </p>
 *
 * @since 11.0.0
 */
public final class GameWiring
{
    /** Error of a call after the start. */
    private static final String ERROR_STARTED = "The game is already started";
    /** Error of a start with a scene when the scene manager already has one. */
    private static final String ERROR_GIVEN = "The scene manager already has a first scene";
    /** Error of a start without a scene. */
    private static final String ERROR_NO_SCENE = "The scene manager has no first scene";

    /**
     * Runs one step: calls the hook, advances the input states, updates the scenes, then calls the same hook again.
     *
     * @param hook The loop hook slot.
     * @param inputs The input states, in their order.
     * @param scenes The scene manager.
     * @param stepSeconds The step in seconds.
     */
    private static void update(LoopHookSlot hook, InputStates inputs, SceneManager scenes, double stepSeconds)
    {
        final LoopHook current = hook.get();
        current.beforeStep();
        inputs.advance();
        scenes.update(stepSeconds);
        current.afterStep();
    }

    /**
     * Sizes the commands to the logical frame of the platform when a scene switched it (ADR-0451).
     *
     * @param commands The command buffer of the frame.
     * @param platform The platform.
     * @param size The logical frame width and height the commands have, updated.
     */
    private static void follow(CommandBuffer commands, Platform platform, int[] size)
    {
        final int width = platform.getLogicalWidth();
        final int height = platform.getLogicalHeight();
        if (size[0] != width || size[1] != height)
        {
            commands.resize(width, height);
            size[0] = width;
            size[1] = height;
        }
    }

    /**
     * Renders one frame: calls the hook, clears the commands, renders the scenes into them, calls the same hook for
     * what the game draws over them, presents them, then calls the same hook again.
     *
     * @param hook The loop hook slot.
     * @param commands The command buffer of the frame.
     * @param scenes The scene manager.
     * @param backend The render backend.
     * @param alpha The presentation factor.
     * @param unscaledDeltaSeconds The real time since the previous render, in seconds.
     */
    private static void render(LoopHookSlot hook,
                               CommandBuffer commands,
                               SceneManager scenes,
                               RenderBackend backend,
                               double alpha,
                               double unscaledDeltaSeconds)
    {
        final LoopHook current = hook.get();
        current.beforeRender();
        commands.clear();
        scenes.render(alpha, unscaledDeltaSeconds);
        current.beforePresent(alpha, unscaledDeltaSeconds);
        backend.present(commands);
        current.afterRender();
    }

    /** The platform of the game. */
    private final Platform platform;
    /** The command buffer of the frame. */
    private final CommandBuffer commands;
    /** The scene manager. */
    private final SceneManager scenes = new SceneManager();
    /** The input states advanced at each step, in their order. */
    private final InputStates inputs = new InputStates();
    /** The loop hook, called around each step and each render. */
    private final LoopHookSlot hookSlot = new LoopHookSlot();
    /** The game loop. */
    private final GameLoop loop;
    /** The background audio pause attached by {@link #attachAudio(Audio)}, {@code null} if none. */
    private BackgroundAudioPause audioPause;
    /** {@code true} once started. */
    private boolean started;

    /**
     * Creates the wiring with the default loop configuration ({@link LoopConfig#DEFAULT}) and the time of
     * {@code System.nanoTime}.
     *
     * @param platform The platform of the game, configured and not started (never {@code null}).
     * @param backend The render backend of the platform (never {@code null}).
     * @param commandCapacity The initial capacity of the command buffer, in entries (positive).
     * @param log The log of the loop (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null} or the capacity is not positive.
     * @throws IllegalStateException If the platform is started.
     */
    public GameWiring(Platform platform, RenderBackend backend, int commandCapacity, Log log)
    {
        this(platform, backend, commandCapacity, LoopConfig.DEFAULT, System::nanoTime, log);
    }

    /**
     * Creates the wiring with its loop configuration and time source, for example a controllable clock in tests.
     *
     * @param platform The platform of the game, configured and not started (never {@code null}).
     * @param backend The render backend of the platform (never {@code null}).
     * @param commandCapacity The initial capacity of the command buffer, in entries (positive).
     * @param config The loop configuration (never {@code null}).
     * @param clock The time source of the loop (never {@code null}).
     * @param log The log of the loop (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null} or the capacity is not positive.
     * @throws IllegalStateException If the platform is started.
     */
    public GameWiring(Platform platform,
                      RenderBackend backend,
                      int commandCapacity,
                      LoopConfig config,
                      Clock clock,
                      Log log)
    {
        Checks.notNull(platform, "Platform");
        Checks.notNull(backend, "Backend");
        final CommandBuffer buffer = new CommandBuffer(platform.getLogicalWidth(),
                                                       platform.getLogicalHeight(),
                                                       commandCapacity);
        final int[] size =
        {
            platform.getLogicalWidth(), platform.getLogicalHeight()
        };
        final SceneManager manager = scenes;
        final InputStates states = inputs;
        final LoopHookSlot slot = hookSlot;
        loop = new GameLoop(config,
                            clock,
                            log,
                            step -> update(slot, states, manager, step),
                            (alpha, delta) ->
                            {
                                follow(buffer, platform, size);
                                render(slot, buffer, manager, backend, alpha, delta);
                            });
        platform.attach(backend);
        this.platform = platform;
        commands = buffer;
    }

    /**
     * Adds an input state, advanced at the start of each step, after the input states added before it.
     *
     * @param state The input state, of a {@link com.b3dgs.lionengine.input.Player} for example (never {@code null}).
     * @throws IllegalArgumentException If {@code state} is {@code null} or already added.
     */
    public void addInput(InputState state)
    {
        inputs.add(state);
    }

    /**
     * Removes an input state, no longer advanced from the next step. No effect if not added.
     *
     * @param state The input state.
     */
    public void removeInput(InputState state)
    {
        inputs.remove(state);
    }

    /**
     * Sets the loop hook, called at the start of each step, before the input states advance, at its end, before and
     * after each render and before its present, from the next step or render; it replaces the hook set before
     * (ADR-0153). Without a call, no hook runs.
     *
     * @param hook The loop hook (never {@code null}).
     * @throws IllegalArgumentException If {@code hook} is {@code null}.
     */
    public void setLoopHook(LoopHook hook)
    {
        hookSlot.set(hook);
    }

    /**
     * Attaches the audio system of the game: a {@link BackgroundAudioPause} pauses it while the application is in the
     * background, until {@link #close()} removes it (ADR-0147).
     *
     * @param audio The audio system of the game, created over an audio backend given {@link #getInbox()} (never
     *            {@code null}).
     * @throws IllegalArgumentException If {@code audio} is {@code null}.
     * @throws IllegalStateException If an audio system is already attached.
     */
    public void attachAudio(Audio audio)
    {
        if (audioPause != null)
        {
            throw new IllegalStateException("An audio system is already attached");
        }
        audioPause = BackgroundAudioPause.attach(platform, audio);
    }

    /**
     * Sets the first scene, then starts the platform with the loop and its inbox (step 6), as {@link #start()}.
     *
     * @param first The first scene, entered at the first frame boundary (never {@code null}).
     * @throws IllegalArgumentException If {@code first} is {@code null}.
     * @throws IllegalStateException If already started, or if the scene manager already has a first scene, given to it
     *             directly or by a scene flow: {@link #start()} starts with that one.
     */
    public void start(Scene first)
    {
        Checks.notNull(first, "First scene");
        checkNotStarted();
        if (!scenes.switchTo(first))
        {
            throw new IllegalStateException(ERROR_GIVEN);
        }
        start();
    }

    /**
     * Starts the platform with the loop and its inbox (step 6), the first scene already given to the scene manager: by
     * a scene flow started on it ({@link com.b3dgs.lionengine.runtime.SceneFlow#start(Object, SceneManager,
     * com.b3dgs.lionengine.LoopControl)} with {@link #getScenes()} and {@link #getLoop()}), or by
     * {@link SceneManager#switchTo(Scene)} (ADR-0487). Whether this call returns at once or when the loop stops depends
     * on the platform ({@link Platform#start(com.b3dgs.lionengine.LoopDriver, Inbox)}).
     *
     * @throws IllegalStateException If already started, or if the scene manager has no scene to enter.
     */
    public void start()
    {
        checkNotStarted();
        if (!scenes.isChangePending())
        {
            throw new IllegalStateException(ERROR_NO_SCENE);
        }
        started = true;
        platform.start(loop, loop.getInbox());
    }

    /**
     * Asks the loop to stop: a menu that quits, a window closed ({@link GameLoop#stop()}). Thread-safe; the game then
     * calls {@link #close()} once the platform has ended the loop.
     */
    public void stop()
    {
        loop.stop();
    }

    /**
     * Closes the inbox of the loop, then leaves every scene of the stack and removes the background audio pause; meant
     * for the end of the game, once the loop has stopped, outside any update and render. The loop closed the inbox
     * itself if it ran its last iteration; else the results that wait there are discarded here, on the calling thread
     * ({@link Inbox#close()}). Releases nothing the game owns. Idempotent.
     */
    public void close()
    {
        loop.getInbox().close();
        scenes.clear();
        if (audioPause != null)
        {
            audioPause.detach();
            audioPause = null;
        }
    }

    /**
     * Returns the inbox of the loop, for the input adapters, the audio backend and the loaders (step 4).
     *
     * @return The inbox (never {@code null}).
     */
    public Inbox getInbox()
    {
        return loop.getInbox();
    }

    /**
     * Returns the game loop, for its time scale, its stop and its lag reports.
     *
     * @return The loop (never {@code null}).
     */
    public GameLoop getLoop()
    {
        return loop;
    }

    /**
     * Returns the scene manager, to switch scenes and push overlays.
     *
     * @return The scene manager (never {@code null}).
     */
    public SceneManager getScenes()
    {
        return scenes;
    }

    /**
     * Returns the command buffer of the frame, cleared before each render and presented after it; the scenes add their
     * commands to it.
     *
     * @return The command buffer, the size of the logical frame of the platform, resized before the render that follows
     *         a switch of that size ({@link Platform#setLogicalSize(com.b3dgs.lionengine.platform.LogicalSize)},
     *         ADR-0451) (never {@code null}).
     */
    public CommandBuffer getCommands()
    {
        return commands;
    }

    /**
     * Checks that the game is not started.
     *
     * @throws IllegalStateException If already started.
     */
    private void checkNotStarted()
    {
        if (started)
        {
            throw new IllegalStateException(ERROR_STARTED);
        }
    }
}
