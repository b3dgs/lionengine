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
package com.b3dgs.lionengine.showcase.hollow.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.inventory.Item;
import com.b3dgs.lionengine.showcase.hollow.Bag;
import com.b3dgs.lionengine.showcase.hollow.Loot;

/**
 * Tests of the trait of an item on the ground: the item, its age and whether the soldier left it there (REQ-DOC-001,
 * ADR-0183).
 */
final class LootTest
{
    /** Tolerance of the times, in seconds. */
    private static final double DELTA = 1.0e-9;

    /** The assets, which hold the catalog. */
    private final Assets assets = LevelTest.load();
    /** The loot. */
    private final Loot loot = new Loot();

    /**
     * Creates the test.
     */
    LootTest()
    {
        super();
    }

    /**
     * Releases the assets.
     */
    @AfterEach
    void release()
    {
        assets.release();
    }

    /**
     * An item laid keeps its place on the ground, ages with the steps, and is left or not as asked.
     */
    @Test
    void testLay()
    {
        final Item item = new Item(assets.getWares().getCatalog().getDefinition(Bag.GOLD), 5);
        assertNull(loot.getItem());

        loot.lay(item, true);
        loot.tick(0.25);
        loot.tick(0.25);

        assertSame(item, loot.getItem());
        assertTrue(loot.isLeft());
        assertEquals(0.5, loot.getAge(), DELTA);

        loot.setLeft(false);
        assertFalse(loot.isLeft());
        loot.lay(item, false);
        assertFalse(loot.isLeft());
        assertEquals(0.0, loot.getAge(), DELTA);
    }

    /**
     * The type of the trait creates an empty trait, and resets a used one.
     */
    @Test
    void testType()
    {
        final Loot created = Loot.TYPE.create();
        created.lay(new Item(assets.getWares().getCatalog().getDefinition(Bag.GOLD), 1), true);
        created.tick(1.0);

        Loot.TYPE.reset(created);

        assertNull(created.getItem());
        assertFalse(created.isLeft());
        assertEquals(0.0, created.getAge(), DELTA);
    }
}
