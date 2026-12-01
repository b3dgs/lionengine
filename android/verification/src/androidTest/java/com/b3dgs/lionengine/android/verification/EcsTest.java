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
package com.b3dgs.lionengine.android.verification;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.ecs.GameSystem;
import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.ecs.ObjectListener;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.ecs.TraitListener;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.TraitType;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.ecs.WorldConfig;

/**
 * Runs {@code ecs} on Android API 21 (ADR-0044): object creation and removal by ID, pending and stale IDs, the flush
 * and the capacity growth; trait registration, deferred trait addition, replacement and removal, pooling and the trait
 * capacity growth; queries with include and exclude sets, their update at the flush, changes requested inside an
 * iteration and the sorted ID copy; listeners of the flush events and systems in slot order with the enabled flag and
 * one flush per update; the world's random source with its seed, its reference outputs and its reseeding; objects
 * created from a {@code lionengine.object} definition file through a trait factory registry, and its refusals.
 * Expected values are the ones of the JVM tests of {@code lionengine-ecs} (WorldTest, WorldFlushOrderTest,
 * TraitStorageTest, QueryTest, WorldEventTest, WorldSystemTest, WorldRandomTest, ObjectDefinitionTest).
 */
@RunWith(AndroidJUnit4.class)
public final class EcsTest
{
    /** A trait type of the test, a one-element {@code int} array as data. */
    private static final TraitType<int[]> COUNTER = new TraitType<>()
    {
        @Override
        public int[] create()
        {
            return new int[1];
        }

        @Override
        public void reset(int[] trait)
        {
            trait[0] = 0;
        }
    };
    /** Increment of the SplitMix64 state, the constant of the algorithm (package-private in RandomSource). */
    private static final long GOLDEN_GAMMA = 0x9E37_79B9_7F4A_7C15L;
    /** The seed whose expansion is the xoshiro256** reference state of RandomSourceTest. */
    private static final long REFERENCE_SEED = 0x1a2b3c4d5e6f7531L + 24 * GOLDEN_GAMMA;
    /** First xoshiro256** reference outputs of RandomSourceTest. */
    private static final long[] REFERENCE_OUTPUTS = {
            0x462c422df780c48eL, 0xa82f1f6031c183e6L, 0x8a113820e8d2ca8dL, 0x1ac7023a26534958L,
    };

    /**
     * Creates the test.
     */
    public EcsTest()
    {
        super();
    }

    /**
     * A created object is pending until the flush; a removed one is stale after the flush; a reused index has a new
     * generation.
     */
    @Test
    public void testLifecycle()
    {
        final World world = new World(new WorldConfig(1, WorldConfig.DEFAULT_TRAIT_CAPACITY));
        final long id = world.create();

        assertFalse(world.isAlive(id));
        world.flush();
        assertTrue(world.isAlive(id));

        world.remove(id);
        assertTrue(world.isAlive(id));
        world.flush();
        assertFalse(world.isAlive(id));
        assertThrows(IllegalArgumentException.class, () -> world.remove(id));

        final long reused = world.create();
        world.flush();
        assertTrue(world.isAlive(reused));
        assertTrue(reused > id);
        assertEquals(1, world.getObjectCount());
        assertFalse(world.isAlive(World.NO_OBJECT));
    }

    /**
     * Creating more objects than the capacity doubles the table at the flush.
     */
    @Test
    public void testGrowth()
    {
        final World world = new World(new WorldConfig(2, WorldConfig.DEFAULT_TRAIT_CAPACITY));
        for (int i = 0; i < 5; i++)
        {
            world.create();
        }
        assertEquals(2, world.getObjectCapacity());
        world.flush();
        assertEquals(8, world.getObjectCapacity());
        assertEquals(5, world.getObjectCount());
    }

    /**
     * A trait is registered once, added at the flush, replaced by a second addition, removed at the flush and reset into
     * the pool; accessors refuse a pending object; removing the object removes its traits.
     */
    @Test
    public void testTraits()
    {
        final World world = new World(new WorldConfig(2, 1));
        final TraitStorage<int[]> counters = world.register(COUNTER);
        assertEquals(0, counters.getTypeId());
        assertThrows(IllegalArgumentException.class, () -> world.register(COUNTER));

        final long id = world.create();
        final int[] first = counters.add(id);
        first[0] = 5;
        assertThrows(IllegalStateException.class, () -> counters.has(id));
        world.flush();
        assertSame(first, counters.get(id));
        assertEquals(5, counters.get(id)[0]);

        final int[] second = counters.add(id);
        second[0] = 7;
        world.flush();
        assertSame(second, counters.get(id));
        assertEquals(0, first[0]);

        counters.remove(id);
        world.flush();
        assertFalse(counters.has(id));
        assertSame(second, counters.add(id));
        world.flush();

        world.remove(id);
        world.flush();
        assertEquals(0, counters.getCount());
        assertThrows(IllegalArgumentException.class, () -> counters.has(id));
    }

    /**
     * Adding more traits than the trait capacity doubles it at the flush.
     */
    @Test
    public void testTraitGrowth()
    {
        final World world = new World(new WorldConfig(8, 1));
        final TraitStorage<int[]> counters = world.register(COUNTER);
        for (int i = 0; i < 3; i++)
        {
            counters.add(world.create())[0] = i;
        }
        assertEquals(1, counters.getCapacity());
        world.flush();
        assertEquals(4, counters.getCapacity());
        assertEquals(3, counters.getCount());
    }

    /**
     * A query lists the objects with the included trait and without the excluded one, follows the flush, stays valid
     * while removals are requested inside its iteration, and copies its IDs in ascending order.
     */
    @Test
    public void testQueries()
    {
        final World world = new World(new WorldConfig(4, 4));
        final TraitStorage<int[]> counters = world.register(COUNTER);
        final TraitStorage<int[]> frozen = world.register(new TraitType<int[]>()
        {
            @Override
            public int[] create()
            {
                return new int[1];
            }

            @Override
            public void reset(int[] trait)
            {
                trait[0] = 0;
            }
        });
        final long[] ids = new long[5];
        for (int i = 0; i < ids.length; i++)
        {
            ids[i] = world.create();
            counters.add(ids[i]);
        }
        frozen.add(ids[1]);
        world.flush();
        final Query active = world.createQuery(new TraitStorage<?>[] {counters}, new TraitStorage<?>[] {frozen});
        final Query all = world.createQuery(counters);
        final long[] sorted = new long[ids.length];

        assertEquals(4, active.copySortedIds(sorted));
        assertArrayEquals(new long[] {ids[0], ids[2], ids[3], ids[4]}, Arrays.copyOf(sorted, 4));

        for (int i = 0; i < all.getCount(); i++)
        {
            world.remove(all.getId(i));
        }
        frozen.remove(ids[1]);
        assertEquals(5, all.getCount());
        world.flush();
        assertEquals(0, all.getCount());
        assertEquals(0, active.getCount());
        assertThrows(IllegalArgumentException.class, () -> all.copySortedIds(null));
    }

    /**
     * The flush fires its events in order: creation, additions, a replacement as removed then added, an object removal
     * as trait removals by ascending type ID then destruction; a listener must not change the world.
     */
    @Test
    public void testEvents()
    {
        final World world = new World();
        final TraitStorage<int[]> first = world.register(COUNTER);
        final TraitStorage<int[]> second = world.register(new TraitType<int[]>()
        {
            @Override
            public int[] create()
            {
                return new int[1];
            }

            @Override
            public void reset(int[] trait)
            {
                trait[0] = 0;
            }
        });
        final List<String> events = new ArrayList<>();
        world.addObjectListener(new ObjectListener()
        {
            @Override
            public void onCreated(long objectId)
            {
                events.add("created");
            }

            @Override
            public void onDestroyed(long objectId)
            {
                events.add("destroyed");
            }
        });
        world.addTraitListener(new TraitListener()
        {
            @Override
            public void onTraitAdded(long objectId, int traitTypeId)
            {
                events.add("added " + traitTypeId);
            }

            @Override
            public void onTraitRemoved(long objectId, int traitTypeId)
            {
                events.add("removed " + traitTypeId);
                assertThrows(IllegalStateException.class, world::create);
            }
        });
        final long id = world.create();
        second.add(id);
        first.add(id);
        world.flush();
        first.add(id);
        world.flush();
        world.remove(id);
        world.flush();

        assertEquals(Arrays.asList("created",
                                   "added 1",
                                   "added 0",
                                   "removed 0",
                                   "added 0",
                                   "removed 0",
                                   "removed 1",
                                   "destroyed"),
                     events);
    }

    /**
     * Systems run by slot, ties by registration order; the enabled flag applies at the next step; one flush ends each
     * update; an invalid step is refused.
     */
    @Test
    public void testSystems()
    {
        final World world = new World();
        final List<String> runs = new ArrayList<>();
        final GameSystem late = step -> runs.add("late " + world.getObjectCount());
        world.addSystem(late, 4500);
        world.addSystem(step -> runs.add("tie"), 1000);
        world.addSystem(step ->
        {
            runs.add("early");
            world.create();
            world.setSystemEnabled(late, false);
        }, 1000);
        world.update(1.0 / 60.0);
        world.update(1.0 / 60.0);

        assertEquals(Arrays.asList("tie", "early", "late 0", "tie", "early"), runs);
        assertEquals(2, world.getObjectCount());
        assertFalse(world.isSystemEnabled(late));
        assertThrows(IllegalArgumentException.class, () -> world.update(Double.NaN));
        assertEquals(3, world.getSystemCount());
    }

    /**
     * The world's random source starts at the configured seed, gives the reference outputs, is owned by one world,
     * reseeds between two updates and refuses to reseed during one; the default seed is {@code 0x4C494F4E}.
     */
    @Test
    public void testRandomSource()
    {
        final World world = new World(new WorldConfig(4, 4, REFERENCE_SEED));
        final RandomSource random = world.getRandomSource();
        for (final long expected : REFERENCE_OUTPUTS)
        {
            assertEquals(expected, random.nextLong());
        }
        assertEquals(0x4C49_4F4EL, WorldConfig.DEFAULT.randomSeed());
        assertEquals(new RandomSource(0x4C49_4F4EL).nextLong(), new World().getRandomSource().nextLong());
        assertNotSame(random, new World(new WorldConfig(4, 4, REFERENCE_SEED)).getRandomSource());

        final long[] drawn = new long[1];
        world.addSystem(step -> drawn[0] = random.nextLong(), 0);
        world.reseed(REFERENCE_SEED);
        world.update(1.0 / 60.0);
        assertEquals(REFERENCE_OUTPUTS[0], drawn[0]);
        assertSame(random, world.getRandomSource());

        final World refusing = new World();
        refusing.addSystem(step -> refusing.reseed(1L), 0);
        assertThrows(IllegalStateException.class, () -> refusing.update(1.0 / 60.0));
    }

    /**
     * An object definition file read through the strict JSON reader creates pending objects whose traits are
     * initialized at the flush; an unknown id, a parameter not read and a newer version are refused.
     */
    @Test
    public void testObjectDefinition()
    {
        final World world = new World();
        final TraitStorage<int[]> counters = world.register(COUNTER);
        final TraitFactoryRegistry registry = new TraitFactoryRegistry(world);
        registry.register("test:counter", counters, parameters ->
        {
            final int value = parameters.getInt("value", 1);
            return trait -> trait[0] = value;
        });
        final JsonReader reader = new JsonReader();
        final String file = "{\"format\": \"lionengine.object\", \"version\": 1, \"traits\": {\"test:counter\": "
                            + "{\"value\": 7}}}";
        final ObjectDefinition definition = ObjectDefinition.read(reader.read(file, "counter.json"), registry);

        final long id = definition.create();
        assertFalse(world.isAlive(id));
        world.flush();
        assertEquals(7, counters.get(id)[0]);
        assertEquals(1, definition.getTraitCount());

        final JsonValue unknown = reader.read(file.replace("test:counter", "test:unknown"), "unknown.json");
        final JsonValue unread = reader.read(file.replace("\"value\"", "\"valeu\""), "unread.json");
        final JsonValue newer = reader.read(file.replace("\"version\": 1", "\"version\": 2"), "newer.json");
        assertEquals("test:unknown",
                     assertThrows(DefinitionException.class, () -> ObjectDefinition.read(unknown, registry)).getId());
        assertEquals("valeu",
                     assertThrows(DefinitionException.class,
                                  () -> ObjectDefinition.read(unread, registry)).getParameter());
        assertEquals("version",
                     assertThrows(DefinitionException.class,
                                  () -> ObjectDefinition.read(newer, registry)).getParameter());
    }
}
