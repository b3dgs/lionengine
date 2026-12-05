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
 * A value moving from a number to another over a duration, along an {@link Easing} curve (REQ-TWEEN-002, ADR-0194).
 *
 * <p>
 * A tween is a plain object owned by the game and used on the runtime thread only. It advances only by the seconds
 * given to {@link #update(double)}, in the update step of the game (ADR-0017), never by a clock, so the same inputs
 * give the same values on every machine (REQ-LOOP-004). Nothing is called back: the game reads {@link #getValue()}
 * and {@link #isFinished()} in its own update. The value is {@code from + (to - from) * easing(elapsed / duration)}
 * and is exactly {@code to} once the duration is elapsed; a zero duration finishes at the first update. A tween is
 * reused with {@link #restart(double, double, double, Easing)}. After construction no call allocates (REQ-PERF-001).
 * </p>
 *
 * @since 11.0.0
 */
public final class Tween
{
    /** First value. */
    private double from;
    /** Last value. */
    private double to;
    /** Duration, in seconds. */
    private double duration;
    /** Curve. */
    private Easing easing;
    /** Elapsed time, in seconds, not above the duration. */
    private double elapsed;
    /** Seconds given beyond the duration by the update that finished the tween. */
    private double overflow;
    /** Current value. */
    private double value;
    /** Finished flag. */
    private boolean finished;

    /**
     * Creates a tween at its first value.
     *
     * @param from The first value, finite.
     * @param to The last value, finite.
     * @param durationSeconds The duration in seconds, finite and not negative; {@code 0} finishes at the first update.
     * @param easing The curve, not {@code null}.
     * @throws IllegalArgumentException If a value is {@code NaN} or infinite, the duration is negative, or the curve
     *             is {@code null}.
     */
    public Tween(double from, double to, double durationSeconds, Easing easing)
    {
        super();

        restart(from, to, durationSeconds, easing);
    }

    /**
     * Restarts the tween with new values, reusing the object. Allocates nothing. The tween is unchanged if an argument
     * is refused.
     *
     * @param from The first value, finite.
     * @param to The last value, finite.
     * @param durationSeconds The duration in seconds, finite and not negative; {@code 0} finishes at the first update.
     * @param easing The curve, not {@code null}.
     * @throws IllegalArgumentException If a value is {@code NaN} or infinite, the duration is negative, or the curve
     *             is {@code null}.
     */
    public void restart(double from, double to, double durationSeconds, Easing easing)
    {
        if (!Double.isFinite(from) || !Double.isFinite(to))
        {
            throw new IllegalArgumentException("Tween values must be finite: " + from + ", " + to);
        }
        if (!Double.isFinite(durationSeconds) || durationSeconds < 0.0)
        {
            throw new IllegalArgumentException("Tween duration must be finite and not negative: " + durationSeconds);
        }
        if (easing == null)
        {
            throw new IllegalArgumentException("Tween easing must not be null");
        }
        this.from = from;
        this.to = to;
        this.duration = durationSeconds;
        this.easing = easing;
        elapsed = 0.0;
        overflow = 0.0;
        value = from;
        finished = false;
    }

    /**
     * Advances the tween. Does nothing once the tween is finished. Allocates nothing.
     *
     * @param seconds The seconds to advance, finite and not negative.
     * @throws IllegalArgumentException If {@code seconds} is {@code NaN}, infinite or negative.
     */
    public void update(double seconds)
    {
        if (!Double.isFinite(seconds) || seconds < 0.0)
        {
            throw new IllegalArgumentException("Tween step must be finite and not negative: " + seconds);
        }
        if (finished)
        {
            return;
        }
        elapsed += seconds;
        if (elapsed >= duration)
        {
            overflow = elapsed - duration;
            elapsed = duration;
            value = to;
            finished = true;
        }
        else
        {
            value = from + (to - from) * easing.apply(elapsed / duration);
        }
    }

    /**
     * Returns the current value.
     *
     * @return The first value before the first update, exactly the last value once finished.
     */
    public double getValue()
    {
        return value;
    }

    /**
     * Returns whether the duration is elapsed.
     *
     * @return {@code true} once an update reached the duration.
     */
    public boolean isFinished()
    {
        return finished;
    }

    /**
     * Returns the time left over by the update that finished the tween, not carried into the value.
     *
     * @return The seconds given beyond the duration, {@code 0} while the tween runs.
     */
    public double getOverflow()
    {
        return overflow;
    }
}
