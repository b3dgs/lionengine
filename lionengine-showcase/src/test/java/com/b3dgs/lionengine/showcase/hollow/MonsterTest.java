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
package com.b3dgs.lionengine.showcase.hollow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Tests of the trait of a monster: its mind and its timer, its blow dealt once, and the fall of what it drops
 * (REQ-DOC-001, ADR-0183).
 */
final class MonsterTest
{
    /** Tolerance of the times, in seconds. */
    private static final double DELTA = 1.0e-9;

    /** The monster. */
    private final Monster monster = new Monster();

    /**
     * Creates the test.
     */
    MonsterTest()
    {
        super();
    }

    /**
     * A new monster is a resting skeleton; a spawned one has its kind, rests for the time given and has nothing in
     * mind.
     */
    @Test
    void testSpawn()
    {
        assertEquals(Kind.SKELETON, monster.getKind());
        assertEquals(Mind.REST, monster.getMind());

        monster.spawn(Kind.GOBLIN, 0.5);
        monster.aim(3.0, 4.0);
        monster.think(Mind.WANDER, 2.0);
        monster.spawn(Kind.BRUTE, 0.5);

        assertEquals(Kind.BRUTE, monster.getKind());
        assertEquals(Mind.REST, monster.getMind());
        assertEquals(0.5, monster.getTimer(), DELTA);
        assertEquals(0.0, monster.getTargetX(), DELTA);
        assertEquals(0.0, monster.getTargetY(), DELTA);
    }

    /**
     * The mind lasts for its time, which the steps use up and which goes negative once over.
     */
    @Test
    void testThink()
    {
        monster.think(Mind.CHASE, 1.0);
        monster.aim(3.0, 4.0);

        assertEquals(Mind.CHASE, monster.getMind());
        assertEquals(3.0, monster.getTargetX(), DELTA);
        assertEquals(4.0, monster.getTargetY(), DELTA);
        monster.tick(0.4);
        assertEquals(0.6, monster.getTimer(), DELTA);
        monster.tick(0.8);
        assertTrue(monster.getTimer() < 0.0);
    }

    /**
     * The blow of a strike is dealt once: a blow that landed is taken once, a blow that missed cannot be dealt again,
     * and a new mind allows a new blow.
     */
    @Test
    void testBlow()
    {
        assertFalse(monster.takeBlow());

        monster.deal(true);
        monster.deal(true);
        assertTrue(monster.takeBlow());
        assertFalse(monster.takeBlow());

        monster.think(Mind.STRIKE, 0.4);
        monster.deal(false);
        monster.deal(true);
        assertFalse(monster.takeBlow());

        monster.think(Mind.STRIKE, 0.4);
        monster.deal(true);
        assertTrue(monster.takeBlow());
    }

    /**
     * A monster slain with loot drops it after the delay, once; one slain without loot drops nothing; a blow not taken
     * yet is forgotten.
     */
    @Test
    void testDie()
    {
        monster.deal(true);
        monster.die(true);

        assertEquals(Mind.DEAD, monster.getMind());
        assertFalse(monster.takeBlow());
        assertFalse(monster.fall(Tuning.DROP_DELAY - 0.05));
        assertTrue(monster.fall(0.1));
        assertFalse(monster.fall(1.0));

        monster.spawn(Kind.SKELETON, 0.0);
        monster.die(false);
        assertFalse(monster.fall(1.0));
        assertFalse(monster.fall(1.0));
    }

    /**
     * The type of the trait creates a monster, and resets a used one to a resting skeleton.
     */
    @Test
    void testType()
    {
        final Monster created = Monster.TYPE.create();
        created.spawn(Kind.GOBLIN, 1.0);
        created.die(true);

        Monster.TYPE.reset(created);

        assertEquals(Kind.SKELETON, created.getKind());
        assertEquals(Mind.REST, created.getMind());
        assertFalse(created.fall(1.0));
    }
}
