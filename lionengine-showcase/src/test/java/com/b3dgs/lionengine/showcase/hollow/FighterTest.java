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
 * Tests of the trait of a fighter: its health, its pose, the throw of a blow and the time without damage
 * (REQ-DOC-001, ADR-0183).
 */
final class FighterTest
{
    /** Tolerance of the values. */
    private static final double DELTA = 1.0e-9;
    /** Health of the fighter of the tests. */
    private static final int HEALTH = 50;

    /** The fighter. */
    private final Fighter fighter = new Fighter();

    /**
     * Creates the test and makes its fighter whole.
     */
    FighterTest()
    {
        super();
        fighter.spawn(HEALTH);
    }

    /**
     * A new fighter has a health of one, stands and faces down; a spawned one is whole.
     */
    @Test
    void testSpawn()
    {
        final Fighter created = new Fighter();
        assertEquals(1, created.getHealth());
        assertEquals(1, created.getMaxHealth());
        assertEquals(Pose.IDLE, created.getPose());
        assertEquals(Facing.DOWN, created.getFacing());
        assertFalse(created.isDead());

        fighter.strike(10, 1.0, 1.0);
        fighter.protect(1.0);
        fighter.face(Facing.UP);
        fighter.spawn(HEALTH);

        assertEquals(HEALTH, fighter.getHealth());
        assertEquals(HEALTH, fighter.getMaxHealth());
        assertEquals(Pose.IDLE, fighter.getPose());
        assertEquals(Facing.DOWN, fighter.getFacing());
        assertFalse(fighter.isStunned());
        assertFalse(fighter.isSafe());
        assertEquals(0.0, fighter.getKnockX(), DELTA);
    }

    /**
     * A blow takes health, hurts and throws the fighter back with a throw that fades as the stun ends.
     */
    @Test
    void testStrike()
    {
        assertTrue(fighter.strike(20, 4.0, -2.0));

        assertEquals(HEALTH - 20, fighter.getHealth());
        assertTrue(fighter.isStunned());
        assertEquals(Pose.HURT, fighter.getPose());
        assertEquals(0.0, fighter.getPoseTime(), DELTA);
        assertEquals(4.0, fighter.getKnockX(), DELTA);
        assertEquals(-2.0, fighter.getKnockY(), DELTA);

        fighter.tick(Tuning.STUN_TIME / 2.0);
        assertTrue(fighter.isStunned());
        assertEquals(2.0, fighter.getKnockX(), DELTA);
        assertEquals(-1.0, fighter.getKnockY(), DELTA);
        assertEquals(Tuning.STUN_TIME / 2.0, fighter.getPoseTime(), DELTA);

        fighter.tick(Tuning.STUN_TIME);
        assertFalse(fighter.isStunned());
        assertEquals(0.0, fighter.getKnockX(), DELTA);
        assertEquals(0.0, fighter.getKnockY(), DELTA);
    }

    /**
     * A blow that takes all the health kills, the health stays at zero and a dead fighter takes no more blow.
     */
    @Test
    void testDeath()
    {
        assertTrue(fighter.strike(HEALTH + 30, 0.0, 0.0));

        assertEquals(0, fighter.getHealth());
        assertTrue(fighter.isDead());
        assertEquals(Pose.DIE, fighter.getPose());
        assertFalse(fighter.strike(1, 0.0, 0.0));
        assertEquals(0, fighter.getHealth());
    }

    /**
     * A fighter safe from damage takes no blow, until its time without damage is over.
     */
    @Test
    void testSafe()
    {
        fighter.protect(0.5);
        assertTrue(fighter.isSafe());
        assertEquals(0.5, fighter.getSafe(), DELTA);

        assertFalse(fighter.strike(10, 0.0, 0.0));
        assertEquals(HEALTH, fighter.getHealth());
        assertFalse(fighter.isStunned());

        fighter.tick(0.3);
        assertTrue(fighter.isSafe());
        assertFalse(fighter.strike(10, 0.0, 0.0));
        fighter.tick(0.3);
        assertFalse(fighter.isSafe());
        assertEquals(0.0, fighter.getSafe(), DELTA);
        assertTrue(fighter.strike(10, 0.0, 0.0));
        assertEquals(HEALTH - 10, fighter.getHealth());
    }

    /**
     * Slaying kills at once whatever protects the fighter, and ends the throw.
     */
    @Test
    void testSlay()
    {
        fighter.protect(1.0);
        fighter.strike(1, 1.0, 0.0);

        fighter.slay();

        assertTrue(fighter.isDead());
        assertFalse(fighter.isStunned());
        assertEquals(Pose.DIE, fighter.getPose());
    }

    /**
     * Healing gives health back, never above the health when whole.
     */
    @Test
    void testHeal()
    {
        fighter.strike(30, 0.0, 0.0);
        fighter.heal(10);
        assertEquals(HEALTH - 20, fighter.getHealth());

        fighter.heal(100);
        assertEquals(HEALTH, fighter.getHealth());
    }

    /**
     * A pose restarts from its first frame when it changes or when asked, and goes on when it is shown again.
     */
    @Test
    void testPose()
    {
        fighter.tick(0.2);
        fighter.show(Pose.IDLE);
        assertEquals(0.2, fighter.getPoseTime(), DELTA);

        fighter.show(Pose.WALK);
        assertEquals(Pose.WALK, fighter.getPose());
        assertEquals(0.0, fighter.getPoseTime(), DELTA);

        fighter.tick(0.1);
        fighter.show(Pose.WALK);
        assertEquals(0.1, fighter.getPoseTime(), DELTA);
        fighter.restart(Pose.WALK);
        assertEquals(0.0, fighter.getPoseTime(), DELTA);

        fighter.face(Facing.LEFT);
        assertEquals(Facing.LEFT, fighter.getFacing());
    }

    /**
     * The type of the trait creates a fighter, and resets a used one to a health of one.
     */
    @Test
    void testType()
    {
        final Fighter created = Fighter.TYPE.create();
        created.spawn(HEALTH);
        created.strike(10, 1.0, 1.0);

        Fighter.TYPE.reset(created);

        assertEquals(1, created.getHealth());
        assertFalse(created.isStunned());
        assertEquals(Pose.IDLE, created.getPose());
    }

    /**
     * A burn takes health through the time without damage, throws nothing back and does not stun, and the last one
     * kills with the death pose; a dead fighter does not burn.
     */
    @Test
    void testScorch()
    {
        fighter.protect(1.0);

        assertTrue(fighter.scorch(10));

        assertEquals(HEALTH - 10, fighter.getHealth());
        assertTrue(fighter.isStruck());
        assertFalse(fighter.isStunned());
        assertEquals(Pose.IDLE, fighter.getPose());
        assertEquals(0.0, fighter.getKnockX(), DELTA);
        assertTrue(fighter.isSafe());

        assertTrue(fighter.scorch(HEALTH));
        assertEquals(0, fighter.getHealth());
        assertTrue(fighter.isDead());
        assertEquals(Pose.DIE, fighter.getPose());
        assertFalse(fighter.scorch(1));
        assertEquals(0, fighter.getHealth());
    }

    /**
     * A blow shows for a short time, the stun time, and is over after it.
     */
    @Test
    void testStruck()
    {
        assertFalse(fighter.isStruck());

        fighter.strike(5, 0.0, 0.0);
        assertTrue(fighter.isStruck());
        fighter.tick(Tuning.STUN_TIME / 2.0);
        assertTrue(fighter.isStruck());
        fighter.tick(Tuning.STUN_TIME);
        assertFalse(fighter.isStruck());

        fighter.scorch(5);
        assertTrue(fighter.isStruck());
        fighter.spawn(HEALTH);
        assertFalse(fighter.isStruck());
    }

    /**
     * A steady fighter takes the damage of a blow but is neither stunned nor thrown back, and the last blow still kills
     * it; spawning makes it unsteady again.
     */
    @Test
    void testSteady()
    {
        fighter.setSteady(true);

        assertTrue(fighter.strike(10, 4.0, 2.0));

        assertEquals(HEALTH - 10, fighter.getHealth());
        assertFalse(fighter.isStunned());
        assertEquals(Pose.IDLE, fighter.getPose());
        assertEquals(0.0, fighter.getKnockX(), DELTA);
        assertEquals(0.0, fighter.getKnockY(), DELTA);
        assertTrue(fighter.isStruck());

        assertTrue(fighter.strike(HEALTH, 4.0, 2.0));
        assertTrue(fighter.isDead());
        assertEquals(Pose.DIE, fighter.getPose());

        fighter.spawn(HEALTH);
        assertTrue(fighter.strike(10, 4.0, 2.0));
        assertTrue(fighter.isStunned());
        assertEquals(Pose.HURT, fighter.getPose());
    }
}
