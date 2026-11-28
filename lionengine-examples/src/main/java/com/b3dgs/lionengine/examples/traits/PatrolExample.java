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
package com.b3dgs.lionengine.examples.traits;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;

/**
 * A game-defined trait and system run with the standard ones: guards patrol between two bounds with {@link Patrol}
 * and {@link PatrolSystem}, written on the model of the standard traits (REQ-STD-007, REQ-STD-008, REQ-TRAIT-001,
 * ADR-0011, ADR-0034, ADR-0085).
 *
 * <p>
 * {@link Patrolling} builds the world. Each step is one {@code World.update} with the constant step: the patrol system
 * at the game slot {@value PatrolSystem#SLOT} turns each guard at its bounds and sets its horizontal velocity, the
 * gravity, the movement and the collision with the floor of {@link Ground} do the rest. The walker goes back and forth
 * between 1 m and 5 m at 1.5 m/s; the faller lands, then walks between 2.5 m and 4 m. Headless; {@link #run(Log)} logs
 * the steps. The recipe is in {@code docs/game-development-guide.md}, "Recipe: a game-defined trait and system".
 * </p>
 *
 * @since 11.0.0
 */
public final class PatrolExample
{
    /** Steps played by {@link #run(Log)}: eight seconds at 60 updates per second. */
    public static final int STEPS = 480;

    /**
     * Private constructor.
     */
    private PatrolExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Runs the example: plays {@link #STEPS} steps and logs the guards after each one.
     *
     * @param log The log, at level {@link LogLevel#INFO} or finer to see the steps.
     * @return The patrolling world after the last step.
     */
    public static Patrolling run(Log log)
    {
        final Patrolling patrolling = new Patrolling();
        for (int step = 1; step <= STEPS; step++)
        {
            patrolling.step();
            log.log(LogLevel.INFO, "Step:", step);
            log.log(LogLevel.INFO, "Walker x:", patrolling.getWalker().getX());
            log.log(LogLevel.INFO, patrolling.getWalkerPatrol().isMovingRight() ? "Walker right" : "Walker left");
            log.log(LogLevel.INFO, "Faller x:", patrolling.getFaller().getX());
            log.log(LogLevel.INFO, "Faller y:", patrolling.getFaller().getY());
        }
        return patrolling;
    }
}
