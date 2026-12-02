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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Tests of {@link TraitReader} and {@link TraitStorage#createReader(Query)}: the same traits as the checked access, by
 * position, across the flushes; the refusals at creation and at a position outside the query; the read by a listener
 * during a flush (REQ-ECS-005, REQ-ECS-009, ADR-0157).
 */
final class TraitReaderTest
{
    /** Objects of the tests. */
    private static final int OBJECTS = 8;

    /** The world. */
    private final World world = new World();
    /** Storage of the first trait type. */
    private final TraitStorage<Health> health = world.register(new HealthType());
    /** Storage of the second trait type. */
    private final TraitStorage<Health> armor = world.register(new HealthType());
    /** Storage of a trait type no object has. */
    private final TraitStorage<Health> shield = world.register(new HealthType());

    /**
     * Creates the test.
     */
    TraitReaderTest()
    {
        super();
    }

    /**
     * Creates objects with both traits, every other one without the second.
     *
     * @return The IDs created.
     */
    private long[] populate()
    {
        final long[] ids = new long[OBJECTS];
        for (int i = 0; i < OBJECTS; i++)
        {
            ids[i] = world.create();
            health.add(ids[i]).points = i;
            if (i % 2 == 0)
            {
                armor.add(ids[i]).points = -i;
            }
        }
        world.flush();
        return ids;
    }

    /**
     * Asserts that the readers give, at each position, the traits the storages give for the ID of the position.
     *
     * @param query The query.
     * @param healths The reader of the first type.
     * @param armors The reader of the second type.
     * @param expected The expected number of objects.
     */
    private void assertReads(Query query, TraitReader<Health> healths, TraitReader<Health> armors, int expected)
    {
        assertEquals(expected, query.getCount());
        for (int i = 0; i < expected; i++)
        {
            final long id = query.getId(i);
            assertSame(health.get(id), healths.get(i));
            assertSame(armor.get(id), armors.get(i));
        }
    }

    /**
     * A reader gives the trait of each position, the instance of the checked access, and follows the query across the
     * flushes: removed objects, removed traits and new objects.
     */
    @Test
    void testGet()
    {
        final long[] ids = populate();
        final Query query = world.createQuery(health, armor);
        final TraitReader<Health> healths = health.createReader(query);
        final TraitReader<Health> armors = armor.createReader(query);

        assertSame(query, healths.getQuery());
        assertReads(query, healths, armors, OBJECTS / 2);

        world.remove(ids[0]);
        armor.remove(ids[2]);
        armor.add(ids[1]).points = 100;
        final long created = world.create();
        health.add(created);
        armor.add(created);
        world.flush();

        assertReads(query, healths, armors, OBJECTS / 2);
        healths.get(0).points = 42;
        assertEquals(42, health.get(query.getId(0)).points);
    }

    /**
     * A reader is refused without a query, for a query of another world, for a type the query does not name and for a
     * type it excludes.
     */
    @Test
    void testCreationRefusals()
    {
        final Query query = world.createQuery(new TraitStorage<?>[]
        {
            health
        }, new TraitStorage<?>[]
        {
            armor
        });
        final World other = new World();
        final Query foreign = other.createQuery(other.register(new HealthType()));

        assertThrows(IllegalArgumentException.class, () -> health.createReader(null));
        assertThrows(IllegalArgumentException.class, () -> health.createReader(foreign));
        assertThrows(IllegalArgumentException.class, () -> shield.createReader(query));
        assertThrows(IllegalArgumentException.class, () -> armor.createReader(query));
        assertEquals(query, health.createReader(query).getQuery());
    }

    /**
     * A position outside the query is refused.
     */
    @Test
    void testPositionOutside()
    {
        populate();
        final Query query = world.createQuery(health);
        final TraitReader<Health> healths = health.createReader(query);

        assertThrows(IllegalArgumentException.class, () -> healths.get(-1));
        assertThrows(IllegalArgumentException.class, () -> healths.get(OBJECTS));
        assertSame(health.get(query.getId(OBJECTS - 1)), healths.get(OBJECTS - 1));
    }

    /**
     * During the flush that removes an object, the query and the storage stay consistent for a listener: at the
     * removal of the first trait the object is still listed and read, at the removal of the second the query no longer
     * lists it, so its position is refused.
     */
    @Test
    void testReadDuringFlush()
    {
        final long id = world.create();
        health.add(id).points = 7;
        armor.add(id);
        world.flush();
        final Query query = world.createQuery(health, armor);
        final TraitReader<Health> healths = health.createReader(query);
        final List<String> seen = new ArrayList<>();
        world.addTraitListener(new TraitListener()
        {
            @Override
            public void onTraitRemoved(long objectId, int traitTypeId)
            {
                if (query.getCount() > 0)
                {
                    seen.add(traitTypeId + " reads " + healths.get(0).points);
                }
                else
                {
                    assertThrows(IllegalArgumentException.class, () -> healths.get(0));
                    seen.add(traitTypeId + " not listed");
                }
            }
        });

        world.remove(id);
        world.flush();

        assertEquals(List.of("0 reads 7", "1 not listed"), seen);
    }
}
