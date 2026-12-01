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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.traits.Jumpable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Tests of {@link HeroDefinitionExample} and {@link DefinedHero}.
 */
final class HeroDefinitionExampleTest
{
    /** Tolerance on accumulated values. */
    private static final double EPSILON = 1e-12;
    /** The step the hero lands at, as the hand-built hero of {@link Landing}. */
    private static final int LANDING_STEP = 36;
    /** The first step the spark is gone at. */
    private static final int SPARK_STEP = 16;

    /**
     * The hero has the values of its file and the defaults of the others; its previous position is its position.
     */
    @Test
    void testHeroFromFile()
    {
        final DefinedHero defined = new DefinedHero();

        final Transformable hero = defined.getHero();
        assertEquals(1.5, hero.getX(), EPSILON);
        assertEquals(3.0, hero.getY(), EPSILON);
        assertEquals(1.5, hero.getPreviousX(), EPSILON);
        assertEquals(3.0, hero.getPreviousY(), EPSILON);
        assertEquals(0.5, hero.getWidth(), EPSILON);
        final Jumpable jumpable = defined.getHeroJumpable();
        assertEquals(5.0, jumpable.getImpulse(), EPSILON);
        assertTrue(jumpable.isVariableHeight());
        assertEquals(Jumpable.DEFAULT_COYOTE_TIME, jumpable.getCoyoteTime(), EPSILON);
        assertEquals(0.5, defined.getHeroCollidable().getHeight(), EPSILON);
        assertEquals(-1, defined.getHeroCollidable().getMask());
    }

    /**
     * The hero created from the file falls and lands at the step of the hand-built hero, grounded, on the floor.
     */
    @Test
    void testLands()
    {
        final DefinedHero defined = new DefinedHero();
        final Landing landing = new Landing();
        for (int step = 1; step <= LANDING_STEP; step++)
        {
            defined.step();
            landing.step();
            assertEquals(landing.getHero().getY(), defined.getHero().getY(), EPSILON, "Step " + step);
            assertEquals(step >= LANDING_STEP, defined.getHeroJumpable().isGrounded(), "Step " + step);
        }

        assertEquals(Ground.FLOOR_TOP + 0.25, defined.getHero().getY(), EPSILON);
    }

    /**
     * The spark lives its lifetime, then is removed by the flush.
     */
    @Test
    void testSpark()
    {
        final DefinedHero defined = new DefinedHero();
        for (int step = 1; step < SPARK_STEP; step++)
        {
            defined.step();
            assertTrue(defined.isSparkAlive(), "Step " + step);
        }

        defined.step();

        assertFalse(defined.isSparkAlive());
    }

    /**
     * A runtime state in the file is refused, naming the id and the parameter.
     */
    @Test
    void testRuntimeStateRefused()
    {
        final World world = new World();
        final TraitFactoryRegistry registry = new TraitFactoryRegistry(world);
        final String text = "{\"format\": \"lionengine.object\", \"version\": 1, \"traits\": "
                            + "{\"lionengine:jumpable\": {\"impulse\": 5.0, \"grounded\": true}}}";

        registry.register("lionengine:jumpable", world.register(Jumpable.TYPE), Jumpable.FACTORY);
        final JsonValue root = new JsonReader().read(text, "hero.json");

        final DefinitionException error = assertThrows(DefinitionException.class,
                                                       () -> ObjectDefinition.read(root, registry));

        assertEquals("lionengine:jumpable", error.getId());
    }

    /**
     * The run plays every step and the spark is gone.
     */
    @Test
    void testRun()
    {
        final Log log = new Log();
        log.setLevel(LogLevel.INFO);

        final DefinedHero defined = HeroDefinitionExample.run(log);

        assertFalse(defined.isSparkAlive());
        assertTrue(defined.getHeroJumpable().isGrounded());
    }
}
