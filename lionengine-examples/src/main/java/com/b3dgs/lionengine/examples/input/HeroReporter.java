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
package com.b3dgs.lionengine.examples.input;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.runtime.Scene;

/**
 * Scene that runs the {@link Hero}, which advances its input state, then logs what changed; shared by
 * {@link InputDesktop} and {@link InputLwjgl}. It draws nothing.
 */
final class HeroReporter implements Scene
{
    /** Centimeters per meter, for the log. */
    private static final double CENTIMETERS_PER_METER = 100.0;

    /** The hero. */
    private final Hero hero;
    /** The log. */
    private final Log log;
    /** Jumps at the last step. */
    private int jumps;
    /** Shots at the last step. */
    private int shots;
    /** Position at the last step, in meters. */
    private double x;
    /** Whether the hero moved at the last step. */
    private boolean walking;

    /**
     * Creates the reporter.
     *
     * @param hero The hero.
     * @param log The log.
     */
    HeroReporter(Hero hero, Log log)
    {
        this.hero = hero;
        this.log = log;
    }

    @Override
    public void enter()
    {
        // Nothing to load.
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        // Nothing drawn: the example logs the hero.
    }

    @Override
    public void exit()
    {
        // Nothing to release.
    }

    @Override
    public void update(double stepSeconds)
    {
        hero.update(stepSeconds);
        if (hero.getJumps() != jumps)
        {
            jumps = hero.getJumps();
            log.log(LogLevel.INFO, "Hero jumps:", jumps);
        }
        if (hero.getShots() != shots)
        {
            shots = hero.getShots();
            log.log(LogLevel.INFO, "Hero shots:", shots);
            log.log(LogLevel.INFO, "Hero aim in pixels:", Math.round(hero.getAimX()), Math.round(hero.getAimY()));
        }
        final boolean moved = Double.compare(x, hero.getX()) != 0;
        x = hero.getX();
        if (walking && !moved)
        {
            log.log(LogLevel.INFO, "Hero x in centimeters:", Math.round(x * CENTIMETERS_PER_METER));
        }
        walking = moved;
    }
}
