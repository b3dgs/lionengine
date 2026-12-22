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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.StateTrack;
import com.b3dgs.lionengine.showcase.hollow.Kind;
import com.b3dgs.lionengine.showcase.hollow.Mind;
import com.b3dgs.lionengine.showcase.hollow.MindMachine;
import com.b3dgs.lionengine.showcase.hollow.Monster;
import com.b3dgs.lionengine.showcase.hollow.MonsterSystem;
import com.b3dgs.lionengine.showcase.hollow.Realm;
import com.b3dgs.lionengine.showcase.hollow.Tuning;

/**
 * Tests of the trait of a monster: its mind on the state machine of the minds, asked before or after its track
 * started, the time its mind lasts, its blow dealt once, and the fall of what it drops (REQ-DOC-001, REQ-FSM-001,
 * ADR-0183, ADR-0265).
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
     * A new monster is a resting skeleton whose track has not started; a spawned one has its kind, rests for the time
     * given and has nothing in mind.
     */
    @Test
    void testSpawn()
    {
        assertEquals(Kind.SKELETON, monster.getKind());
        assertEquals(Mind.REST, monster.getMind());
        assertFalse(monster.getTrack().isStarted());

        monster.spawn(Kind.GOBLIN, 0.5);
        monster.aim(3.0, 4.0);
        monster.ask(Mind.WANDER);
        monster.setDuration(2.0);
        monster.spawn(Kind.BRUTE, 0.5);

        assertEquals(Kind.BRUTE, monster.getKind());
        assertEquals(Mind.REST, monster.getMind());
        assertEquals(Mind.REST, monster.getInitial());
        assertEquals(0.5, monster.getDuration(), DELTA);
        assertEquals(0.0, monster.getTargetX(), DELTA);
        assertEquals(0.0, monster.getTargetY(), DELTA);
    }

    /**
     * Before its track starts, a mind asked is the mind it starts in; its duration and its place are kept.
     */
    @Test
    void testAskBeforeStart()
    {
        monster.ask(Mind.CHASE);
        monster.setDuration(1.0);
        monster.aim(3.0, 4.0);

        assertEquals(Mind.CHASE, monster.getMind());
        assertEquals(Mind.CHASE, monster.getInitial());
        assertFalse(monster.getTrack().isStarted());
        assertEquals(1.0, monster.getDuration(), DELTA);
        assertEquals(3.0, monster.getTargetX(), DELTA);
        assertEquals(4.0, monster.getTargetY(), DELTA);
    }

    /**
     * Once its track started, a mind asked is a request of the minds, told at once by the mind of the monster and
     * entered at the next update; a death replaces a request not yet entered; a mind that does not follow the current
     * one is refused, nothing changed.
     */
    @Test
    void testAskStarted()
    {
        final Assets assets = LevelTest.load();
        try
        {
            final MonsterSystem system = new MonsterSystem(new Realm(assets.getLevel(), 1L));
            final StateTrack<Mind> track = monster.getTrack();
            MindMachine.MINDS.start(track, system, monster.getInitial());

            assertThrows(IllegalStateException.class, () -> monster.ask(Mind.STRIKE));
            assertNull(track.getRequest());
            monster.ask(Mind.CHASE);

            assertEquals(Mind.CHASE, monster.getMind());
            assertEquals(Mind.REST, track.getState());
            assertEquals(Mind.CHASE, track.getRequest());

            monster.die(false);

            assertEquals(Mind.DEAD, monster.getMind());
            assertEquals(Mind.DEAD, track.getRequest());
            assertEquals(Mind.REST, track.getState());
        }
        finally
        {
            assets.release();
        }
    }

    /**
     * The blow of a strike is dealt once: a blow that landed is taken once, a blow that missed cannot be dealt again,
     * and a new strike allows a new blow.
     */
    @Test
    void testBlow()
    {
        assertFalse(monster.takeBlow());

        monster.deal(true);
        monster.deal(true);
        assertTrue(monster.takeBlow());
        assertFalse(monster.takeBlow());

        monster.ready();
        monster.deal(false);
        monster.deal(true);
        assertFalse(monster.takeBlow());

        monster.ready();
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
     * The type of the trait creates a monster, and resets a used one to a resting skeleton whose track has not started.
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
        assertFalse(created.getTrack().isStarted());
        assertFalse(created.fall(1.0));
    }
}
