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
 * Creates a platformer hero and a spark from {@code lionengine.object} files with the standard trait factories
 * (REQ-RT-007, REQ-DEF-002, REQ-STD-007, ADR-0032, ADR-0134, ADR-0137).
 *
 * <p>
 * {@link DefinedHero} registers {@code Transformable.FACTORY}, {@code Movable.FACTORY}, {@code Gravity.FACTORY},
 * {@code Jumpable.FACTORY}, {@code Collidable.FACTORY} and {@code Lifetime.FACTORY} under the ids
 * {@code lionengine:transformable} to {@code lionengine:lifetime}, reads {@link DefinedHero#HERO} and
 * {@link DefinedHero#SPARK} once and creates one object from each. The hero, a 0.5 m box with a jump impulse of
 * 5 m/s, falls from 3 m and lands on the floor of {@link Ground}, grounded, exactly as the hand-built hero of
 * {@link LandingExample}; the spark has a lifetime of a quarter of a second and is removed by the flush of its expiry
 * step. A typo or an invalid value in a file is a {@code DefinitionException} naming the file position, the id and the
 * parameter. Headless; {@link #run(Log)} logs the steps.
 * </p>
 *
 * @since 11.0.0
 */
public final class HeroDefinitionExample
{
    /** Steps played by {@link #run(Log)}: one second at 60 updates per second. */
    public static final int STEPS = 60;

    /**
     * Private constructor.
     */
    private HeroDefinitionExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Runs the example: plays {@link #STEPS} steps and logs the hero and the spark after each one.
     *
     * @param log The log, at level {@link LogLevel#INFO} or finer to see the steps.
     * @return The world after the last step.
     */
    public static DefinedHero run(Log log)
    {
        final DefinedHero defined = new DefinedHero();
        for (int step = 1; step <= STEPS; step++)
        {
            defined.step();
            log.log(LogLevel.INFO, "Step:", step);
            log.log(LogLevel.INFO, "Hero y:", defined.getHero().getY());
            log.log(LogLevel.INFO, defined.isSparkAlive() ? "Spark alive" : "Spark gone");
        }
        return defined;
    }
}
