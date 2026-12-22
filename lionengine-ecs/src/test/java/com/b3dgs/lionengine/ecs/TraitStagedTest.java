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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;

/**
 * Tests of {@link TraitStorage#getStaged(long)}: the trait added since the last flush, of a pending or an alive object
 * (REQ-ECS-012, ADR-0463).
 */
final class TraitStagedTest
{
    /** A small capacity, passed by the tests. */
    private static final int CAPACITY = 2;
    /** More objects than the capacity. */
    private static final int MANY = 9;
    /** Steps of a round of the allocation measure. */
    private static final int STEPS = 1000;
    /** Bytes tolerated by the allocation measure. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /** The world. */
    private final World world = new World(new WorldConfig(CAPACITY, CAPACITY));
    /** The storage. */
    private TraitStorage<Health> healths;

    /**
     * Registers the type.
     */
    @BeforeEach
    void register()
    {
        healths = world.register(new HealthType());
    }

    /**
     * The staged trait of a pending object is the instance the addition returned, then attached; after the flush, none
     * is staged.
     */
    @Test
    void testPendingObject()
    {
        final long id = world.create();
        assertNull(healths.getStaged(id));

        final Health added = healths.add(id);

        assertSame(added, healths.getStaged(id));
        assertThrows(IllegalStateException.class, () -> healths.get(id));

        world.flush();

        assertSame(added, healths.get(id));
        assertNull(healths.getStaged(id));
    }

    /**
     * On an alive object, the last addition is staged while the accessors read the attached one; a removal after it
     * leaves none.
     */
    @Test
    void testReplacedThenRemoved()
    {
        final long id = world.create();
        final Health attached = healths.add(id);
        world.flush();

        healths.add(id);
        final Health last = healths.add(id);

        assertSame(last, healths.getStaged(id));
        assertSame(attached, healths.get(id));

        healths.remove(id);

        assertNull(healths.getStaged(id));

        world.flush();

        assertNull(healths.getStaged(id));
        assertEquals(0, healths.getCount());
    }

    /**
     * Objects pending beyond the object and trait capacities keep their own staged trait, before and after the growth.
     */
    @Test
    void testBeyondCapacity()
    {
        final long[] ids = new long[MANY];
        for (int step = 0; step < 2; step++)
        {
            for (int i = 0; i < MANY; i++)
            {
                ids[i] = world.create();
            }
            healths.remove(ids[MANY - 1]);
            for (int i = 0; i < MANY; i++)
            {
                assertNull(healths.getStaged(ids[i]));
                healths.add(ids[i]).points = i;
            }
            for (int i = 0; i < MANY; i++)
            {
                assertEquals(i, healths.getStaged(ids[i]).points);
            }
            world.flush();
            for (int i = 0; i < MANY; i++)
            {
                assertNull(healths.getStaged(ids[i]));
                assertEquals(i, healths.get(ids[i]).points);
            }
        }
    }

    /**
     * The staged trait of a definition is the one of the object its creation makes, never of the object whose index it
     * reuses; an ID that names no object is refused.
     */
    @Test
    void testStaleId()
    {
        final long old = world.create();
        healths.add(old);
        world.remove(old);
        world.flush();
        final long id = world.create();
        healths.add(id);

        assertTrue(world.isPending(id));
        assertThrows(IllegalArgumentException.class, () -> healths.getStaged(old));
        assertThrows(IllegalArgumentException.class, () -> healths.getStaged(World.NO_OBJECT));
    }

    /**
     * Objects created, given a trait read again and removed at each step allocate nothing once warmed up.
     */
    @Test
    void testNoAllocation()
    {
        final long allocated = AllocationMeasure.steadyState(this::steps, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }

    /**
     * Runs steps, each creating objects, filling their staged trait and removing them at the next flush.
     */
    private void steps()
    {
        for (int step = 0; step < STEPS; step++)
        {
            for (int i = 0; i < MANY; i++)
            {
                final long id = world.create();
                healths.add(id);
                healths.getStaged(id).points = i;
                world.remove(id);
            }
            world.flush();
        }
    }
}
