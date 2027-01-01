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
package com.b3dgs.lionengine.editor.view;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Clock;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.editor.ViewScene;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.runtime.LoopState;

/**
 * The loop of a view of the engine in the desktop editor, headless (desktop-editor.md, "Views of the engine" and
 * "Lifecycle and threads", ADR-0334 decision 2, ADR-0364): a {@link GameLoop} at the default update rate whose update
 * steps the {@link ViewScene} of the view and whose render writes its frame into a {@link CommandBuffer} of the logical
 * frame, presents it with the render backend of the view and tells the {@link FrameListener}.
 *
 * <p>
 * The platform of the view runs the loop: it is started with {@code platform.start(view.getLoop(),
 * view.getLoop().getInbox())} after the backend is attached, and iterated once per frame while
 * {@link #isActive()}. Play and pause are those of the loop: a pause takes effect at the next iteration, from which
 * the scene is no longer updated and its last state is rendered. One step ({@link #step()}) runs the update of the
 * scene once, at once, while paused, since the loop has no single step: the next frame shows it. The time scale is
 * that of the loop, one of the slowdowns of the in-game editor: {@link #SCALE_NORMAL}, {@link #SCALE_HALF} and
 * {@link #SCALE_QUARTER}.
 * </p>
 *
 * <p>
 * Thread: the thread that iterates the loop, which is the runtime thread of the view (ADR-0018): the Swing event
 * thread in the desktop editor, so that a change of a document always happens between two steps. Not thread-safe.
 * </p>
 *
 * @since 11.0.0
 */
public final class EngineView
{
    /** Time scale of a view running at the speed of the game. */
    public static final double SCALE_NORMAL = 1.0;
    /** Time scale of a view running at half the speed of the game. */
    public static final double SCALE_HALF = 0.5;
    /** Time scale of a view running at a quarter of the speed of the game. */
    public static final double SCALE_QUARTER = 0.25;
    /** Initial number of entries of the buffer of the frames; it grows when a frame needs more. */
    private static final int BUFFER_CAPACITY = 64;
    /** Error of a step of a closed view. */
    private static final String ERROR_CLOSED = "View closed";

    /**
     * Tells whether a time scale is one of the slowdowns of a view.
     *
     * @param scale The time scale.
     * @return {@code true} for {@link #SCALE_NORMAL}, {@link #SCALE_HALF} and {@link #SCALE_QUARTER}.
     */
    private static boolean isSlowdown(double scale)
    {
        return Double.compare(scale, SCALE_NORMAL) == 0
               || Double.compare(scale, SCALE_HALF) == 0
               || Double.compare(scale, SCALE_QUARTER) == 0;
    }

    /** Scene of the view. */
    private final ViewScene scene;
    /** Update and render callbacks of the loop. */
    private final ViewSteps steps;
    /** Loop of the view. */
    private final GameLoop loop;
    /** Duration of one step, in seconds. */
    private final double stepSeconds;
    /** {@code true} while paused. */
    private boolean paused;
    /** Time scale of the loop. */
    private double timeScale = SCALE_NORMAL;
    /** {@code true} once closed. */
    private boolean closed;

    /**
     * Creates a view running at the speed of the game, its scene created by a factory for its backend.
     *
     * @param backend The render backend that presents the frames, attached to the platform of the view (never
     *            {@code null}).
     * @param logicalWidth The logical frame width of the platform in pixels (positive).
     * @param logicalHeight The logical frame height of the platform in pixels (positive).
     * @param factory The factory of the scene (never {@code null}, never returning {@code null}).
     * @param clock The clock of the loop, {@code System::nanoTime} in the editor (never {@code null}).
     * @param log The log of the loop (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}, a size is not positive, or the factory returns
     *             {@code null}.
     */
    public EngineView(RenderBackend backend,
                      int logicalWidth,
                      int logicalHeight,
                      ViewSceneFactory factory,
                      Clock clock,
                      Log log)
    {
        Checks.notNull(backend, "Backend");
        Checks.notNull(factory, "Factory");
        Checks.notNull(clock, "Clock");
        Checks.notNull(log, "Log");
        Checks.positive(logicalWidth, logicalHeight, "Logical frame");
        scene = factory.create(backend);
        if (scene == null)
        {
            throw new IllegalArgumentException("The factory created no scene");
        }
        final CommandBuffer buffer = new CommandBuffer(logicalWidth, logicalHeight, BUFFER_CAPACITY);
        steps = new ViewSteps(scene, backend, buffer);
        loop = new GameLoop(LoopConfig.DEFAULT, clock, log, steps, steps);
        stepSeconds = LoopConfig.DEFAULT.stepSeconds();
    }

    /**
     * Returns the loop of the view, which its platform runs.
     *
     * @return The loop.
     */
    public GameLoop getLoop()
    {
        return loop;
    }

    /**
     * Returns the scene of the view.
     *
     * @return The scene created by the factory.
     */
    public ViewScene getScene()
    {
        return scene;
    }

    /**
     * Sets the size of the frame of the view, once its platform has it ({@code ViewPlatform.resize}); the
     * scene is told by its owner.
     *
     * @param logicalWidth The logical frame width in pixels (positive).
     * @param logicalHeight The logical frame height in pixels (positive).
     * @throws IllegalArgumentException If a size is not positive; nothing changes then.
     */
    public void resize(int logicalWidth, int logicalHeight)
    {
        steps.resize(logicalWidth, logicalHeight);
    }

    /**
     * Sets the listener told after each frame presented.
     *
     * @param listener The listener, {@code null} for none.
     */
    public void setFrameListener(FrameListener listener)
    {
        steps.setListener(listener);
    }

    /**
     * Resumes the view: from the next iteration the scene is updated again, the time paused not caught up.
     */
    public void play()
    {
        paused = false;
        loop.resume();
    }

    /**
     * Pauses the view: from the next iteration the scene is no longer updated, and its last state is rendered.
     */
    public void pause()
    {
        paused = true;
        loop.pause();
    }

    /**
     * Tells whether the view is paused.
     *
     * @return {@code true} after {@link #pause()} or {@link #step()}, until {@link #play()}.
     */
    public boolean isPaused()
    {
        return paused;
    }

    /**
     * Runs one step of the scene at once, pausing the view first if it runs: the next frame shows it, and no other
     * step follows until {@link #play()} or another step.
     *
     * @throws IllegalStateException If the view is closed.
     */
    public void step()
    {
        if (closed)
        {
            throw new IllegalStateException(ERROR_CLOSED);
        }
        if (!paused)
        {
            pause();
        }
        steps.update(stepSeconds);
    }

    /**
     * Sets the time scale of the view, applied by the loop at its next iteration.
     *
     * @param scale {@link #SCALE_NORMAL}, {@link #SCALE_HALF} or {@link #SCALE_QUARTER}.
     * @throws IllegalArgumentException If the scale is another value.
     */
    public void setTimeScale(double scale)
    {
        if (!isSlowdown(scale))
        {
            throw new IllegalArgumentException("Time scale of a view must be 1, 0.5 or 0.25: " + scale);
        }
        timeScale = scale;
        loop.setTimeScale(scale);
    }

    /**
     * Returns the time scale of the view.
     *
     * @return {@link #SCALE_NORMAL}, {@link #SCALE_HALF} or {@link #SCALE_QUARTER}.
     */
    public double getTimeScale()
    {
        return timeScale;
    }

    /**
     * Returns the number of steps the scene ran.
     *
     * @return The steps of the loop and the single steps, since the creation.
     */
    public long getSteps()
    {
        return steps.getSteps();
    }

    /**
     * Tells whether the loop can run another iteration.
     *
     * @return {@code false} once the view is closed, or its loop stopped or failed.
     */
    public boolean isActive()
    {
        final LoopState state = loop.getState();
        return !closed && state != LoopState.STOPPED && state != LoopState.FAILED;
    }

    /**
     * Closes the view: its loop is asked to stop and its scene is closed. Nothing if already closed.
     */
    public void close()
    {
        if (!closed)
        {
            closed = true;
            loop.stop();
            scene.close();
        }
    }
}
