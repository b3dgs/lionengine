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

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.StateTrack;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.showcase.hollow.Events;
import com.b3dgs.lionengine.showcase.hollow.Kind;
import com.b3dgs.lionengine.showcase.hollow.Mind;
import com.b3dgs.lionengine.showcase.hollow.MindMachine;
import com.b3dgs.lionengine.showcase.hollow.Monster;
import com.b3dgs.lionengine.showcase.hollow.Phase;
import com.b3dgs.lionengine.showcase.hollow.Stage;
import com.b3dgs.lionengine.showcase.hollow.Tuning;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Test {@link MindMachine}: the minds of one monster on the real level, the order in which it takes them and how
 * long each lasts, from the rest to the hunt and back, and its death, asked from outside and entered at the next
 * update (REQ-FSM-001, ADR-0230, ADR-0265).
 */
final class MindMachineTest
{
    /** One update step at 60 steps per second, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Steps per second. */
    private static final int SECOND = 60;
    /** Steps after which a mind that does not end fails the test. */
    private static final int LIMIT = SECOND * 20;
    /** Seed of the hunts. */
    private static final long SEED = 9L;
    /** Monsters to slay, more than a test slays. */
    private static final int FOES = 20;

    /** The assets, which hold the level and the catalog. */
    private final Assets assets = LevelTest.load();
    /** The stage. */
    private Stage stage;
    /** The monster followed. */
    private long monster;
    /** Steps spent in the last mind left. */
    private int spent;
    /** Events seen since the last reset, a combination of the event flags. */
    private int seen;

    /**
     * Creates the test.
     */
    MindMachineTest()
    {
        super();
    }

    /**
     * Starts a hunt, removes the monsters of the level and ends the ready pause: the soldier stands alone.
     */
    @BeforeEach
    void start()
    {
        stage = new Stage(assets.getLevel(), assets.getWares().getCatalog(), SEED);
        stage.start(FOES);
        stage.update(STEP);
        final Query query = stage.getRealm().getMonsterQuery();
        for (int i = 0; i < query.getCount(); i++)
        {
            stage.getRealm().remove(query.getId(i));
        }
        stage.update(STEP);
        for (int i = 0; i < SECOND * 2 && stage.getPhase() == Phase.READY; i++)
        {
            stage.update(STEP);
        }
        assertEquals(Phase.HUNTING, stage.getPhase());
        stage.takeEvents();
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
     * Adds the monster followed, at a distance to the left of the soldier, and plays until its track started: the
     * minds start it at their first update of the monster, and update it in the same step.
     *
     * @param distance The distance to the soldier, in meters.
     * @param rest The time it rests first, in seconds.
     */
    private void add(double distance, double rest)
    {
        final Transformable soldier = stage.getRealm().getPosition(stage.getRealm().getSoldier());
        final Query query = stage.getRealm().getMonsterQuery();
        stage.getRealm().addMonster(Kind.GOBLIN, soldier.getX() - distance, soldier.getY(), rest);
        stage.update(STEP);
        monster = query.getId(query.getCount() - 1);
        while (!track().isStarted())
        {
            stage.update(STEP);
        }
    }

    /**
     * Returns the trait of the monster followed.
     *
     * @return The trait.
     */
    private Monster monster()
    {
        return stage.getRealm().getMonster(monster);
    }

    /**
     * Returns the track of the monster followed.
     *
     * @return The track.
     */
    private StateTrack<Mind> track()
    {
        return monster().getTrack();
    }

    /**
     * Plays until the monster leaves its current mind, and counts the steps spent in it.
     *
     * @return The mind entered.
     */
    private Mind next()
    {
        final Mind current = track().getState();
        spent = 0;
        while (track().getState() == current && spent < LIMIT)
        {
            stage.update(STEP);
            seen |= stage.takeEvents();
            spent++;
        }
        assertEquals(current, track().getPrevious());
        return track().getState();
    }

    /**
     * A monster within sight of the soldier stops resting and gives chase, strikes once at it for the time of its
     * strike, its blow landing once, recovers for its recover time, then chases and strikes again.
     */
    @Test
    void testHuntSequence()
    {
        add(Tuning.SIGHT / 2.0, 10.0);
        assertEquals(Mind.CHASE, track().getState());
        assertEquals(Mind.REST, track().getPrevious());

        assertEquals(Mind.STRIKE, next());
        seen = 0;
        assertEquals(Mind.RECOVER, next());
        assertEquals(Kind.GOBLIN.getStrikeTime(), spent * STEP, STEP);
        assertEquals(Events.HURT, seen & Events.HURT);
        assertFalse(monster().takeBlow());

        assertEquals(Mind.CHASE, next());
        assertEquals(Kind.GOBLIN.getRecover(), spent * STEP, STEP);
        assertEquals(Mind.STRIKE, next());
    }

    /**
     * A monster far from the soldier rests for the time given, wanders to a place nearby, then rests again for a time
     * between the shortest and the longest rest.
     */
    @Test
    void testIdleSequence()
    {
        add(Tuning.SIGHT * 4.0, 1.0);
        assertEquals(Mind.REST, track().getState());

        assertEquals(Mind.WANDER, next());
        assertEquals(1.0, spent * STEP, STEP * 2.0);
        assertEquals(Mind.REST, next());
        assertTrue(spent * STEP <= Tuning.WANDER_TIME + STEP, "Wandered " + spent * STEP);
        assertTrue(monster().getDuration() >= Tuning.REST_MIN);
        assertTrue(monster().getDuration() <= Tuning.REST_MAX);
    }

    /**
     * A death asked is told at once by the mind of the monster and entered at the next update; a dead monster refuses
     * any other mind, nothing changed.
     */
    @Test
    void testDeath()
    {
        add(Tuning.SIGHT / 2.0, 10.0);
        final Mind before = track().getState();

        stage.getRealm().getFighter(monster).slay();
        monster().die(false);

        assertEquals(Mind.DEAD, monster().getMind());
        assertEquals(before, track().getState());
        stage.update(STEP);
        assertEquals(Mind.DEAD, track().getState());
        assertEquals(before, track().getPrevious());
        final Monster dead = monster();
        assertThrows(IllegalStateException.class, () -> dead.ask(Mind.CHASE));
        assertNull(track().getRequest());
    }
}
