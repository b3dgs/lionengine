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
 * Tests of the arm of the soldier: the fists it starts with, a melee weapon and a ranged one (REQ-DOC-001,
 * ADR-0188).
 */
final class ArmTest
{
    /** Tolerance of the times, in seconds. */
    private static final double DELTA = 1.0e-9;

    /** The arm. */
    private final Arm arm = new Arm();

    /**
     * Creates the test.
     */
    ArmTest()
    {
        super();
    }

    /**
     * A new arm is a pair of fists: the damage and the effort of the fists, the usual swing, no reload, always ready.
     */
    @Test
    void testFists()
    {
        assertEquals(Tuning.FIST_DAMAGE, arm.getDamage());
        assertEquals(Tuning.FIST_EFFORT, arm.getEffort());
        assertEquals(Tuning.SWING_TIME, arm.getSwing(), DELTA);
        assertEquals(0.0, arm.getReload(), DELTA);
        assertFalse(arm.isRanged());
        assertTrue(arm.isReady());
        assertFalse(arm.hasShield());
    }

    /**
     * The shield is kept beside the weapon, whatever the weapon.
     */
    @Test
    void testShield()
    {
        arm.setShield(true);
        arm.setRanged(9, 6, 0.2, 0.8, true);
        assertTrue(arm.hasShield());
        arm.setMelee(14, 12, 0.58);
        assertTrue(arm.hasShield());
        arm.setShield(false);
        assertFalse(arm.hasShield());
    }

    /**
     * A melee weapon gives its figures and is ready.
     */
    @Test
    void testMelee()
    {
        arm.setMelee(14, 12, 0.58);

        assertEquals(14, arm.getDamage());
        assertEquals(12, arm.getEffort());
        assertEquals(0.58, arm.getSwing(), DELTA);
        assertEquals(0.0, arm.getReload(), DELTA);
        assertFalse(arm.isRanged());
        assertTrue(arm.isReady());
    }

    /**
     * A ranged weapon gives its figures and its reload, and is ready only with its ammunition.
     */
    @Test
    void testRanged()
    {
        arm.setRanged(9, 6, 0.2, 0.8, false);

        assertEquals(9, arm.getDamage());
        assertEquals(6, arm.getEffort());
        assertEquals(0.2, arm.getSwing(), DELTA);
        assertEquals(0.8, arm.getReload(), DELTA);
        assertTrue(arm.isRanged());
        assertFalse(arm.isReady());

        arm.setRanged(9, 6, 0.2, 0.8, true);
        assertTrue(arm.isReady());
    }

    /**
     * Going back to a melee weapon forgets the reload and the ranged state, even an unloaded one.
     */
    @Test
    void testBackToMelee()
    {
        arm.setRanged(9, 6, 0.2, 0.8, false);

        arm.setMelee(7, 9, 0.26);

        assertEquals(7, arm.getDamage());
        assertEquals(9, arm.getEffort());
        assertEquals(0.26, arm.getSwing(), DELTA);
        assertEquals(0.0, arm.getReload(), DELTA);
        assertFalse(arm.isRanged());
        assertTrue(arm.isReady());
    }
}
