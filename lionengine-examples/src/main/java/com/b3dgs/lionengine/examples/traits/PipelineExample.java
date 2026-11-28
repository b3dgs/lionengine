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
 * The standard pipeline: the five standard systems run together in their documented order, {@code Jump},
 * {@code Gravity}, {@code Movement}, {@code Collision}, {@code Lifetime}, with game systems between them (REQ-STD-007,
 * REQ-STD-008, ADR-0030, ADR-0034, ADR-0085).
 *
 * <p>
 * {@link Pipeline} builds the world on the floor of {@link Ground}. Each step is one {@code World.update} with the
 * constant step: a crate falls and lands on the floor; the hero jumps when the pad holds the jump, enters the sensor
 * above it while ascending and exits it while falling back; the enter creates a spark, removed at the flush of the step
 * its lifetime expires. Headless; {@link #run(Log)} logs the steps. A game drives the same world from its game loop,
 * as {@code PipelineExampleTest} does with a controllable clock.
 * </p>
 *
 * @since 11.0.0
 */
public final class PipelineExample
{
    /** Steps played by {@link #run(Log)}: three seconds at 60 updates per second. */
    public static final int STEPS = 180;

    /**
     * Private constructor.
     */
    private PipelineExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Runs the example: plays {@link #STEPS} steps and logs the objects after each one.
     *
     * @param log The log, at level {@link LogLevel#INFO} or finer to see the steps.
     * @return The pipeline after the last step.
     */
    public static Pipeline run(Log log)
    {
        final Pipeline pipeline = Pipeline.create(new Ground());
        for (int step = 1; step <= STEPS; step++)
        {
            pipeline.step();
            log.log(LogLevel.INFO, "Step:", step);
            log.log(LogLevel.INFO, "Crate y:", pipeline.getCrate().getY());
            log.log(LogLevel.INFO, "Hero y:", pipeline.getHero().getY());
            log.log(LogLevel.INFO, "Sensor enters:", pipeline.getEnters());
            log.log(LogLevel.INFO, "Sensor exits:", pipeline.getExits());
            log.log(LogLevel.INFO, pipeline.isSparkAlive() ? "Spark alive" : "No spark");
        }
        return pipeline;
    }
}
