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
package com.b3dgs.lionengine.testsupport;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.runtime.ControllableClock;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.runtime.RenderCallback;
import com.b3dgs.lionengine.runtime.UpdateCallback;

/**
 * A game loop wired without window, for the headless tests of a game: a {@link HeadlessPlatform} with a
 * {@link RecordingBackend} attached, and a {@link GameLoop} on a {@link ControllableClock}, run one frame at a time
 * (ADR-0045, ADR-0459, REQ-TEST-001, REQ-FE-001).
 *
 * <p>
 * The test creates it with the callbacks of its game, usually a {@code SceneManager} for both, prepares what it needs
 * (listeners, capabilities, a first scene), calls {@link #start()}, then {@link #run(int)}: each frame moves the clock
 * by one update step, so it runs one update and one render. The events a real platform would post are posted on
 * {@link #getPlatform()}. A test that needs another request, another backend or another clock step wires these types
 * itself. Not thread-safe: the test drives it from one thread, its runtime thread.
 * </p>
 *
 * @since 11.0.0
 */
public final class HeadlessGame
{
    /** Clock of the loop, moved by {@link #run(int)}. */
    private final ControllableClock clock = new ControllableClock();
    /** Render backend attached to the platform. */
    private final RecordingBackend backend = new RecordingBackend();
    /** Platform without window. */
    private final HeadlessPlatform platform;
    /** Game loop. */
    private final GameLoop loop;
    /** Duration of a frame, one update step, in nanoseconds. */
    private final long stepNanos;

    /**
     * Creates a game with the default loop configuration, 60 updates per second.
     *
     * @param width The logical frame width in pixels (positive).
     * @param height The logical frame height in pixels (positive).
     * @param update The update of the game (never {@code null}).
     * @param render The render of the game (never {@code null}).
     * @throws IllegalArgumentException If a size is not positive or a callback is {@code null}.
     */
    public HeadlessGame(int width, int height, UpdateCallback update, RenderCallback render)
    {
        this(width, height, LoopConfig.DEFAULT, update, render);
    }

    /**
     * Creates a game.
     *
     * @param width The logical frame width in pixels (positive).
     * @param height The logical frame height in pixels (positive).
     * @param config The loop configuration (never {@code null}).
     * @param update The update of the game (never {@code null}).
     * @param render The render of the game (never {@code null}).
     * @throws IllegalArgumentException If a size is not positive, or {@code config} or a callback is {@code null}.
     */
    public HeadlessGame(int width, int height, LoopConfig config, UpdateCallback update, RenderCallback render)
    {
        platform = new HeadlessPlatform(width, height);
        platform.attach(backend);
        loop = new GameLoop(config, clock, new Log(), update, render);
        stepNanos = config.stepNanos();
    }

    /**
     * Starts the loop on the platform and runs its first frame, at the time {@code 0} of the clock: it renders and runs
     * no update, since no time has passed.
     *
     * @throws IllegalStateException If the game is already started.
     */
    public void start()
    {
        platform.start(loop, loop.getInbox());
        platform.iterate();
    }

    /**
     * Runs frames, the clock moved by one update step before each: one update and one render per frame while the loop
     * runs at its normal speed.
     *
     * @param frames The number of frames (nothing is run if not positive).
     * @throws IllegalStateException If the game is not started, or the loop is stopped or failed.
     */
    public void run(int frames)
    {
        for (int i = 0; i < frames; i++)
        {
            clock.advance(stepNanos);
            platform.iterate();
        }
    }

    /**
     * Returns the platform, to post events, read the display state or set capabilities.
     *
     * @return The platform (never {@code null}).
     */
    public HeadlessPlatform getPlatform()
    {
        return platform;
    }

    /**
     * Returns the loop.
     *
     * @return The loop (never {@code null}).
     */
    public GameLoop getLoop()
    {
        return loop;
    }

    /**
     * Returns the clock of the loop, to let more time pass than {@link #run(int)} does.
     *
     * @return The clock (never {@code null}).
     */
    public ControllableClock getClock()
    {
        return clock;
    }

    /**
     * Returns the backend attached to the platform, which records the frames the game presents.
     *
     * @return The backend (never {@code null}).
     */
    public RecordingBackend getBackend()
    {
        return backend;
    }
}
