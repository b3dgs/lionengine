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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.showcase.hollow.Events;
import com.b3dgs.lionengine.showcase.hollow.Facing;
import com.b3dgs.lionengine.showcase.hollow.Fighter;
import com.b3dgs.lionengine.showcase.hollow.Kind;
import com.b3dgs.lionengine.showcase.hollow.Mind;
import com.b3dgs.lionengine.showcase.hollow.Phase;
import com.b3dgs.lionengine.showcase.hollow.Pose;
import com.b3dgs.lionengine.showcase.hollow.Stage;
import com.b3dgs.lionengine.showcase.hollow.Tuning;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Tests of the minds of the monsters on the real level: they rest and wander on free cells, see the soldier, run
 * after it around the walls, strike and recover, push each other apart, are thrown back by a blow, and stand still when
 * dead or when the hunt is over (REQ-DOC-001, ADR-0183).
 */
final class MonsterSystemTest
{
    /** One update step at 60 steps per second, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Steps per second. */
    private static final int SECOND = 60;
    /** Seed of the hunts. */
    private static final long SEED = 9L;
    /** Tolerance of the positions, in meters. */
    private static final double DELTA = 1.0e-6;
    /** Monsters to slay, more than a test slays. */
    private static final int FOES = 20;

    /** The assets, which hold the level and the catalog. */
    private final Assets assets = LevelTest.load();
    /** The stage. */
    private Stage stage;
    /** Events seen since the last reset, a combination of the event flags. */
    private int seen;

    /**
     * Creates the test.
     */
    MonsterSystemTest()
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
        steps(1);
        final Query query = stage.getRealm().getMonsterQuery();
        for (int i = 0; i < query.getCount(); i++)
        {
            stage.getRealm().remove(query.getId(i));
        }
        steps(1);
        for (int i = 0; i < SECOND * 2 && stage.getPhase() == Phase.READY; i++)
        {
            steps(1);
        }
        assertEquals(Phase.HUNTING, stage.getPhase());
        assertEquals(0, query.getCount());
        seen = 0;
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
     * Plays steps and collects their events.
     *
     * @param count The steps.
     */
    private void steps(int count)
    {
        for (int i = 0; i < count; i++)
        {
            stage.update(STEP);
            seen |= stage.takeEvents();
        }
    }

    /**
     * Returns the position of the soldier.
     *
     * @return The position.
     */
    private Transformable soldier()
    {
        return stage.getRealm().getPosition(stage.getRealm().getSoldier());
    }

    /**
     * Puts the soldier somewhere, still.
     *
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     */
    private void put(double x, double y)
    {
        soldier().setPosition(x, y);
        soldier().setPreviousPosition(x, y);
    }

    /**
     * Adds a monster at a place and returns it once it exists.
     *
     * @param kind The kind.
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     * @param rest The time it rests, in seconds.
     * @return The id of the monster.
     */
    private long add(Kind kind, double x, double y, double rest)
    {
        final Query query = stage.getRealm().getMonsterQuery();
        stage.getRealm().addMonster(kind, x, y, rest);
        steps(1);
        return query.getId(query.getCount() - 1);
    }

    /**
     * Returns what a monster has in mind.
     *
     * @param id The monster.
     * @return The mind.
     */
    private Mind mind(long id)
    {
        return stage.getRealm().getMonster(id).getMind();
    }

    /**
     * Returns the position of a monster.
     *
     * @param id The monster.
     * @return The position.
     */
    private Transformable at(long id)
    {
        return stage.getRealm().getPosition(id);
    }

    /**
     * Returns the distance between two objects.
     *
     * @param first The first object.
     * @param second The second object.
     * @return The distance, in meters.
     */
    private double distance(long first, long second)
    {
        return Math.hypot(at(first).getX() - at(second).getX(), at(first).getY() - at(second).getY());
    }

    /**
     * Tells whether an object stands on open ground: a cell without wall, rock or water. The cell of a tree is open
     * ground, only its trunk stops a walker.
     *
     * @param id The object.
     * @return {@code true} if the cell of its position is open.
     */
    private boolean free(long id)
    {
        return LevelTest.isOpen(assets.getLevel(), at(id).getX(), at(id).getY());
    }

    /**
     * A monster far from the soldier rests where it is, then wanders to a place nearby, then rests again, and stays on
     * free cells; it does not see the soldier from afar.
     */
    @Test
    void testRestAndWander()
    {
        final long goblin = add(Kind.GOBLIN, soldier().getX() - 20.0, soldier().getY(), 1.0);
        final double x = at(goblin).getX();
        final double y = at(goblin).getY();
        final Set<Mind> minds = EnumSet.noneOf(Mind.class);
        double startX = x;
        double startY = y;
        double farthest = 0.0;
        double travelled = 0.0;
        Mind before = mind(goblin);
        double previousX = x;
        double previousY = y;

        for (int i = 0; i < SECOND / 2; i++)
        {
            steps(1);
            assertEquals(Mind.REST, mind(goblin));
            assertEquals(x, at(goblin).getX(), DELTA);
            assertEquals(y, at(goblin).getY(), DELTA);
        }
        for (int i = 0; i < SECOND * 30; i++)
        {
            steps(1);
            final Mind now = mind(goblin);
            minds.add(now);
            assertTrue(free(goblin), "Step " + i);
            assertNotEquals(Mind.CHASE, now);
            if (now == Mind.WANDER && before != Mind.WANDER)
            {
                startX = at(goblin).getX();
                startY = at(goblin).getY();
            }
            if (now == Mind.WANDER)
            {
                farthest = Math.max(farthest, Math.hypot(at(goblin).getX() - startX, at(goblin).getY() - startY));
                assertTrue(before != Mind.WANDER || stage.getRealm().getFighter(goblin).getPose() == Pose.WALK);
            }
            if (now == Mind.REST && before == Mind.REST)
            {
                assertEquals(Pose.IDLE, stage.getRealm().getFighter(goblin).getPose());
            }
            travelled += Math.hypot(at(goblin).getX() - previousX, at(goblin).getY() - previousY);
            previousX = at(goblin).getX();
            previousY = at(goblin).getY();
            before = now;
        }

        assertTrue(minds.contains(Mind.REST));
        assertTrue(minds.contains(Mind.WANDER));
        assertTrue(travelled > 2.0);
        assertTrue(farthest > 0.5);
        assertTrue(farthest <= (Tuning.WANDER_TILES + 1) * Math.sqrt(2.0), "Walked " + farthest);
    }

    /**
     * A monster within sight of the soldier growls and gives chase once the hunt began, not before and not from
     * beyond.
     */
    @Test
    void testSight()
    {
        final long near = add(Kind.GOBLIN, soldier().getX() - 5.0, soldier().getY(), 10.0);
        final long far = add(Kind.GOBLIN, soldier().getX() - 8.0, soldier().getY(), 10.0);

        steps(2);

        assertEquals(Events.GROWL, seen & Events.GROWL);
        assertEquals(Mind.CHASE, mind(near));
        assertEquals(Mind.REST, mind(far));
        assertTrue(at(near).getX() > soldier().getX() - 5.0);
        assertEquals(Pose.WALK, stage.getRealm().getFighter(near).getPose());
        assertEquals(Facing.RIGHT, stage.getRealm().getFighter(near).getFacing());
    }

    /**
     * The monster keeps its diagonal facing while chasing the soldier across open ground.
     */
    @Test
    void testDiagonalChase()
    {
        final long id = add(Kind.SKELETON, soldier().getX() + 2.0, soldier().getY() + 2.0, 10.0);
        steps(2);
        final Fighter fighter = stage.getRealm().getFighter(id);
        assertEquals(Pose.WALK, fighter.getPose());
        assertEquals(Facing.DOWN_LEFT, fighter.getFacing());
    }

    /**
     * During the ready pause the monsters do not see the soldier.
     */
    @Test
    void testBlindWhileReady()
    {
        stage.start(FOES);
        steps(1);
        final long near = add(Kind.GOBLIN, soldier().getX() - 3.0, soldier().getY(), 10.0);

        steps(SECOND / 2);

        assertEquals(Phase.READY, stage.getPhase());
        assertNotEquals(Mind.CHASE, mind(near));
        assertEquals(0, seen & Events.GROWL);
        steps(SECOND);
        assertEquals(Phase.HUNTING, stage.getPhase());
        assertEquals(Events.GROWL, seen & Events.GROWL);
    }

    /**
     * A monster that sees the soldier behind a wall runs around it, along the cells that are free, and strikes once it
     * reaches it.
     */
    @Test
    void testChaseAroundWall()
    {
        put(22.5, 40.5);
        assertFalse(assets.getLevel().isFree(24, 40));
        final long skeleton = add(Kind.GOBLIN, 26.5, 40.5, 10.0);
        double lowest = 40.5;
        boolean struck = false;

        for (int i = 0; i < SECOND * 12 && !struck; i++)
        {
            steps(1);
            lowest = Math.min(lowest, at(skeleton).getY());
            assertTrue(free(skeleton), "Step " + i);
            struck = (seen & Events.HURT) != 0;
        }

        assertTrue(struck);
        assertTrue(lowest < 37.0, "Lowest " + lowest);
        assertEquals(Tuning.MAX_HEALTH - Kind.GOBLIN.getDamage(), stage.getRealm().getFighter(stage.getRealm().getSoldier())
                                                                       .getHealth());
        assertEquals(Mind.STRIKE, mind(skeleton));
    }

    /**
     * A monster at the soldier strikes, its blow lands partway and hurts for its damage, it rests, then strikes
     * again.
     */
    @Test
    void testStrikeCycle()
    {
        final long goblin = add(Kind.GOBLIN, soldier().getX() - 0.9, soldier().getY(), 10.0);
        final Fighter fighter = stage.getRealm().getFighter(stage.getRealm().getSoldier());
        final Set<Mind> minds = EnumSet.noneOf(Mind.class);
        int hurts = 0;
        Mind last = mind(goblin);
        int changes = 0;

        for (int i = 0; i < SECOND * 4; i++)
        {
            steps(1);
            hurts += (seen & Events.HURT) == 0 ? 0 : 1;
            seen = 0;
            minds.add(mind(goblin));
            changes += mind(goblin) == last ? 0 : 1;
            last = mind(goblin);
        }

        assertTrue(minds.contains(Mind.STRIKE));
        assertTrue(minds.contains(Mind.RECOVER));
        assertTrue(minds.contains(Mind.CHASE));
        assertTrue(hurts >= 2, "Blows " + hurts);
        assertEquals(Tuning.MAX_HEALTH - hurts * Kind.GOBLIN.getDamage(), fighter.getHealth());
        assertTrue(changes >= 4);
    }

    /**
     * A blow of a monster takes a moment to land: the soldier that steps back in time is not hurt, and the monster
     * rests all the same.
     */
    @Test
    void testStrikeDodged()
    {
        final long goblin = add(Kind.GOBLIN, soldier().getX() - 0.9, soldier().getY(), 10.0);
        steps(2);
        assertEquals(Mind.STRIKE, mind(goblin));

        put(soldier().getX() + 4.0, soldier().getY());
        steps((int) (Tuning.STRIKE_TIME * SECOND) - 2);

        assertEquals(0, seen & Events.HURT);
        assertEquals(Tuning.MAX_HEALTH, stage.getRealm().getFighter(stage.getRealm().getSoldier()).getHealth());
        steps(4);
        assertEquals(Mind.RECOVER, mind(goblin));
        assertEquals(0.0, stage.getRealm().getMotion(goblin).getVelocityX(), DELTA);
    }

    /**
     * A monster that loses sight of the soldier for good gives up and rests; one whose hunt is over rests too.
     */
    @Test
    void testLose()
    {
        final long skeleton = add(Kind.SKELETON, soldier().getX() - Tuning.LOSE - 0.5, soldier().getY(), 10.0);
        stage.getRealm().getMonster(skeleton).ask(Mind.CHASE);

        steps(2);

        assertEquals(Mind.REST, mind(skeleton));
        assertEquals(0.0, stage.getRealm().getMotion(skeleton).getVelocityX(), DELTA);
    }

    /**
     * When the soldier falls, the monsters that were after it stop and rest.
     */
    @Test
    void testHuntOver()
    {
        final long goblin = add(Kind.GOBLIN, soldier().getX() - 4.0, soldier().getY(), 10.0);
        steps(SECOND / 4);
        assertEquals(Mind.CHASE, mind(goblin));

        stage.getRealm().getFighter(stage.getRealm().getSoldier()).strike(Tuning.MAX_HEALTH, 0.0, 0.0);
        steps(2);
        assertEquals(Phase.FALLEN, stage.getPhase());
        steps(SECOND * 3);

        assertTrue(mind(goblin) == Mind.REST || mind(goblin) == Mind.WANDER);
        assertEquals(0, seen & Events.HURT);
    }

    /**
     * Monsters within the crowd radius push each other apart by the separation of the steering, the more the closer,
     * so that they surround the soldier instead of stacking: two monsters 0.3 m apart are more than twice as far apart
     * a fifth of a second later, within the radius, where the push fades.
     */
    @Test
    void testCrowd()
    {
        final long front = add(Kind.GOBLIN, soldier().getX() - 5.0, soldier().getY(), 10.0);
        final long rear = add(Kind.GOBLIN, soldier().getX() - 5.3, soldier().getY(), 10.0);
        assertEquals(0.3, distance(front, rear), DELTA);

        steps(SECOND / 5);

        assertTrue(distance(front, rear) > 0.6, "Apart " + distance(front, rear));
        assertTrue(distance(front, rear) < Tuning.CROWD, "Apart " + distance(front, rear));
        assertTrue(at(front).getX() > at(rear).getX());
        assertEquals(Mind.CHASE, mind(front));
    }

    /**
     * A body does not push the monsters that walk by.
     */
    @Test
    void testCorpseDoesNotPush()
    {
        final long corpse = add(Kind.GOBLIN, soldier().getX() - 5.0, soldier().getY() + 0.2, 10.0);
        stage.getRealm().getFighter(corpse).slay();
        stage.getRealm().getMonster(corpse).die(false);
        stage.getRealm().bury(corpse);
        final long walker = add(Kind.GOBLIN, soldier().getX() - 5.0, soldier().getY(), 10.0);

        steps(SECOND / 4);

        assertEquals(Mind.CHASE, mind(walker));
        assertEquals(soldier().getY(), at(walker).getY(), DELTA);
        assertTrue(at(walker).getX() > soldier().getX() - 5.0);
        assertEquals(soldier().getX() - 5.0, at(corpse).getX(), DELTA);
        assertEquals(0.0, stage.getRealm().getMotion(corpse).getVelocityX(), DELTA);
    }

    /**
     * A monster struck is thrown back for the stun time and cannot act, then goes after the soldier again.
     */
    @Test
    void testKnockBack()
    {
        final long skeleton = add(Kind.SKELETON, soldier().getX() - 2.0, soldier().getY(), 10.0);
        steps(2);
        final double x = at(skeleton).getX();

        stage.getRealm().getFighter(skeleton).strike(1, -Tuning.KNOCK_SPEED, 0.0);
        stage.getRealm().getMonster(skeleton).ask(Mind.CHASE);
        steps(SECOND / 10);

        assertTrue(stage.getRealm().getFighter(skeleton).isStunned());
        assertTrue(at(skeleton).getX() < x - 0.3, "Thrown to " + at(skeleton).getX());
        final double stopped = at(skeleton).getX();
        steps(SECOND / 4);
        assertFalse(stage.getRealm().getFighter(skeleton).isStunned());
        assertTrue(at(skeleton).getX() > stopped);
        assertEquals(Mind.CHASE, mind(skeleton));
        steps(SECOND);
        assertTrue(at(skeleton).getX() > x - 1.0);
    }

    /**
     * A monster slain stands still wherever it was.
     */
    @Test
    void testDeadStandStill()
    {
        final long goblin = add(Kind.GOBLIN, soldier().getX() - 5.0, soldier().getY(), 10.0);
        steps(SECOND / 4);
        assertEquals(Mind.CHASE, mind(goblin));

        stage.getRealm().getFighter(goblin).slay();
        stage.getRealm().getMonster(goblin).die(false);
        stage.getRealm().bury(goblin);
        steps(2);
        final double x = at(goblin).getX();
        steps(SECOND);

        assertEquals(Mind.DEAD, mind(goblin));
        assertEquals(x, at(goblin).getX(), DELTA);
        assertEquals(0.0, stage.getRealm().getMotion(goblin).getVelocityX(), DELTA);
        assertEquals(0, seen & Events.HURT);
    }
}
