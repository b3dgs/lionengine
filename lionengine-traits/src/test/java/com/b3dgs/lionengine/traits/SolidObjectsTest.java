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
package com.b3dgs.lionengine.traits;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.Box;

/**
 * Tests of {@link SolidObjects}: solid, platform and pushable objects and bodies created in any order are read in
 * ascending ID, each with its own values, as the scene grows and shrinks (REQ-STD-016, REQ-STD-017, ADR-0476).
 */
final class SolidObjectsTest
{
    /** Objects created at once. */
    private static final int BATCH = 40;
    /** Kinds of objects: solid, platform, pushable, body, none. */
    private static final int KIND_COUNT = 5;
    /** The kind of a solid object. */
    private static final int SOLID = 0;
    /** The kind of a platform object. */
    private static final int PLATFORM = 1;
    /** The kind of a pushable object. */
    private static final int PUSHABLE = 2;
    /** The kind of a body. */
    private static final int BODY = 3;

    /** The world. */
    private final World world = new World();
    /** The transformables. */
    private final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
    /** The movables. */
    private final TraitStorage<Movable> movables = world.register(Movable.TYPE);
    /** The collidables. */
    private final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
    /** The colliding objects. */
    private final Query colliding = world.createQuery(new TraitStorage<?>[]
    {
        transformables, collidables
    }, new TraitStorage<?>[0]);
    /** The objects of the push-out. */
    private final Query pushed = world.createQuery(new TraitStorage<?>[]
    {
        transformables, collidables, movables
    }, new TraitStorage<?>[0]);
    /** The random source. */
    private final RandomSource random = new RandomSource(1L);
    /** The objects tested. */
    private final SolidObjects objects = new SolidObjects();
    /** The IDs expected, in creation order, so ascending. */
    private final List<Long> ids = new ArrayList<>();
    /** The kinds expected. */
    private final List<Integer> kinds = new ArrayList<>();
    /** The IDs of the bodies, given in descending order. */
    private final List<Long> bodies = new ArrayList<>();

    /**
     * The bodies: each one is a still square of one meter whose center is its ID on X, without outline for an even
     * index.
     */
    private final class FakeBodies implements SolidBodies
    {
        @Override
        public int getSolidCount()
        {
            return bodies.size();
        }

        @Override
        public long getSolidId(int index)
        {
            return bodies.get(index).longValue();
        }

        @Override
        public int getSolidLayer(int index)
        {
            return index + 1;
        }

        @Override
        public int getSolidMask(int index)
        {
            return Collidable.ALL_LAYERS;
        }

        @Override
        public void getSolidBoxes(int index, Box previous, Box end)
        {
            previous.set((double) getSolidId(index), 0.0, 1.0, 1.0);
            end.set((double) getSolidId(index), 1.0, 1.0, 1.0);
        }

        @Override
        public int getSolidOutline(int index, double[] previous, double[] end)
        {
            return index % 2 == 0 ? 0 : 3;
        }

        @Override
        public boolean push(int index, long mover, double velocityX, double pointX, double pointY)
        {
            return false;
        }
    }

    /**
     * Creates objects of random kinds, each at its ID on X, moved by its ID on Y during the step.
     */
    private void create()
    {
        for (int i = 0; i < BATCH; i++)
        {
            final long id = world.create();
            final int kind = random.nextInt(KIND_COUNT);
            if (kind == BODY)
            {
                bodies.addFirst(Long.valueOf(id));
            }
            else
            {
                final Transformable transformable = transformables.add(id);
                transformable.place((double) id, 0.0);
                transformable.setPosition((double) id, 1.0 + kind);
                movables.add(id);
                final Collidable collidable = collidables.add(id);
                collidable.setSize(1.0, 1.0);
                collidable.setRole(role(kind));
                collidable.setLayer(kind + 1);
            }
            if (kind <= BODY)
            {
                ids.add(Long.valueOf(id));
                kinds.add(Integer.valueOf(kind));
            }
        }
        world.flush();
    }

    /**
     * Returns the role of a kind.
     *
     * @param kind The kind.
     * @return The role.
     */
    private static CollisionRole role(int kind)
    {
        return switch (kind)
        {
            case SOLID -> CollisionRole.SOLID;
            case PLATFORM -> CollisionRole.PLATFORM;
            case PUSHABLE -> CollisionRole.PUSHABLE;
            default -> CollisionRole.NONE;
        };
    }

    /**
     * Collects the objects.
     *
     * @return {@code true} if there is at least one.
     */
    private boolean collect()
    {
        return objects.collect(colliding,
                               transformables.createReader(colliding),
                               collidables.createReader(colliding),
                               pushed,
                               transformables.createReader(pushed),
                               collidables.createReader(pushed),
                               new FakeBodies());
    }

    /**
     * Checks every entry against the objects created.
     */
    private void assertEntries()
    {
        assertTrue(collect());
        assertEquals(ids.size(), objects.getCount());
        for (int entry = 0; entry < ids.size(); entry++)
        {
            final long id = ids.get(entry).longValue();
            final int kind = kinds.get(entry).intValue();
            assertEquals(id, objects.getId(entry));
            assertEquals(kind == PLATFORM, objects.isPlatform(entry));
            assertEquals(kind == PUSHABLE, objects.isPushable(entry));
            assertEquals((double) id, objects.getPrevious(entry).getX());
            assertEquals(kind == BODY ? 1.0 : 1.0 + kind, objects.getDisplacementY(entry));
            assertEquals(objects.getDisplacementY(entry), objects.getEnd(entry).getY());
            if (kind == PUSHABLE)
            {
                assertEquals(id, pushed.getId(objects.getPosition(entry)));
            }
            else
            {
                assertEquals(SolidObjects.NONE, objects.getPosition(entry));
            }
            final int body = objects.getBodyIndex(entry);
            assertEquals(kind == BODY ? bodies.indexOf(Long.valueOf(id)) : SolidObjects.NONE, body);
            assertEquals(kind == BODY && body % 2 == 1, objects.hasOutline(entry));
        }
    }

    /**
     * Without an object, nothing is collected.
     */
    @Test
    void testEmpty()
    {
        assertFalse(collect());
        assertEquals(0, objects.getCount());
    }

    /**
     * Kinds mixed in creation order are read in ascending ID, again with more objects, then with fewer.
     */
    @Test
    void testMixedKinds()
    {
        create();
        assertEntries();

        create();
        assertEntries();

        for (int i = ids.size() - 1; i >= 0; i -= 2)
        {
            final Long id = ids.remove(i);
            kinds.remove(i);
            bodies.remove(id);
            world.remove(id.longValue());
        }
        world.flush();
        assertEntries();
    }
}
