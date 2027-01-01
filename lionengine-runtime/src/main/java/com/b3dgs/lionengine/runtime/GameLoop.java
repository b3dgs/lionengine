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
package com.b3dgs.lionengine.runtime;

import java.util.concurrent.atomic.AtomicBoolean;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Clock;
import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LoopDriver;

/**
 * Fixed-step game loop (ADR-0017, ADR-0018, ADR-0031, ADR-0040, REQ-LOOP-001 to REQ-LOOP-013, REQ-RT-001, REQ-RT-002,
 * REQ-RT-009, ADR-0635).
 *
 * <p>
 * The platform calls {@link #iterate()} on its runtime thread while {@link #isRunning()}; the loop starts no thread.
 * One iteration, in this exact order:
 * </p>
 * <ol>
 * <li>read the control requests: pause, resume (the accumulator is cleared, so there is no catch-up), time scale and
 * fast forward;</li>
 * <li>deliver the inbox: every accepted event, in arrival order;</li>
 * <li>if paused, discard the elapsed time and go to step 6;</li>
 * <li>add the elapsed time: snapped to 1 to 4 steps when within the tolerance, capped at the lag cap (the excess is
 * counted and given to the {@link LagListener}), multiplied by the time scale and rounded to nanoseconds, the
 * remainder being carried;</li>
 * <li>while at least one step is accumulated, call {@link UpdateCallback#update(double)} with the constant step in
 * seconds;</li>
 * <li>call {@link RenderCallback#render(double, double)} once, with {@code alpha} in {@code [0, 1)} (frozen while
 * paused) and the real elapsed time in seconds, capped, whatever the pause and the time scale;</li>
 * <li>if a stop was requested, stop.</li>
 * </ol>
 *
 * <p>
 * The first iteration uses an elapsed time of {@code 0}. A pause is never lost: a pause requested and cancelled before
 * the same frame boundary is applied there as a pause immediately resumed, so the elapsed time is discarded (a short
 * trip to the background causes no catch-up). A long load is not caught up after {@link #dropLag()}: the next measure
 * of the clock gives an elapsed time of {@code 0} (ADR-0458). Fail-fast: an exception thrown by an update, a render, an
 * inbox event or the lag listener puts the loop in {@link LoopState#FAILED} and reaches the caller of
 * {@link #iterate()}; no render follows a failed update.
 * </p>
 *
 * <p>
 * A fast forward ({@link #setFastForward(double)}) runs the steps of a long sequence in a short real time, and leaves
 * out the renders there is no time for: each iteration runs steps back to back for 0.1 second of real time at most,
 * then renders once, so the window still shows about ten frames per second and the platform still reads its inputs on a
 * machine that cannot hold the speed. The steps are those of real time, in the same order and of the same duration.
 * </p>
 *
 * <p>
 * The iteration that stops or fails the loop ends by closing the {@link #getInbox() inbox}: the events that wait there
 * are discarded, on the runtime thread, and those posted after are refused ({@link Inbox#close()}). A loop that ends
 * without that last iteration, such as on Android, leaves the close to the wiring of the game.
 * </p>
 *
 * <p>
 * Threads: {@link #iterate()} and the other methods on the runtime thread; the control requests
 * ({@link #pause()}, {@link #resume()}, {@link #dropLag()}, {@link #stop()}, {@link #setTimeScale(double)},
 * {@link #setFastForward(double)}) and posting to the {@link #getInbox() inbox} from any thread. An iteration
 * allocates nothing in steady state.
 * </p>
 *
 * @since 11.0.0
 */
public final class GameLoop implements LoopDriver
{
    /** Real time the steps of one iteration may take in a fast forward before the render, in nanoseconds. */
    private static final long FAST_FORWARD_NANOS = 100_000_000L;

    /** Time source. */
    private final Clock clock;
    /** Simulation step. */
    private final UpdateCallback update;
    /** Presentation of a frame. */
    private final RenderCallback render;
    /** Frame rate cap of the configuration, in Hz, {@link LoopDriver#UNCAPPED} for none. */
    private final int maxFrameRate;
    /** Duration of the fixed step given to the updates, in seconds. */
    private final double stepSeconds;
    /** Accumulated simulation time. */
    private final FixedStepAccumulator time;
    /** Events from other threads. */
    private final BoundedInbox inbox;
    /** Whether a pause was requested since the last frame boundary, even if a resume followed. */
    private final AtomicBoolean pauseSeen = new AtomicBoolean();
    /** Whether the time elapsed since the last measure of the clock is dropped, read at the next measure. */
    private final AtomicBoolean lagDropRequested = new AtomicBoolean();
    /** Requested pause, read at the next frame boundary. */
    private volatile boolean pauseRequested;
    /** Requested stop, read at the end of the iteration. */
    private volatile boolean stopRequested;
    /** Requested time scale, read at the next frame boundary. */
    private volatile double requestedTimeScale;
    /** Requested fast forward speed, read at the next frame boundary. */
    private volatile double requestedFastForward = LoopConfig.NO_FAST_FORWARD;
    /** Fast forward speed applied by the last iteration. */
    private double fastForward = LoopConfig.NO_FAST_FORWARD;
    /** Current state. */
    private LoopState state = LoopState.CREATED;
    /** Listener of the dropped lag, {@code null} if none. */
    private LagListener lagListener;
    /** Whether the clock was read once. */
    private boolean measured;
    /** Clock time of the previous iteration, in nanoseconds. */
    private long lastNanos;
    /** Presentation factor given to the last render. */
    private double alpha;
    /** Number of iterations that dropped time. */
    private long droppedLagCount;
    /** Total dropped time, in seconds. */
    private double droppedLagSeconds;

    /**
     * Creates a loop measuring time with {@code System.nanoTime}.
     *
     * @param config The configuration (never {@code null}).
     * @param log The log of the inbox drop reports (never {@code null}).
     * @param update The simulation step (never {@code null}).
     * @param render The presentation of a frame (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public GameLoop(LoopConfig config, Log log, UpdateCallback update, RenderCallback render)
    {
        this(config, System::nanoTime, log, update, render);
    }

    /**
     * Creates a loop with its time source, for example a controllable clock in tests.
     *
     * @param config The configuration (never {@code null}).
     * @param clock The monotonic time source (never {@code null}).
     * @param log The log of the inbox drop reports (never {@code null}).
     * @param update The simulation step (never {@code null}).
     * @param render The presentation of a frame (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public GameLoop(LoopConfig config, Clock clock, Log log, UpdateCallback update, RenderCallback render)
    {
        Checks.notNull(config, "Configuration");
        Checks.notNull(clock, "Clock");
        Checks.notNull(log, "Log");
        Checks.notNull(update, "Update callback");
        Checks.notNull(render, "Render callback");

        this.clock = clock;
        this.update = update;
        this.render = render;
        stepSeconds = config.stepSeconds();
        maxFrameRate = config.maxFrameRate();
        time = new FixedStepAccumulator(config);
        inbox = new BoundedInbox(config.inboxCapacity(), log);
        requestedTimeScale = config.timeScale();
    }

    /**
     * Returns the inbox of the loop, to hand to the event producers (platform, input adapters, loaders).
     *
     * @return The inbox (never {@code null}); delivered at the start of each iteration, closed at the end of the loop.
     */
    public Inbox getInbox()
    {
        return inbox;
    }

    /**
     * Returns the state.
     *
     * @return The state (never {@code null}).
     */
    public LoopState getState()
    {
        return state;
    }

    /**
     * Returns the time scale applied by the last iteration.
     *
     * @return The time scale, the configured one before the first iteration; a fast forward does not change it.
     */
    public double getTimeScale()
    {
        return time.getTimeScale();
    }

    /**
     * Requests a fast forward, applied at the next frame boundary and kept until another request (ADR-0635): the
     * simulation goes at this speed, multiplied by the time scale, or as fast as the machine runs the steps if it
     * cannot hold it. Meant for a tool, such as a key of a debug mode held to reach the end of a level, or to see what
     * happens after an hour of play.
     *
     * <p>
     * An iteration runs the steps due until 0.1 second of real time has passed, then renders once; the steps left are
     * given up, without being counted as dropped lag. It also gives them up, after the step that runs, when the speed
     * asked changes or when a pause or a stop is requested: a game that ends the fast forward in an update stops at
     * that step. Input states advanced at each step see a key held during all the steps of an iteration, since the
     * platform reads the devices between two iterations. What follows real time, such as the music, is not
     * accelerated, and a networked session must not be.
     * </p>
     *
     * @param speed The speed in [{@link LoopConfig#NO_FAST_FORWARD}, {@link LoopConfig#MAX_FAST_FORWARD}]:
     *            {@code 1.0} ends the fast forward, {@code 20.0} plays one minute in 3 seconds, the highest one plays
     *            as fast as possible.
     * @throws IllegalArgumentException If {@code speed} is outside its range or not a number.
     */
    public void setFastForward(double speed)
    {
        LoopConfig.checkFastForward(speed);
        requestedFastForward = speed;
    }

    /**
     * Returns the fast forward speed applied by the last iteration.
     *
     * @return The speed, {@link LoopConfig#NO_FAST_FORWARD} for none.
     */
    public double getFastForward()
    {
        return fastForward;
    }

    /**
     * Sets the listener of the time dropped by the lag cap.
     *
     * @param listener The listener, {@code null} for none.
     */
    public void setLagListener(LagListener listener)
    {
        lagListener = listener;
    }

    /**
     * Returns the number of iterations that dropped time beyond the lag cap.
     *
     * @return The number of drops since creation.
     */
    public long getDroppedLagCount()
    {
        return droppedLagCount;
    }

    /**
     * Returns the total time dropped beyond the lag cap.
     *
     * @return The dropped time since creation, in seconds.
     */
    public double getDroppedLagSeconds()
    {
        return droppedLagSeconds;
    }

    @Override
    public void iterate()
    {
        if (state == LoopState.STOPPED || state == LoopState.FAILED)
        {
            throw new IllegalStateException("The loop is " + state);
        }
        boolean completed = false;
        try
        {
            final boolean resumed = applyRequests();
            inbox.deliverAll();
            final long elapsedNanos = measure();
            if (state == LoopState.RUNNING)
            {
                advance(elapsedNanos, resumed);
            }
            render.render(alpha, time.cap(elapsedNanos) / LoopConfig.NANOS_PER_SECOND);
            if (stopRequested)
            {
                state = LoopState.STOPPED;
            }
            completed = true;
        }
        finally
        {
            if (!completed)
            {
                state = LoopState.FAILED;
            }
            if (!isRunning())
            {
                inbox.close();
            }
        }
    }

    /**
     * Returns the frame rate cap of the configuration (ADR-0448).
     *
     * @return {@link LoopConfig#maxFrameRate()}.
     */
    @Override
    public int getMaxFrameRate()
    {
        return maxFrameRate;
    }

    @Override
    public boolean isRunning()
    {
        return state == LoopState.RUNNING || state == LoopState.PAUSED;
    }

    @Override
    public void pause()
    {
        pauseRequested = true;
        pauseSeen.set(true);
    }

    @Override
    public void resume()
    {
        pauseRequested = false;
    }

    @Override
    public void dropLag()
    {
        lagDropRequested.set(true);
    }

    @Override
    public void stop()
    {
        stopRequested = true;
    }

    @Override
    public void setTimeScale(double scale)
    {
        LoopConfig.checkTimeScale(scale);
        requestedTimeScale = scale;
    }

    /**
     * Applies the control requests at the frame boundary.
     *
     * @return {@code true} if the loop resumes in this iteration, after a pause or a pause cancelled since the last
     *         boundary: the elapsed time is discarded.
     */
    private boolean applyRequests()
    {
        time.setTimeScale(requestedTimeScale);
        fastForward = requestedFastForward;
        final boolean seen = pauseSeen.getAndSet(false);
        final boolean pause = pauseRequested;
        if (state == LoopState.CREATED)
        {
            state = LoopState.RUNNING;
        }
        boolean resumed = false;
        if (pause && state == LoopState.RUNNING)
        {
            state = LoopState.PAUSED;
        }
        else if (!pause && (seen || state == LoopState.PAUSED))
        {
            state = LoopState.RUNNING;
            time.clear();
            resumed = true;
        }
        return resumed;
    }

    /**
     * Reads the clock.
     *
     * @return The real time elapsed since the previous iteration, in nanoseconds, {@code 0} for the first one and when
     *         the lag is dropped.
     */
    private long measure()
    {
        final long now = clock.nanoTime();
        long elapsedNanos = 0L;
        final boolean dropped = lagDropRequested.getAndSet(false);
        if (measured && !dropped)
        {
            elapsedNanos = Math.max(0L, now - lastNanos);
        }
        measured = true;
        lastNanos = now;
        return elapsedNanos;
    }

    /**
     * Accumulates the elapsed time and runs the steps.
     *
     * @param elapsedNanos The real time elapsed since the previous iteration, in nanoseconds.
     * @param resumed {@code true} if the loop resumes in this iteration: no time is accumulated.
     */
    private void advance(long elapsedNanos, boolean resumed)
    {
        final boolean fast = fastForward > LoopConfig.NO_FAST_FORWARD;
        if (!resumed)
        {
            final long droppedNanos = time.add(elapsedNanos, fastForward);
            if (droppedNanos > 0L && !fast)
            {
                reportLag(droppedNanos);
            }
        }
        boolean stepping = time.takeStep();
        while (stepping)
        {
            update.update(stepSeconds);
            if (fast && isFastForwardOver())
            {
                time.clear();
            }
            stepping = time.takeStep();
        }
        alpha = time.getAlpha();
    }

    /**
     * Tells whether the iteration gives up the steps left of its fast forward: the time of its steps is spent, or a
     * request made meanwhile changes what follows.
     *
     * @return {@code true} if no step follows before the render.
     */
    private boolean isFastForwardOver()
    {
        return Double.compare(requestedFastForward, fastForward) != 0
               || pauseRequested
               || stopRequested
               || clock.nanoTime() - lastNanos >= FAST_FORWARD_NANOS;
    }

    /**
     * Counts and reports dropped time.
     *
     * @param droppedNanos The dropped time, in nanoseconds, positive.
     */
    private void reportLag(long droppedNanos)
    {
        final double seconds = droppedNanos / LoopConfig.NANOS_PER_SECOND;
        droppedLagCount++;
        droppedLagSeconds += seconds;
        if (lagListener != null)
        {
            lagListener.onLag(seconds);
        }
    }
}
