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
package com.b3dgs.lionengine;

/**
 * A delay, a repeating period or a cooldown counted in simulated seconds (REQ-TWEEN-003, ADR-0194).
 *
 * <p>
 * A timer is a plain object owned by the game and used on the runtime thread only. It advances only by the seconds
 * given to {@link #update(double)}, in the update step of the game (ADR-0017), never by a clock, so the same inputs
 * give the same fires on every machine (REQ-LOOP-004); a game that is paused gives no seconds and the timer waits.
 * Nothing is called back: the game reads the number of fires returned by {@link #update(double)}. A repeating timer fed
 * a long step fires once per elapsed period and keeps the remainder, as the game loop does (ADR-0017); a one-shot timer
 * fires once, then stops, so a cooldown is a one-shot timer read with {@link #isRunning()}. {@link #start(double)}
 * starts a one-shot timer, {@link #startRepeating(double)} a repeating one; a new timer is stopped. After construction
 * no call allocates (REQ-PERF-001).
 * </p>
 *
 * @since 11.0.0
 */
public final class Timer
{
    /** Period, in seconds. */
    private double period;
    /** Repeating flag. */
    private boolean repeating;
    /** Seconds left before the next fire, above {@code 0} while running. */
    private double remaining;
    /** Running flag. */
    private boolean running;

    /**
     * Creates a stopped timer.
     */
    public Timer()
    {
        super();
    }

    /**
     * Starts the timer for one fire after a delay, then stopped, or restarts it if it runs, reusing the object.
     * Allocates nothing. The timer is unchanged if the delay is refused.
     *
     * @param seconds The seconds before the fire, finite and above {@code 0}.
     * @throws IllegalArgumentException If the delay is {@code NaN}, infinite, zero or negative.
     */
    public void start(double seconds)
    {
        start(seconds, false);
    }

    /**
     * Starts the timer for a fire every period, until {@link #stop()}, or restarts it if it runs, reusing the object.
     * Allocates nothing. The timer is unchanged if the period is refused.
     *
     * @param periodSeconds The seconds before the first fire and between two fires, finite and above {@code 0}.
     * @throws IllegalArgumentException If the period is {@code NaN}, infinite, zero or negative.
     */
    public void startRepeating(double periodSeconds)
    {
        start(periodSeconds, true);
    }

    /**
     * Advances the timer. Does nothing and returns {@code 0} if the timer is stopped or finished. Allocates nothing.
     *
     * @param seconds The seconds to advance, finite and not negative.
     * @return The number of times the timer fired during the step: {@code 0} or {@code 1} for a one-shot timer, any
     *         number for a repeating one (capped to {@link Integer#MAX_VALUE}).
     * @throws IllegalArgumentException If {@code seconds} is {@code NaN}, infinite or negative.
     */
    public int update(double seconds)
    {
        if (!Double.isFinite(seconds) || seconds < 0.0)
        {
            throw new IllegalArgumentException("Timer step must be finite and not negative: " + seconds);
        }
        int fires = 0;
        if (running)
        {
            remaining -= seconds;
            if (remaining <= 0.0)
            {
                fires = fire();
            }
        }
        return fires;
    }

    /**
     * Stops the timer: it fires nothing more until the next start.
     */
    public void stop()
    {
        running = false;
        remaining = 0.0;
    }

    /**
     * Returns the seconds left before the next fire.
     *
     * @return The seconds left, above {@code 0} while the timer runs, {@code 0} if it is stopped or finished.
     */
    public double getRemaining()
    {
        return remaining;
    }

    /**
     * Returns whether the timer runs.
     *
     * @return {@code true} from {@link #start(double)} until its fire or {@link #stop()}, or from
     *         {@link #startRepeating(double)} until {@link #stop()}.
     */
    public boolean isRunning()
    {
        return running;
    }

    /**
     * Starts the timer.
     *
     * @param periodSeconds The seconds before the first fire, and between two fires if repeating.
     * @param repeat {@code true} to fire every period, {@code false} to fire once then stop.
     * @throws IllegalArgumentException If the period is {@code NaN}, infinite, zero or negative.
     */
    private void start(double periodSeconds, boolean repeat)
    {
        if (!Double.isFinite(periodSeconds) || periodSeconds <= 0.0)
        {
            throw new IllegalArgumentException("Timer period must be finite and above 0: " + periodSeconds);
        }
        period = periodSeconds;
        repeating = repeat;
        remaining = periodSeconds;
        running = true;
    }

    /**
     * Counts the fires of a timer whose remaining time went to {@code 0} or below: a one-shot timer stops, a repeating
     * timer keeps the remainder of the last period.
     *
     * @return The fires of the step.
     */
    private int fire()
    {
        final int fires;
        if (repeating)
        {
            final double count = Math.floor(-remaining / period) + 1.0;
            remaining += count * period;
            if (remaining <= 0.0)
            {
                remaining = period;
            }
            fires = (int) Math.min(count, Integer.MAX_VALUE);
        }
        else
        {
            running = false;
            remaining = 0.0;
            fires = 1;
        }
        return fires;
    }
}
