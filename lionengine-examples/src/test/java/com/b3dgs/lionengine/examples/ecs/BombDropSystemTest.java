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

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;

/**
 * Tests {@link BombDropSystem}: each bomb appears where the system placed it, with the other values of its file
 * (REQ-ECS-008, REQ-RT-007, ADR-0463).
 */
final class BombDropSystemTest
{
    /** Bombs dropped. */
    private static final int BOMBS = 3;

    /**
     * Creates the test.
     */
    BombDropSystemTest()
    {
        super();
    }

    /**
     * One bomb is dropped per step until the last one: its spot is the one of the drop, its vertical position and its
     * fuse those of the file.
     */
    @Test
    void testDrop()
    {
        final World world = new World();
        final TraitStorage<Fuse> fuses = world.register(TraitExample.FUSE);
        final TraitStorage<Spot> spots = world.register(ObjectDefinitionExample.SPOT);
        final String file = ObjectDefinitionExample.BOMB.replace("\"x\": 2.5", "\"x\": 2.5, \"y\": 4.0");
        final ObjectDefinition bomb = ObjectDefinitionExample.read(ObjectDefinitionExample.createRegistry(world,
                                                                                                          fuses,
                                                                                                          spots),
                                                                   file);
        final Query bombs = world.createQuery(spots, fuses);
        world.addSystem(new BombDropSystem(bomb, spots, BOMBS), 500);

        world.update(1.0);
        assertEquals(1, bombs.getCount());
        for (int i = 0; i < BOMBS; i++)
        {
            world.update(1.0);
        }

        final long[] ids = new long[BOMBS];
        assertEquals(BOMBS, bombs.copySortedIds(ids));
        for (int i = 0; i < BOMBS; i++)
        {
            assertEquals(i * BombDropSystem.SPACING, spots.get(ids[i]).getX());
            assertEquals(4.0, spots.get(ids[i]).getY());
            assertEquals(3, fuses.get(ids[i]).getStepsLeft());
        }
    }
}
