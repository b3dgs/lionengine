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
package com.b3dgs.lionengine.ecs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.JsonReader;

/**
 * Allocation measure of {@link ObjectDefinition#replaceTrait(long, String)}: once the pools and the capacities fit the
 * busiest step, applying a trait again and flushing allocate nothing (REQ-RT-006, REQ-EDIT-004).
 */
final class ObjectDefinitionAllocationTest
{
    /** Objects per step. */
    private static final int OBJECTS = 1000;
    /** Measured steps. */
    private static final int STEPS = 1000;
    /** Allocation tolerance, in bytes, over every measured step. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** The file. */
    private static final String FILE = "{\"format\": \"lionengine.object\", \"version\": 1, \"traits\": "
                                       + "{\"test:health\": {\"points\": 5}, \"test:armor\": {\"points\": 2}}}";

    /**
     * Steady steps allocate nothing: each one applies the health of the definition again to every object, flushes,
     * and the warm-up grows the pools and the command log once.
     */
    @Test
    void testSteadyStateAllocatesNothing()
    {
        final World world = new World();
        final TraitStorage<Health> health = world.register(new HealthType());
        final TraitStorage<Health> armor = world.register(new HealthType());
        final TraitFactoryRegistry registry = new TraitFactoryRegistry(world);
        registry.register("test:health", health, new HealthFactory());
        registry.register("test:armor", armor, new HealthFactory());
        final ObjectDefinition definition = ObjectDefinition.read(new JsonReader().read(FILE, "objects/hero.json"),
                                                                  registry);
        final long[] ids = new long[OBJECTS];
        for (int i = 0; i < ids.length; i++)
        {
            ids[i] = definition.create();
        }
        world.flush();
        steps(world, definition, ids, STEPS);

        final long allocated = AllocationMeasure.steadyState(() -> steps(world, definition, ids, STEPS),
                                                             ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertEquals(OBJECTS, health.getCount());
        assertEquals(OBJECTS, armor.getCount());
    }

    /**
     * Runs steps.
     *
     * @param world The world.
     * @param definition The definition.
     * @param ids The living objects.
     * @param steps The number of steps.
     */
    private static void steps(World world, ObjectDefinition definition, long[] ids, int steps)
    {
        for (int step = 0; step < steps; step++)
        {
            for (final long id : ids)
            {
                definition.replaceTrait(id, "test:health");
            }
            world.flush();
        }
    }
}
