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
 * A curve of easing: the fraction of a change reached at a fraction of its duration (REQ-TWEEN-001, ADR-0194).
 *
 * <p>
 * Each curve maps {@code 0} to {@code 0} and {@code 1} to {@code 1} exactly. All the curves but {@link #BACK_OUT} and
 * {@link #BOUNCE_OUT} never decrease and stay in [0, 1]; those two leave the monotone range between their endpoints:
 * {@link #BACK_OUT} goes above {@code 1} before it settles on {@code 1}, and {@link #BOUNCE_OUT} falls back below
 * {@code 1} at each bounce (it stays in [0, 1] but decreases). The formulas are the usual ones of the easing
 * catalogue (Penner, easings.net); the sine is the one of {@link EighthTurn}, the bits of {@link StrictMath} on every
 * platform (REQ-DET-003). Every curve allocates nothing.
 * </p>
 *
 * @since 11.0.0
 */
public enum Easing
{
    /** Constant speed: {@code t}. */
    LINEAR
    {
        @Override
        double shape(double t)
        {
            return t;
        }
    },
    /** Slow start and slow end: {@code t * t * (3 - 2 * t)}. */
    SMOOTHSTEP
    {
        @Override
        double shape(double t)
        {
            return t * t * (1.0 + 2.0 * (1.0 - t));
        }
    },
    /** Slow start, quadratic: {@code t * t}. */
    QUAD_IN
    {
        @Override
        double shape(double t)
        {
            return t * t;
        }
    },
    /** Slow end, quadratic: {@code t * (2 - t)}, that is {@code 1 - (1 - t) * (1 - t)}. */
    QUAD_OUT
    {
        @Override
        double shape(double t)
        {
            return t * (2.0 - t);
        }
    },
    /** Slow start and slow end, quadratic: {@code 2 * t * t} below one half, else {@code 1 - 2 * (1 - t)^2}. */
    QUAD_IN_OUT
    {
        @Override
        double shape(double t)
        {
            if (t < HALF)
            {
                return 2.0 * t * t;
            }
            final double u = 1.0 - t;
            return 1.0 - 2.0 * u * u;
        }
    },
    /** Slow start, cubic: {@code t * t * t}. */
    CUBIC_IN
    {
        @Override
        double shape(double t)
        {
            return t * t * t;
        }
    },
    /** Slow end, cubic: {@code 1 - (1 - t) * (1 - t) * (1 - t)}. */
    CUBIC_OUT
    {
        @Override
        double shape(double t)
        {
            final double u = 1.0 - t;
            return 1.0 - u * u * u;
        }
    },
    /** Slow start and slow end, cubic: {@code 4 * t^3} below one half, else {@code 1 - 4 * (1 - t)^3}. */
    CUBIC_IN_OUT
    {
        @Override
        double shape(double t)
        {
            if (t < HALF)
            {
                final double u = 2.0 * t;
                return u * u * u * HALF;
            }
            final double u = 2.0 - 2.0 * t;
            return 1.0 - u * u * u * HALF;
        }
    },
    /**
     * Slow start and slow end, sinusoidal: {@code (1 - cos(pi * t)) / 2}, that is {@code sin(pi * t / 2)^2}, mirrored
     * above one half: {@code 1 - sin(pi * (1 - t) / 2)^2}. The mirror keeps the sine on [0, pi / 4], the range of
     * {@link EighthTurn#sin(double)}, which allocates nothing (ADR-0292).
     */
    SINE_IN_OUT
    {
        @Override
        double shape(double t)
        {
            if (t < HALF)
            {
                final double s = EighthTurn.sin(HALF_PI * t);
                return s * s;
            }
            final double s = EighthTurn.sin(HALF_PI * (1.0 - t));
            return 1.0 - s * s;
        }
    },
    /**
     * Slow end that overshoots: {@code 1 + (c + 1) * (t - 1)^3 + c * (t - 1)^2} with {@code c = 1.70158}. It reaches
     * about {@code 1.1} before it settles on {@code 1}: it leaves [0, 1].
     */
    BACK_OUT
    {
        @Override
        double shape(double t)
        {
            final double u = t - 1.0;
            return 1.0 + (BACK_OVERSHOOT + 1.0) * u * u * u + BACK_OVERSHOOT * u * u;
        }
    },
    /**
     * Slow end that bounces: four parabolas of {@code 7.5625 * x * x} plus {@code 0}, {@code 0.75}, {@code 0.9375} and
     * {@code 0.984375}, shifted at {@code 1 / 2.75}, {@code 2 / 2.75} and {@code 2.5 / 2.75}. It touches {@code 1} at
     * each bounce and falls back below it: it never leaves [0, 1] but it decreases.
     */
    BOUNCE_OUT
    {
        @Override
        double shape(double t)
        {
            final double center;
            final double base;
            if (t < BOUNCE_1)
            {
                center = 0.0;
                base = 0.0;
            }
            else if (t < BOUNCE_2)
            {
                center = BOUNCE_1_CENTER;
                base = BOUNCE_1_BASE;
            }
            else if (t < BOUNCE_3)
            {
                center = BOUNCE_2_CENTER;
                base = BOUNCE_2_BASE;
            }
            else
            {
                center = BOUNCE_3_CENTER;
                base = BOUNCE_3_BASE;
            }
            final double x = t - center;
            return BOUNCE_SCALE * x * x + base;
        }
    };

    /** One half. */
    private static final double HALF = 0.5;
    /** Half of pi. */
    private static final double HALF_PI = Math.PI * HALF;
    /** Overshoot constant of {@link #BACK_OUT}. */
    private static final double BACK_OVERSHOOT = 1.70158;
    /** Scale of the parabolas of {@link #BOUNCE_OUT}. */
    private static final double BOUNCE_SCALE = 7.5625;
    /** Divisor of the bounce limits. */
    private static final double BOUNCE_DIVISOR = 2.75;
    /** End of the first bounce parabola. */
    private static final double BOUNCE_1 = 1.0 / BOUNCE_DIVISOR;
    /** End of the second bounce parabola. */
    private static final double BOUNCE_2 = 2.0 / BOUNCE_DIVISOR;
    /** End of the third bounce parabola. */
    private static final double BOUNCE_3 = 2.5 / BOUNCE_DIVISOR;
    /** Vertex of the second parabola. */
    private static final double BOUNCE_1_CENTER = 1.5 / BOUNCE_DIVISOR;
    /** Vertex of the third parabola. */
    private static final double BOUNCE_2_CENTER = 2.25 / BOUNCE_DIVISOR;
    /** Vertex of the fourth parabola. */
    private static final double BOUNCE_3_CENTER = 2.625 / BOUNCE_DIVISOR;
    /** Base of the second parabola. */
    private static final double BOUNCE_1_BASE = 0.75;
    /** Base of the third parabola. */
    private static final double BOUNCE_2_BASE = 0.9375;
    /** Base of the fourth parabola. */
    private static final double BOUNCE_3_BASE = 0.984375;

    /**
     * Returns the fraction of the change reached at a fraction of the duration. Allocates nothing.
     *
     * @param t The fraction of the duration, in [0, 1].
     * @return The fraction of the change: exactly {@code 0} at {@code t = 0} and exactly {@code 1} at {@code t = 1};
     *         in [0, 1] in between, except for {@link #BACK_OUT} and {@link #BOUNCE_OUT}.
     * @throws IllegalArgumentException If {@code t} is outside [0, 1] or {@code NaN}.
     */
    public double apply(double t)
    {
        if (!(t >= 0.0 && t <= 1.0))
        {
            throw new IllegalArgumentException("Easing fraction outside [0, 1]: " + t);
        }
        if (Double.compare(t, 0.0) == 0 || Double.compare(t, 1.0) == 0)
        {
            return t;
        }
        return shape(t);
    }

    /**
     * Tells whether the curve never decreases and stays in [0, 1], so that a change between two values never leaves
     * the range of its endpoints.
     *
     * @return {@code false} for {@link #BACK_OUT} and {@link #BOUNCE_OUT}, {@code true} for every other curve.
     */
    public boolean isMonotone()
    {
        return this != BACK_OUT && this != BOUNCE_OUT;
    }

    /**
     * Returns the fraction of the change reached at a fraction of the duration, without check.
     *
     * @param t The fraction of the duration, in ]0, 1[.
     * @return The fraction of the change.
     */
    abstract double shape(double t);
}
