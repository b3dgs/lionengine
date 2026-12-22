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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests of the storages a world gives by trait type, of the capacity of one type, of the systems that carry their slot
 * and of the messages that name the traits (REQ-ECS-003, REQ-ECS-008, ADR-0463).
 */
final class WorldStorageTest
{
    /** The step, in seconds. */
    private static final double STEP = 0.02;
    /** The slot of the tested system. */
    private static final int SLOT = 3000;
    /** More types than the initial room. */
    private static final int MANY = 20;

    /**
     * A system that carries its slot and records its runs.
     *
     * @param runs The slots run, filled.
     * @param slot The slot.
     */
    private record Recorder(List<Integer> runs, int slot) implements SlottedSystem
    {
        @Override
        public int getSlot()
        {
            return slot;
        }

        @Override
        public void update(double stepSeconds)
        {
            runs.add(Integer.valueOf(slot));
        }
    }

    /**
     * The storage of each registered type is the one its registration returned, beyond the initial room too.
     */
    @Test
    void testGetStorage()
    {
        final World world = new World();
        final List<HealthType> types = new ArrayList<>();
        final List<TraitStorage<Health>> storages = new ArrayList<>();
        for (int i = 0; i < MANY; i++)
        {
            types.add(new HealthType());
            storages.add(world.register(types.get(i), 1));
        }
        for (int i = 0; i < MANY; i++)
        {
            assertSame(storages.get(i), world.getStorage(types.get(i)));
            assertTrue(world.isRegistered(types.get(i)));
        }
    }

    /**
     * A type not registered is refused with the name of its trait, a type that creates no instance with its own name.
     */
    @Test
    void testNotRegistered()
    {
        final World world = new World();
        final HealthType type = new HealthType();
        final TraitType<Health> broken = new TraitType<>()
        {
            @Override
            public Health create()
            {
                return null;
            }

            @Override
            public void reset(Health trait)
            {
                trait.points = 0;
            }
        };

        final Exception missing = assertThrows(IllegalStateException.class, () -> world.getStorage(type));
        final Exception unnamed = assertThrows(IllegalStateException.class, () -> world.getStorage(broken));

        assertEquals("Trait type not registered in the world: Health", missing.getMessage());
        assertTrue(unnamed.getMessage().contains(WorldStorageTest.class.getName()));
        assertFalse(world.isRegistered(type));
        assertThrows(IllegalArgumentException.class, () -> world.getStorage(null));
        assertThrows(IllegalArgumentException.class, () -> world.isRegistered(null));
    }

    /**
     * The errors about a trait name its class beside its number.
     */
    @Test
    void testMessages()
    {
        final World world = new World();
        final HealthType type = new HealthType();
        final TraitStorage<Health> healths = world.register(type);
        final TraitStorage<Health> others = world.register(new HealthType());
        final TraitStorage<?>[] both = new TraitStorage<?>[]
        {
            healths
        };
        final Query query = world.createQuery(others);
        final long id = world.create();
        world.flush();

        assertEquals("Object has no trait Health (type 0): " + id,
                     assertThrows(IllegalStateException.class, () -> healths.get(id)).getMessage());
        assertEquals("Query does not include the trait Health (type 0)",
                     assertThrows(IllegalArgumentException.class, () -> healths.createReader(query)).getMessage());
        assertEquals("Query trait both included and excluded: Health (type 0)",
                     assertThrows(IllegalArgumentException.class, () -> world.createQuery(both, both)).getMessage());
        assertEquals("Trait type already registered: Health (type 0)",
                     assertThrows(IllegalArgumentException.class, () -> world.register(type)).getMessage());
    }

    /**
     * A type registered with a capacity gets that many instances.
     */
    @Test
    void testRegisterCapacity()
    {
        final World world = new World();
        final HealthType type = new HealthType();

        final TraitStorage<Health> storage = world.register(type, 1);

        assertEquals(1, storage.getCapacity());
        assertEquals(1, type.getCreated());
        assertEquals(1, world.getTraitTypeCount());
    }

    /**
     * A capacity outside its range is refused and registers nothing.
     *
     * @param capacity The capacity.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        -1, 0, WorldConfig.MAX_TRAIT_CAPACITY + 1
    })
    void testRegisterCapacityInvalid(int capacity)
    {
        final World world = new World();
        final HealthType type = new HealthType();

        assertThrows(IllegalArgumentException.class, () -> world.register(type, capacity));
        assertFalse(world.isRegistered(type));
    }

    /**
     * A system that carries its slot runs at it, among the systems given one; the two-argument form still chooses
     * another.
     */
    @Test
    void testSlottedSystem()
    {
        final World world = new World();
        final List<Integer> runs = new ArrayList<>();
        final Recorder late = new Recorder(runs, SLOT);
        final Recorder moved = new Recorder(runs, SLOT + 1);
        world.addSystem(late);
        world.addSystem(step -> runs.add(Integer.valueOf(0)), SLOT - 1);
        world.addSystem(moved, -1);

        world.update(STEP);

        assertEquals(List.of(Integer.valueOf(SLOT + 1), Integer.valueOf(0), Integer.valueOf(SLOT)), runs);
        assertThrows(IllegalArgumentException.class, () -> world.addSystem(late));
        assertThrows(IllegalArgumentException.class, () -> world.addSystem(null));
    }
}
