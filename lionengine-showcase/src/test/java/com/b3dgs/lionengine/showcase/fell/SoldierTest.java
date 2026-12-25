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
package com.b3dgs.lionengine.showcase.fell;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Test {@link Soldier} away from its opponent: the times of an attack, the endurance, the walk and the hop.
 */
final class SoldierTest
{
    /** Precision of a number. */
    private static final double PRECISION = 1.0e-6;
    /** Distance no weapon reaches from. */
    private static final double FAR = 6.0;
    /** Sword alone, no armor. */
    private static final Loadout SWORD = Loadout.of(Weapon.SWORD, false, ArmorGrade.NONE);
    /** Greataxe in full plate, the heaviest loadout. */
    private static final Loadout HEAVY = Loadout.of(Weapon.GREATAXE, false, ArmorGrade.PLATE);

    /** Fight, the soldiers far from each other. */
    private final Fights fight = new Fights(SWORD, HEAVY);
    /** Left soldier, light. */
    private final Soldier light = fight.getLeft();
    /** Right soldier, heavy. */
    private final Soldier heavy = fight.getRight();

    /**
     * Creates the test.
     */
    SoldierTest()
    {
        fight.face(FAR);
    }

    /**
     * Counts the steps the left soldier spends in a move.
     *
     * @param move The move.
     * @return The steps.
     */
    private int stepsIn(Move move)
    {
        int steps = 0;
        while (light.getMove() == move)
        {
            fight.step();
            steps++;
        }
        return steps;
    }

    /**
     * Test the times of an attack: its windup, its strike and its recovery, the progress going from 0 to 1 in each.
     *
     * @param zone The zone.
     */
    @ParameterizedTest
    @EnumSource
    void testAttackTimes(Zone zone)
    {
        fight.attack(Side.LEFT, zone);
        fight.step();

        assertEquals(Move.WINDUP, light.getMove());
        assertEquals(zone, light.getZone());
        assertEquals(0.0, light.getProgress(), 0.0);
        assertEquals(1, light.getTechnique().getAttacks());

        fight.steps(4);

        assertEquals(4.0 * Fights.STEP / SWORD.getWindup(zone), light.getProgress(), PRECISION);
        assertEquals(4.0 * Fights.STEP, light.getMoveTime(), PRECISION);
        assertEquals(Fights.count(SWORD.getWindup(zone)) - 4, stepsIn(Move.WINDUP));
        assertEquals(1, fight.count(EventKind.SWING, Side.LEFT));
        assertEquals(Fights.count(Weapon.SWORD.getStrike()), stepsIn(Move.STRIKE));
        assertEquals(Fights.count(Weapon.SWORD.getRecovery()), stepsIn(Move.RECOVER));
        assertEquals(Move.STAND, light.getMove());
    }

    /**
     * Test that an attack spends its cost at its start, and that without this cost nothing starts but the notice.
     */
    @Test
    void testEndurance()
    {
        fight.attack(Side.LEFT, Zone.MID);
        fight.step();

        assertEquals(Tuning.ENDURANCE - SWORD.getAttackCost(Zone.MID), light.getEndurance(), PRECISION);

        while (light.getEndurance() >= SWORD.getAttackCost(Zone.HIGH))
        {
            fight.attack(Side.LEFT, Zone.MID);
            fight.step();
        }
        fight.until(duel -> light.getMove() == Move.STAND);
        final int swings = fight.count(EventKind.SWING, Side.LEFT);
        fight.attack(Side.LEFT, Zone.HIGH);
        fight.steps(2);

        assertEquals(1, fight.count(EventKind.TIRED, Side.LEFT));
        assertEquals(Move.STAND, light.getMove());

        fight.steps(20);

        assertEquals(swings, fight.count(EventKind.SWING, Side.LEFT));
        assertEquals(1, fight.count(EventKind.TIRED, Side.LEFT));
    }

    /**
     * Test that the endurance comes back after a delay, up to its maximum, and more slowly with weight.
     */
    @Test
    void testRest()
    {
        fight.attack(Side.LEFT, Zone.MID);
        fight.until(duel -> light.getMove() == Move.RECOVER);
        final double spent = light.getEndurance();
        final int delay = (int) Math.round(Tuning.REST_DELAY / Fights.STEP);
        fight.steps(delay - 2);

        assertEquals(spent, light.getEndurance(), 0.0);

        fight.steps(2);

        assertTrue(light.getEndurance() > spent);

        final double before = light.getEndurance();
        fight.step();

        assertEquals(SWORD.getRest() * Fights.STEP, light.getEndurance() - before, PRECISION);

        fight.steps(600);

        assertEquals(Tuning.ENDURANCE, light.getEndurance(), 0.0);
    }

    /**
     * Test that a guard held stops the return of the endurance, and that a guard is not raised without any left.
     */
    @Test
    void testGuardStopsRest()
    {
        fight.attack(Side.LEFT, Zone.MID);
        fight.until(duel -> light.getMove() == Move.RECOVER);
        fight.guard(Side.LEFT, Zone.HIGH);
        fight.until(duel -> light.getMove() == Move.GUARD);
        final double spent = light.getEndurance();
        fight.steps(300);

        assertEquals(spent, light.getEndurance(), 0.0);
        assertEquals(1.0, light.getProgress(), 0.0);
        assertEquals(Zone.HIGH, light.getZone());

        fight.getIntent(Side.LEFT).setBlock(false);
        fight.step();

        assertEquals(Move.STAND, light.getMove());
    }

    /**
     * Test that a soldier with no endurance left cannot raise a guard, and can still walk and hop.
     */
    @Test
    void testNothingLeft()
    {
        light.block(Tuning.ENDURANCE / SWORD.getGuardCost() + 1.0, 0.0, false);
        fight.until(duel -> light.getMove() == Move.STAND);
        while (light.getEndurance() >= Tuning.GUARD_MIN)
        {
            light.deflect();
        }
        fight.guard(Side.LEFT, Zone.MID);
        fight.getIntent(Side.LEFT).setWalk(-1.0);
        fight.step();

        assertEquals(Move.WALK, light.getMove());

        fight.getIntent(Side.LEFT).setJump(true);
        fight.step();

        assertEquals(Move.JUMP, light.getMove());
    }

    /**
     * Test that an attack asked for at the end of another one starts after it, and one asked for too early does not.
     */
    @Test
    void testBuffer()
    {
        fight.attack(Side.LEFT, Zone.MID);
        fight.steps(5);
        fight.attack(Side.LEFT, Zone.HIGH);
        fight.until(duel -> light.getMove() == Move.STAND);

        assertEquals(1, light.getTechnique().getAttacks());

        fight.attack(Side.LEFT, Zone.MID);
        fight.until(duel -> light.getMove() == Move.RECOVER && light.getRemaining() < Tuning.BUFFER_TIME / 2.0);
        fight.attack(Side.LEFT, Zone.LOW);
        fight.until(duel -> light.getMove() != Move.RECOVER);

        assertEquals(Move.WINDUP, light.getMove());
        assertEquals(Zone.LOW, light.getZone());
        assertEquals(3, light.getTechnique().getAttacks());
    }

    /**
     * Test the walk: its speed forward and backward, slower with weight and behind a guard, and its steps.
     */
    @Test
    void testWalk()
    {
        fight.getIntent(Side.LEFT).setWalk(1.0);
        fight.getIntent(Side.RIGHT).setWalk(-1.0);
        fight.step();

        assertEquals(Move.WALK, light.getMove());
        assertEquals(-FAR / 2.0, light.getPreviousX(), PRECISION);
        assertEquals(SWORD.getSpeed() * Fights.STEP, light.getX() - light.getPreviousX(), PRECISION);
        assertEquals(HEAVY.getSpeed() * Fights.STEP, heavy.getPreviousX() - heavy.getX(), PRECISION);
        assertTrue(light.getStride() > 0.0);
        assertTrue(heavy.getStride() > 0.0);

        fight.getIntent(Side.LEFT).setWalk(-1.0);
        fight.step();

        assertEquals(SWORD.getBackSpeed() * Fights.STEP, light.getPreviousX() - light.getX(), PRECISION);

        fight.guard(Side.LEFT, Zone.MID);
        fight.step();

        assertEquals(SWORD.getBackSpeed() * Tuning.GUARD_PACE * Fights.STEP,
                     light.getPreviousX() - light.getX(),
                     PRECISION);

        fight.getIntent(Side.LEFT).clear();
        fight.forget();
        final double start = heavy.getX();
        fight.steps(60);
        final int expected = (int) ((start - heavy.getX()) / (Tuning.STRIDE / 2.0));

        assertEquals(Move.STAND, light.getMove());
        assertEquals(0, fight.count(EventKind.STEP, Side.LEFT));
        assertTrue(expected > 0);
        assertEquals(expected, fight.count(EventKind.STEP, Side.RIGHT), 1.0);
    }

    /**
     * Test the hop: its height, its time, lower with weight, along the walk, and no attack in the air.
     */
    @Test
    void testHop()
    {
        fight.getIntent(Side.LEFT).setJump(true);
        fight.getIntent(Side.LEFT).setWalk(-1.0);
        fight.getIntent(Side.RIGHT).setJump(true);
        fight.step();
        final double start = light.getX();
        double top = 0.0;
        double low = 0.0;
        int steps = 0;
        while (light.getMove() == Move.JUMP)
        {
            fight.attack(Side.LEFT, Zone.MID);
            fight.step();
            top = Math.max(top, light.getHeight());
            low = Math.max(low, heavy.getHeight());
            steps++;
            if (steps == 1)
            {
                assertTrue(light.getHeight() > light.getPreviousHeight());
            }
        }

        assertEquals(1, fight.count(EventKind.JUMP, Side.LEFT));
        assertEquals(1, fight.count(EventKind.LAND, Side.LEFT));
        assertEquals(0, light.getTechnique().getAttacks());
        assertEquals(0.6, top, 0.05);
        assertTrue(low < top && low > Tuning.LOW_CLEARANCE * 2.0, "low " + low);
        assertEquals(0.54, steps * Fights.STEP, 0.05);
        assertTrue(light.getX() < start - 0.5);
        assertEquals(0.0, light.getHeight(), 0.0);
    }

    /**
     * Test what a soldier tells of itself at the start of a fight.
     */
    @Test
    void testStart()
    {
        assertEquals(Side.LEFT, light.getSide());
        assertEquals(1, light.getFacing());
        assertEquals(-1, heavy.getFacing());
        assertEquals(SWORD, light.getLoadout());
        assertFalse(light.hasShield());
        assertTrue(light.isAlive());
        assertEquals(0.0, light.getDeathStrength(), 0.0);
        assertEquals(Tuning.HEALTH, light.getHealth(), 0.0);
        assertEquals(Tuning.ENDURANCE, light.getEndurance(), 0.0);
    }
}
