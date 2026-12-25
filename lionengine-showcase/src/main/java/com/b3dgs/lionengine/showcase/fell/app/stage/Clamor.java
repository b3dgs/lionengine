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
package com.b3dgs.lionengine.showcase.fell.app.stage;

/**
 * What is heard of the far battle: the strength of its noise, which never jumps, and its cries.
 */
final class Clamor
{
    /** Strength of the noise with none, one, two and three rows at blows. */
    private static final double[] BLOWS =
    {
        0.0, 0.5, 0.72, 0.9
    };
    /** Strength of the armies that run against each other, for each row, while none is at blows. */
    private static final double RUSH = 0.3;
    /** What an army full of ardour adds. */
    private static final double SURGE = 0.3;
    /** Seconds the noise takes to come and to go. */
    private static final double SWELL = 0.9;
    /** Seconds after a cry before that of a charge or of an army that becomes proud, at least. */
    static final double SHORT = 4.0;
    /** Seconds after a cry before that of an army that made the other one give way, at least: it happens often. */
    static final double LONG = 10.0;

    /** The strength of the noise. */
    private double strength;
    /** The cry to hear. */
    private int cry = Stage.CRY_NONE;
    /** Seconds since the last cry. */
    private double since;

    /**
     * Creates the silence.
     */
    Clamor()
    {
        super();
    }

    /**
     * Makes the silence.
     */
    void start()
    {
        strength = 0.0;
        cry = Stage.CRY_NONE;
        since = LONG;
    }

    /**
     * Advances the noise by a step.
     *
     * @param step The step, in seconds.
     * @param clashes The rows at blows.
     * @param charges The rows that charge.
     * @param ardour The ardour of the prouder army, in {@code [0, 1]}.
     */
    void update(double step, int clashes, int charges, double ardour)
    {
        since += step;
        final double surge = SURGE * Math.max(0.0, 2.0 * ardour - 1.0);
        final double noise = Math.min(1.0, Math.max(BLOWS[clashes], RUSH * charges) + surge);
        strength += (noise - strength) * Math.min(1.0, step / SWELL);
    }

    /**
     * Raises a cry, unless one was just heard.
     *
     * @param kind The constant of the stage.
     * @param silence The seconds without a cry before it.
     */
    void raise(int kind, double silence)
    {
        if (since >= silence)
        {
            cry = kind;
            since = 0.0;
        }
    }

    /**
     * Returns the strength of the noise.
     *
     * @return The strength, in {@code [0, 1]}.
     */
    double getStrength()
    {
        return strength;
    }

    /**
     * Returns the cry heard since the last call, and forgets it.
     *
     * @return The constant of the stage.
     */
    int poll()
    {
        final int heard = cry;
        cry = Stage.CRY_NONE;
        return heard;
    }
}
