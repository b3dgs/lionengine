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
package com.b3dgs.lionengine.composition;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.camera.CameraFollow;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Tests {@link WorldFollowLookup}: a live object with a position is found, and an absent object, a pending one, a
 * removed one, a stale ID, an unknown key and an object without {@link Transformable} are reported absent without
 * writing and without exception, with no allocation (REQ-CAM-004, REQ-RT-006, ADR-0092, ADR-0150).
 */
final class WorldFollowLookupTest
{
    /** Marker written into the position array to detect a write. */
    private static final double UNTOUCHED = -7.0;
    /** Calls of a round of the allocation test. */
    private static final int CALLS = 10_000;
    /** Tolerance of the allocation test, in bytes. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /** The world. */
    private World world;
    /** The positions. */
    private TraitStorage<Transformable> transformables;
    /** The tested adapter. */
    private WorldFollowLookup lookup;
    /** The array receiving the position. */
    private final double[] position = new double[2];

    /**
     * Creates the test.
     */
    WorldFollowLookupTest()
    {
        super();
    }

    /**
     * Prepares an empty world and a cleared array.
     */
    @BeforeEach
    void setUp()
    {
        world = new World();
        transformables = world.register(Transformable.TYPE);
        lookup = new WorldFollowLookup(world, transformables);
        position[0] = UNTOUCHED;
        position[1] = UNTOUCHED;
    }

    /**
     * Creates a flushed object with a position.
     *
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @return The ID.
     */
    private long create(double x, double y)
    {
        final long id = world.create();
        transformables.add(id).setPosition(x, y);
        world.flush();
        return id;
    }

    /**
     * Asserts that nothing was written.
     */
    private void assertUntouched()
    {
        assertEquals(UNTOUCHED, position[0]);
        assertEquals(UNTOUCHED, position[1]);
    }

    /**
     * A live object with a position is found, its center written at index 0 and 1, and it follows its moves.
     */
    @Test
    void testLive()
    {
        final long id = create(3.5, -1.25);

        assertTrue(lookup.locate(id, position));
        assertEquals(3.5, position[0]);
        assertEquals(-1.25, position[1]);

        transformables.get(id).setPosition(4.0, 2.0);

        assertTrue(lookup.locate(id, position));
        assertEquals(4.0, position[0]);
        assertEquals(2.0, position[1]);
    }

    /**
     * A removed object is absent from the flush of its removal, and nothing is written.
     */
    @Test
    void testRemoved()
    {
        final long id = create(1.0, 2.0);

        world.remove(id);
        world.flush();

        assertFalse(lookup.locate(id, position));
        assertUntouched();
    }

    /**
     * An ID of a removed object stays absent when a later object takes its place, and the new object is found.
     */
    @Test
    void testStale()
    {
        final long old = create(1.0, 2.0);
        world.remove(old);
        world.flush();
        final long fresh = create(5.0, 6.0);

        assertNotEquals(old, fresh);
        assertFalse(lookup.locate(old, position));
        assertUntouched();
        assertTrue(lookup.locate(fresh, position));
        assertEquals(5.0, position[0]);
        assertEquals(6.0, position[1]);
    }

    /**
     * ID {@code 0}, a key never created and a pending object are absent, before and after the flush.
     */
    @Test
    void testUnknown()
    {
        final long pending = world.create();

        assertFalse(lookup.locate(CameraFollow.NO_TARGET, position));
        assertFalse(lookup.locate(123_456_789L, position));
        assertFalse(lookup.locate(Long.MAX_VALUE, position));
        assertFalse(lookup.locate(-1L, position));
        assertFalse(lookup.locate(pending, position));

        world.flush();

        assertFalse(lookup.locate(pending, position));
        assertUntouched();
    }

    /**
     * A live object without {@link Transformable} is absent, so the camera stops following it.
     */
    @Test
    void testWithoutTransformable()
    {
        final long id = world.create();
        world.flush();

        assertTrue(world.isAlive(id));
        assertFalse(lookup.locate(id, position));
        assertUntouched();
    }

    /**
     * The lookup allocates nothing, for a live object and for an absent one.
     */
    @Test
    void testNoAllocation()
    {
        final long live = create(1.0, 2.0);
        final long gone = create(3.0, 4.0);
        world.remove(gone);
        world.flush();
        final boolean[] found = new boolean[2];

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < CALLS; i++)
            {
                found[0] = lookup.locate(live, position);
                found[1] = lookup.locate(gone, position);
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(found[0]);
        assertFalse(found[1]);
    }
}
