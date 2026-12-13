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
package com.b3dgs.lionengine.examples.ecs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;

/**
 * Tests of {@link ObjectDefinitionExample}.
 */
final class ObjectDefinitionExampleTest
{
    /** Comparison tolerance of coordinates. */
    private static final double EPSILON = 1E-12;

    /**
     * Creates the registry of a new world.
     *
     * @return The registry.
     */
    private static TraitFactoryRegistry createRegistry()
    {
        final World world = new World();
        final TraitStorage<Fuse> fuses = world.register(TraitExample.FUSE);
        final TraitStorage<Spot> spots = world.register(ObjectDefinitionExample.SPOT);
        return ObjectDefinitionExample.createRegistry(world, fuses, spots);
    }

    /**
     * A bomb created from the definition is pending until the flush, then has its fuse and spot from the file.
     */
    @Test
    void testCreate()
    {
        final World world = new World();
        final TraitStorage<Fuse> fuses = world.register(TraitExample.FUSE);
        final TraitStorage<Spot> spots = world.register(ObjectDefinitionExample.SPOT);
        final TraitFactoryRegistry registry = ObjectDefinitionExample.createRegistry(world, fuses, spots);
        final ObjectDefinition bomb = ObjectDefinitionExample.read(registry, ObjectDefinitionExample.BOMB);

        final long id = bomb.create();
        assertFalse(world.isAlive(id));
        world.flush();

        assertTrue(world.isAlive(id));
        assertEquals(3, fuses.get(id).getStepsLeft());
        assertEquals(2.5, spots.get(id).getX(), EPSILON);
        assertEquals(0.0, spots.get(id).getY(), EPSILON);
    }

    /**
     * A living bomb is given the fuse of the changed file at the next flush, its spot staying the same instance.
     */
    @Test
    void testReplaceTrait()
    {
        final World world = new World();
        final TraitStorage<Fuse> fuses = world.register(TraitExample.FUSE);
        final TraitStorage<Spot> spots = world.register(ObjectDefinitionExample.SPOT);
        final TraitFactoryRegistry registry = ObjectDefinitionExample.createRegistry(world, fuses, spots);
        final long id = ObjectDefinitionExample.read(registry, ObjectDefinitionExample.BOMB).create();
        world.flush();
        final Spot spot = spots.get(id);

        ObjectDefinitionExample.read(registry, ObjectDefinitionExample.LONGER)
                               .replaceTrait(id, ObjectDefinitionExample.FUSE_ID);
        assertEquals(3, fuses.get(id).getStepsLeft());
        world.flush();

        assertEquals(5, fuses.get(id).getStepsLeft());
        assertSame(spot, spots.get(id));
    }

    /**
     * The typo is refused, naming the id and the parameter.
     */
    @Test
    void testTypoRefused()
    {
        final TraitFactoryRegistry registry = createRegistry();

        final String text = ObjectDefinitionExample.TYPO;

        final DefinitionException error = assertThrows(DefinitionException.class,
                                                       () -> ObjectDefinitionExample.read(registry, text));

        assertEquals(ObjectDefinitionExample.FUSE_ID, error.getId());
        assertEquals(ObjectDefinitionExample.SOURCE, error.getSource());
    }

    /**
     * A fuse of zero steps is refused by the factory.
     */
    @Test
    void testInvalidStepsRefused()
    {
        final TraitFactoryRegistry registry = createRegistry();
        final String text = ObjectDefinitionExample.BOMB.replace("\"steps\": 3", "\"steps\": 0");

        final DefinitionException error = assertThrows(DefinitionException.class,
                                                       () -> ObjectDefinitionExample.read(registry, text));

        assertEquals("steps", error.getParameter());
    }

    /**
     * A placed bomb has the values of the level over the parameters of the file, the others as the file gives them.
     */
    @Test
    void testPlaced()
    {
        final World world = new World();
        final TraitStorage<Fuse> fuses = world.register(TraitExample.FUSE);
        final TraitStorage<Spot> spots = world.register(ObjectDefinitionExample.SPOT);
        final TraitFactoryRegistry registry = ObjectDefinitionExample.createRegistry(world, fuses, spots);

        final long id = ObjectDefinitionExample.readPlaced(registry, ObjectDefinitionExample.PLACED).create();
        world.flush();

        assertEquals(7, fuses.get(id).getStepsLeft());
        assertEquals(2.5, spots.get(id).getX(), EPSILON);
        assertEquals(1.0, spots.get(id).getY(), EPSILON);
    }

    /**
     * A value of the placed bomb refused by the factory is located in the level.
     */
    @Test
    void testPlacedValueRefused()
    {
        final TraitFactoryRegistry registry = createRegistry();
        final String placed = ObjectDefinitionExample.PLACED.replace("\"steps\": 7", "\"steps\": 0");

        final DefinitionException error = assertThrows(DefinitionException.class,
                                                       () -> ObjectDefinitionExample.readPlaced(registry, placed));

        assertEquals(ObjectDefinitionExample.LEVEL, error.getSource());
        assertEquals(4, error.getLine());
        assertEquals("steps", error.getParameter());
    }

    /**
     * The run creates every bomb and the placed one.
     */
    @Test
    void testRun()
    {
        final Log log = new Log();
        log.setLevel(LogLevel.INFO);

        assertEquals(ObjectDefinitionExample.BOMBS + 1, ObjectDefinitionExample.run(log));
    }
}
