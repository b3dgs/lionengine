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

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Tests of the body of the soldier: walking, running and the endurance they spend, the exhaustion and its recovery, the
 * swing and the blow it lands, and the flasks that give endurance back (REQ-DOC-001, ADR-0183).
 */
final class SoldierTest
{
    /** One update step at 60 steps per second, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Steps per second. */
    private static final int SECOND = 60;
    /** Tolerance of the endurance. */
    private static final double DELTA = 1.0e-6;
    /** Endurance a swing costs. */
    private static final int EFFORT = 10;
    /** Seed of the world. */
    private static final long SEED = 1L;

    /** The assets, which hold the level. */
    private final Assets assets = LevelTest.load();
    /** The objects. */
    private final Realm realm = new Realm(assets.getLevel(), SEED);
    /** The weapon worn. */
    private final Arm arm = new Arm();
    /** The body of the soldier. */
    private final Soldier soldier = new Soldier();
    /** What the player asks. */
    private final Orders orders = new Orders();
    /** The velocity of the soldier. */
    private final Movable motion = realm.getMotion(realm.getSoldier());
    /** The fighter of the soldier. */
    private final Fighter fighter = realm.getFighter(realm.getSoldier());
    /** The position of the soldier. */
    private final Transformable position = realm.getPosition(realm.getSoldier());

    /**
     * Creates the test.
     */
    SoldierTest()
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
     * Plays steps of the soldier alone.
     *
     * @param count The steps.
     * @param effort The endurance a swing costs.
     * @return The events of all the steps.
     */
    private int steps(int count, int effort)
    {
        int events = 0;
        for (int i = 0; i < count; i++)
        {
            arm.setMelee(Tuning.FIST_DAMAGE, effort, Tuning.SWING_TIME);
            events |= soldier.update(realm, arm, orders, STEP);
        }
        return events;
    }

    /**
     * Plays steps of the soldier alone, with the effort of a sword.
     *
     * @param count The steps.
     * @return The events of all the steps.
     */
    private int steps(int count)
    {
        return steps(count, EFFORT);
    }

    /**
     * Asks a swing toward a place at a distance of the soldier.
     *
     * @param dx The horizontal distance of the place, in meters.
     * @param dy The vertical distance of the place, in meters.
     */
    private void swing(double dx, double dy)
    {
        orders.aim(true, position.getX() + dx, position.getY() + dy);
    }

    /**
     * Runs the soldier until it is exhausted.
     *
     * @return The events of the steps.
     */
    private int exhaust()
    {
        orders.move(1.0, 0.0, true);
        int events = 0;
        for (int i = 0; i < SECOND * 5 && !soldier.isExhausted(); i++)
        {
            events |= steps(1);
        }
        return events;
    }

    /**
     * A new soldier is rested, still and not swinging; its aim is down.
     */
    @Test
    void testRested()
    {
        assertEquals(Tuning.MAX_ENDURANCE, soldier.getEndurance(), DELTA);
        assertFalse(soldier.isExhausted());
        assertFalse(soldier.isRunning());
        assertFalse(soldier.isSwinging());
        assertFalse(soldier.takeBlow());
        assertEquals(0.0, soldier.getAimX(), DELTA);
        assertEquals(-1.0, soldier.getAimY(), DELTA);
    }

    /**
     * The soldier walks as asked at the walking speed, faces the way it walks, shows the walk, and a move short of the
     * full stick walks slower; diagonally it is no faster.
     */
    @Test
    void testWalk()
    {
        orders.move(1.0, 0.0, false);
        steps(1);
        assertEquals(Tuning.WALK_SPEED, motion.getVelocityX(), DELTA);
        assertEquals(0.0, motion.getVelocityY(), DELTA);
        assertEquals(Facing.RIGHT, fighter.getFacing());
        assertEquals(Pose.WALK, fighter.getPose());
        assertFalse(soldier.isRunning());

        orders.move(-0.5, 0.0, false);
        steps(1);
        assertEquals(-Tuning.WALK_SPEED / 2.0, motion.getVelocityX(), DELTA);
        assertEquals(Facing.LEFT, fighter.getFacing());

        orders.move(1.0, 1.0, false);
        steps(1);
        assertEquals(Tuning.WALK_SPEED, Math.hypot(motion.getVelocityX(), motion.getVelocityY()), DELTA);

        orders.move(0.0, 1.0, false);
        steps(1);
        assertEquals(Facing.UP, fighter.getFacing());
        orders.move(0.0, -1.0, false);
        steps(1);
        assertEquals(Facing.DOWN, fighter.getFacing());

        orders.move(0.0, 0.0, false);
        steps(1);
        assertEquals(0.0, motion.getVelocityX(), DELTA);
        assertEquals(0.0, motion.getVelocityY(), DELTA);
        assertEquals(Pose.IDLE, fighter.getPose());
        assertEquals(Facing.DOWN, fighter.getFacing());
        assertEquals(Tuning.MAX_ENDURANCE, soldier.getEndurance(), DELTA);
    }

    /**
     * Running is faster and spends the cost of a second of running per second; asking to run without moving spends
     * nothing.
     */
    @Test
    void testRun()
    {
        orders.move(0.0, 0.0, true);
        steps(SECOND);
        assertFalse(soldier.isRunning());
        assertEquals(Tuning.MAX_ENDURANCE, soldier.getEndurance(), DELTA);

        orders.move(1.0, 0.0, true);
        steps(SECOND);

        assertTrue(soldier.isRunning());
        assertEquals(Tuning.RUN_SPEED, motion.getVelocityX(), DELTA);
        assertEquals(Tuning.MAX_ENDURANCE - Tuning.RUN_COST, soldier.getEndurance(), DELTA);

        orders.move(1.0, 0.0, false);
        steps(1);
        assertFalse(soldier.isRunning());
        assertEquals(Tuning.WALK_SPEED, motion.getVelocityX(), DELTA);
    }

    /**
     * The endurance comes back only after the rest delay, then at its rate, and never above its maximum.
     */
    @Test
    void testRegain()
    {
        orders.move(1.0, 0.0, true);
        steps(SECOND / 2);
        final double spent = soldier.getEndurance();
        assertEquals(Tuning.MAX_ENDURANCE - Tuning.RUN_COST / 2.0, spent, DELTA);

        orders.move(0.0, 0.0, false);
        steps((int) (Tuning.REGAIN_DELAY * SECOND) - 2);
        assertEquals(spent, soldier.getEndurance(), DELTA);

        steps(SECOND / 2);
        final double regained = soldier.getEndurance();
        assertTrue(regained > spent);
        assertEquals(Tuning.REGAIN * 0.5, regained - spent, Tuning.REGAIN * STEP * 3.0);

        steps(SECOND * 5);
        assertEquals(Tuning.MAX_ENDURANCE, soldier.getEndurance(), DELTA);
    }

    /**
     * The soldier that spends its last endurance is out of breath, once: it tires, can no longer run and walks at the
     * walking speed.
     */
    @Test
    void testExhaustion()
    {
        final int events = exhaust();

        assertTrue(soldier.isExhausted());
        assertEquals(Events.TIRED, events & Events.TIRED);
        assertEquals(0.0, soldier.getEndurance(), DELTA);
        assertFalse(soldier.isRunning());
        assertEquals(0, steps(SECOND) & Events.TIRED);
        assertEquals(Tuning.WALK_SPEED, motion.getVelocityX(), DELTA);
        assertFalse(soldier.isRunning());
    }

    /**
     * An exhausted soldier cannot swing; it can again once it regained the recovered endurance, and not before.
     */
    @Test
    void testRecovery()
    {
        exhaust();
        orders.move(0.0, 0.0, false);
        swing(1.0, 0.0);

        assertEquals(0, steps(SECOND / 2) & Events.SWING);
        assertFalse(soldier.isSwinging());
        int guard = 0;
        while (soldier.isExhausted() && guard < SECOND * 10)
        {
            assertEquals(0, steps(1) & Events.SWING);
            guard++;
        }

        assertFalse(soldier.isExhausted());
        assertTrue(soldier.getEndurance() >= Tuning.RECOVERED);
        assertTrue(soldier.getEndurance() < Tuning.RECOVERED + Tuning.REGAIN * STEP * 2.0);
        assertEquals(Events.SWING, steps(SECOND) & Events.SWING);
    }

    /**
     * A flask refreshes the soldier at once, never above the maximum, and the recovered endurance ends the
     * exhaustion.
     */
    @Test
    void testRefresh()
    {
        exhaust();
        soldier.refresh(Tuning.RECOVERED - 1.0);
        assertTrue(soldier.isExhausted());
        assertEquals(Tuning.RECOVERED - 1.0, soldier.getEndurance(), DELTA);

        soldier.refresh(1.0);
        assertFalse(soldier.isExhausted());

        soldier.refresh(Tuning.MAX_ENDURANCE);
        assertEquals(Tuning.MAX_ENDURANCE, soldier.getEndurance(), DELTA);
    }

    /**
     * A swing starts toward the aim, costs the effort of the weapon, faces the aim and slows the soldier.
     */
    @Test
    void testSwing()
    {
        orders.move(1.0, 0.0, false);
        swing(0.0, 3.0);

        final int events = steps(1);

        assertEquals(Events.SWING, events & Events.SWING);
        assertTrue(soldier.isSwinging());
        assertEquals(Tuning.MAX_ENDURANCE - EFFORT, soldier.getEndurance(), DELTA);
        assertEquals(0.0, soldier.getAimX(), DELTA);
        assertEquals(1.0, soldier.getAimY(), DELTA);
        assertEquals(Pose.ATTACK, fighter.getPose());
        assertEquals(Facing.UP, fighter.getFacing());
        assertEquals(Tuning.WALK_SPEED * Tuning.SWING_SLOW, motion.getVelocityX(), DELTA);
        orders.move(1.0, 0.0, true);
        steps(1);
        assertFalse(soldier.isRunning());
        assertEquals(Tuning.WALK_SPEED * Tuning.SWING_SLOW, motion.getVelocityX(), DELTA);
    }

    /**
     * The blow lands once, {@value Tuning#SWING_HIT} s after the start of the swing, and is taken once.
     */
    @Test
    void testBlow()
    {
        swing(2.0, 0.0);
        int blows = 0;
        int landed = -1;
        for (int i = 1; i <= SECOND / 4; i++)
        {
            steps(1);
            if (soldier.takeBlow())
            {
                blows++;
                landed = i;
            }
        }

        assertEquals(1, blows);
        assertTrue(landed > 1);
        assertEquals(Tuning.SWING_HIT, (landed - 1) * STEP, STEP * 2.0);
        assertFalse(soldier.takeBlow());
    }

    /**
     * A swing ends after its time and the soldier rests before the next one: a button held swings again and again at a
     * pace of its own.
     */
    @Test
    void testRepeat()
    {
        swing(1.0, 0.0);
        int swings = 0;
        int blows = 0;
        for (int i = 0; i < SECOND; i++)
        {
            swings += (steps(1) & Events.SWING) == 0 ? 0 : 1;
            blows += soldier.takeBlow() ? 1 : 0;
        }

        assertEquals(3, swings);
        assertEquals(3, blows);
        assertEquals(Tuning.MAX_ENDURANCE - 3 * EFFORT, soldier.getEndurance(), Tuning.REGAIN * 0.5);
        orders.aim(false, 0.0, 0.0);
        steps(SECOND);
        assertFalse(soldier.isSwinging());
    }

    /**
     * An aim on the soldier itself keeps the last aim; a swing that costs more than the endurance exhausts the
     * soldier.
     */
    @Test
    void testAim()
    {
        swing(0.0, 2.0);
        steps(1);
        orders.aim(false, 0.0, 0.0);
        steps(SECOND);
        orders.aim(true, position.getX(), position.getY());
        steps(1);
        assertEquals(1.0, soldier.getAimY(), DELTA);
        assertEquals(0.0, soldier.getAimX(), DELTA);

        orders.aim(false, 0.0, 0.0);
        steps(SECOND);
        swing(-1.0, 0.0);
        final int events = steps(1, (int) Tuning.MAX_ENDURANCE + 1);

        assertEquals(Events.SWING | Events.TIRED, events);
        assertTrue(soldier.isExhausted());
        assertEquals(0.0, soldier.getEndurance(), DELTA);
        assertEquals(-1.0, soldier.getAimX(), DELTA);
    }

    /**
     * A soldier thrown back by a blow cannot swing or walk: it slides with the throw, and a swing under way is lost.
     */
    @Test
    void testStunned()
    {
        swing(1.0, 0.0);
        steps(1);
        assertTrue(soldier.isSwinging());
        orders.move(-1.0, 0.0, false);

        fighter.strike(1, 4.0, 0.0);
        steps(1);

        assertFalse(soldier.isSwinging());
        assertTrue(motion.getVelocityX() > 0.0);
        assertTrue(motion.getVelocityX() <= 4.0);
        steps(SECOND);
        assertEquals(-Tuning.WALK_SPEED, motion.getVelocityX(), DELTA);
    }

    /**
     * Outside a hunt the soldier stands still, whatever it is asked, and a dead one keeps its fall.
     */
    @Test
    void testStand()
    {
        orders.move(1.0, 0.0, true);
        swing(1.0, 0.0);
        steps(1);
        assertTrue(soldier.isSwinging());

        soldier.stand(realm, STEP);

        assertEquals(0.0, motion.getVelocityX(), DELTA);
        assertFalse(soldier.isSwinging());
        assertFalse(soldier.isRunning());
        assertEquals(Pose.IDLE, fighter.getPose());

        fighter.strike(Tuning.MAX_HEALTH, 0.0, 0.0);
        soldier.stand(realm, STEP);
        assertEquals(Pose.DIE, fighter.getPose());
    }

    /**
     * A dead soldier does nothing more: it slides with its last throw and neither walks nor swings.
     */
    @Test
    void testDead()
    {
        fighter.strike(Tuning.MAX_HEALTH, 0.0, 0.0);
        orders.move(1.0, 0.0, true);
        swing(1.0, 0.0);

        assertEquals(0, steps(SECOND));

        assertFalse(soldier.isSwinging());
        assertFalse(soldier.isRunning());
        assertEquals(0.0, motion.getVelocityX(), DELTA);
    }

    /**
     * Resting the soldier for a new hunt gives back its endurance and ends what it was doing.
     */
    @Test
    void testReset()
    {
        exhaust();
        swing(1.0, 0.0);
        steps(1);

        soldier.reset();

        assertEquals(Tuning.MAX_ENDURANCE, soldier.getEndurance(), DELTA);
        assertFalse(soldier.isExhausted());
        assertFalse(soldier.isSwinging());
        assertFalse(soldier.isRunning());
        assertFalse(soldier.takeBlow());
        assertEquals(-1.0, soldier.getAimY(), DELTA);
        assertEquals(0.0, soldier.getAimX(), DELTA);
    }
}
