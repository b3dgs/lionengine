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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Test {@link Melee}: what a strike does to a soldier, to its guard and to another strike.
 */
final class MeleeTest
{
    /** Precision of a number. */
    private static final double PRECISION = 1.0e-6;
    /** A distance too small to matter in a fight, in meters. */
    private static final double HAIR = 0.01;
    /** Distance of an exchange, within the reach of every weapon. */
    private static final double NEAR = 1.2;
    /** Steps after which a guard raised no longer parries. */
    private static final int SETTLED = 20;
    /** Sword alone, no armor. */
    private static final Loadout SWORD = Loadout.of(Weapon.SWORD, false, ArmorGrade.NONE);
    /** Sword and shield, no armor. */
    private static final Loadout SHIELD = Loadout.of(Weapon.SWORD, true, ArmorGrade.NONE);
    /** Axe, no armor. */
    private static final Loadout AXE = Loadout.of(Weapon.AXE, false, ArmorGrade.NONE);
    /** Greatsword, no armor. */
    private static final Loadout GREATSWORD = Loadout.of(Weapon.GREATSWORD, false, ArmorGrade.NONE);
    /** Greataxe, no armor. */
    private static final Loadout GREATAXE = Loadout.of(Weapon.GREATAXE, false, ArmorGrade.NONE);

    /**
     * Raises a settled guard on the right, then attacks it from the left to the end of the strike.
     *
     * @param fight The fight.
     * @param attack The zone attacked.
     * @param guard The zone guarded.
     */
    private static void attackGuard(Fights fight, Zone attack, Zone guard)
    {
        fight.face(NEAR);
        fight.guard(Side.RIGHT, guard);
        fight.steps(SETTLED);
        fight.attack(Side.LEFT, attack);
        fight.until(EventKind.SWING);
    }

    /**
     * Raises a guard of the zone attacked some time before the strike.
     *
     * @param guard The loadout of the soldier that guards.
     * @param steps The steps between the guard and the strike.
     * @return The fight, after the strike.
     */
    private static Fights guardBefore(Loadout guard, int steps)
    {
        final Fights fight = new Fights(GREATSWORD, guard);
        fight.face(NEAR);
        fight.attack(Side.LEFT, Zone.MID);
        fight.step();
        fight.until(duel -> fight.getLeft().getRemaining() <= steps * Fights.STEP + PRECISION);
        fight.guard(Side.RIGHT, Zone.MID);
        fight.until(EventKind.SWING);
        return fight;
    }

    /**
     * Test that a hit lands at the reach of the weapon and not beyond.
     *
     * @param weapon The weapon.
     */
    @ParameterizedTest
    @EnumSource
    void testReach(Weapon weapon)
    {
        final Loadout loadout = Loadout.of(weapon, false, ArmorGrade.NONE);
        final Fights near = new Fights(loadout, SWORD);
        near.face(weapon.getReach());
        near.attack(Side.LEFT, Zone.MID);
        near.until(EventKind.HIT_FLESH);

        assertEquals(Tuning.HEALTH - weapon.getDamage(), near.getRight().getHealth(), PRECISION);
        assertEquals(Move.STAGGER, near.getRight().getMove());

        final Fights far = new Fights(loadout, SWORD);
        far.face(weapon.getReach() + HAIR);
        far.attack(Side.LEFT, Zone.MID);
        far.step();
        far.until(duel -> far.getLeft().getMove() == Move.STAND);

        assertEquals(1, far.count(EventKind.SWING));
        assertEquals(Tuning.HEALTH, far.getRight().getHealth(), 0.0);
    }

    /**
     * Test that a strike lands once, and tells its zone, its place and its strength.
     */
    @Test
    void testHitEvent()
    {
        final Fights fight = new Fights(GREATAXE, SWORD);
        fight.face(NEAR);
        fight.attack(Side.LEFT, Zone.HIGH);
        final DuelEvent event = fight.until(EventKind.HIT_FLESH);

        assertEquals(Side.RIGHT, event.getSide());
        assertEquals(Zone.HIGH, event.getZone());
        assertEquals(NEAR / 2.0, event.getX(), PRECISION);
        assertEquals(Zone.HIGH.getHeight(), event.getHeight(), PRECISION);
        assertEquals(1.0, event.getStrength(), PRECISION);

        fight.until(duel -> fight.getLeft().getMove() == Move.STAND);

        assertEquals(1, fight.count(EventKind.HIT_FLESH));
        assertEquals(Tuning.HEALTH - GREATAXE.getDamage(Zone.HIGH), fight.getRight().getHealth(), PRECISION);
    }

    /**
     * Test that a hit pushes back, farther with a stronger weapon.
     */
    @Test
    void testPush()
    {
        final Fights light = new Fights(SWORD, SWORD);
        light.face(NEAR);
        light.attack(Side.LEFT, Zone.MID);
        light.steps(60);
        final Fights hard = new Fights(GREATAXE, SWORD);
        hard.face(NEAR);
        hard.attack(Side.LEFT, Zone.MID);
        hard.steps(60);

        assertTrue(light.getRight().getX() > NEAR / 2.0 + Tuning.PUSH);
        assertTrue(hard.getRight().getX() > light.getRight().getX() + HAIR);
    }

    /**
     * Test that armor takes its share of the damage and gives its sound to the hit.
     *
     * @param grade The grade.
     * @param kind The kind of the hit.
     */
    @ParameterizedTest
    @CsvSource({"NONE, HIT_FLESH", "LEATHER, HIT_LEATHER", "PLATE, HIT_PLATE"})
    void testArmor(ArmorGrade grade, EventKind kind)
    {
        final Fights fight = new Fights(SWORD, SWORD.withArmor(ArmorSlot.GREAVES, grade));
        fight.face(NEAR);
        fight.attack(Side.LEFT, Zone.LOW);
        fight.until(kind);

        assertEquals(Tuning.HEALTH - SWORD.getDamage(Zone.LOW) * (1.0 - grade.getProtection()),
                     fight.getRight().getHealth(),
                     PRECISION);
    }

    /**
     * Test that a guard stops its zone and not the others.
     *
     * @param attack The zone attacked.
     */
    @ParameterizedTest
    @EnumSource
    void testGuardZone(Zone attack)
    {
        for (final Zone guard : Zone.values())
        {
            final Fights fight = new Fights(SWORD, SHIELD);
            attackGuard(fight, attack, guard);

            assertEquals(attack == guard ? 1 : 0, fight.count(EventKind.BLOCK_SHIELD, Side.RIGHT));
            assertEquals(attack == guard ? 0 : 1, fight.count(EventKind.HIT_FLESH, Side.RIGHT));
            assertEquals(attack == guard, fight.getRight().getHealth() >= Tuning.HEALTH);
        }
    }

    /**
     * Test what a blocked blow costs: all of it to the endurance with a shield, a part to the health without.
     */
    @Test
    void testBlockCost()
    {
        for (final Loadout guard : new Loadout[] {SHIELD, SWORD, GREATSWORD})
        {
            final Fights fight = new Fights(SWORD, guard);
            attackGuard(fight, Zone.MID, Zone.MID);
            final double damage = SWORD.getDamage(Zone.MID);

            assertEquals(Tuning.ENDURANCE - damage * guard.getGuardCost(), fight.getRight().getEndurance(), PRECISION);
            assertEquals(Tuning.HEALTH - damage * guard.getGuardLeak(), fight.getRight().getHealth(), PRECISION);
            assertEquals(guard.shield() ? 0 : 1, fight.count(EventKind.BLOCK_WEAPON));
            assertEquals(Move.GUARD, fight.getRight().getMove());
        }
    }

    /**
     * Test the time of a parry: a guard raised just before the strike, longer with a shield than without.
     */
    @Test
    void testParryWindow()
    {
        final int shield = (int) Math.round(Tuning.SHIELD_PARRY / Fights.STEP);
        final int weapon = (int) (Tuning.WEAPON_PARRY / Fights.STEP);

        assertEquals(1, guardBefore(SHIELD, shield).count(EventKind.PARRY, Side.RIGHT));
        assertEquals(1, guardBefore(SHIELD, shield + 1).count(EventKind.BLOCK_SHIELD, Side.RIGHT));
        assertEquals(1, guardBefore(SWORD, weapon).count(EventKind.PARRY, Side.RIGHT));
        assertEquals(1, guardBefore(SWORD, shield).count(EventKind.BLOCK_WEAPON, Side.RIGHT));
    }

    /**
     * Test that a parry costs next to nothing and opens the attacker to a stronger counter.
     */
    @Test
    void testParryCounter()
    {
        final Fights fight = guardBefore(SHIELD, 2);

        assertEquals(Move.PARRIED, fight.getLeft().getMove());
        assertEquals(Tuning.HEALTH, fight.getRight().getHealth(), 0.0);
        assertEquals(Tuning.ENDURANCE - Tuning.PARRY_COST, fight.getRight().getEndurance(), PRECISION);
        assertEquals(Tuning.SHIELD, fight.getRight().getShield(), 0.0);

        fight.getIntent(Side.RIGHT).setBlock(false);
        fight.attack(Side.RIGHT, Zone.MID);
        fight.until(EventKind.HIT_FLESH);

        assertEquals(Tuning.HEALTH - SHIELD.getDamage(Zone.MID) * Tuning.OPEN_DAMAGE * Tuning.COUNTER_POWER,
                     fight.getLeft().getHealth(),
                     PRECISION);
    }

    /**
     * Test that a guard raised again at once only blocks: tapping the guard is no parry.
     */
    @Test
    void testParryPause()
    {
        final Fights fight = new Fights(GREATSWORD, SHIELD);
        fight.face(NEAR);
        fight.attack(Side.LEFT, Zone.MID);
        fight.guard(Side.RIGHT, Zone.MID);
        fight.steps(8);
        fight.getIntent(Side.RIGHT).setBlock(false);
        fight.until(duel -> fight.getLeft().getRemaining() <= 2 * Fights.STEP + PRECISION);
        fight.guard(Side.RIGHT, Zone.MID);
        fight.until(EventKind.SWING);

        assertEquals(0, fight.count(EventKind.PARRY));
        assertEquals(1, fight.count(EventKind.BLOCK_SHIELD));
    }

    /**
     * Test that a shield splinters after enough damage, twice as fast under an axe, and that the soldier then guards
     * with its weapon alone.
     */
    @Test
    void testShieldBreaks()
    {
        final int sword = blocksToBreak(SWORD.withWeapon(Weapon.GREATSWORD));
        final int axe = blocksToBreak(AXE);

        assertEquals((int) Math.ceil(Tuning.SHIELD / Weapon.GREATSWORD.getDamage()), sword);
        assertEquals((int) Math.ceil(Tuning.SHIELD / (Weapon.AXE.getDamage() * Tuning.AXE_ON_SHIELD)), axe);
    }

    /**
     * Counts the blows a shield stops, the last one included.
     *
     * @param attacker The loadout of the attacker.
     * @return The number of blows.
     */
    private static int blocksToBreak(Loadout attacker)
    {
        final Fights fight = new Fights(attacker, SHIELD.withArmor(ArmorSlot.GAUNTLETS, ArmorGrade.PLATE));
        while (fight.getRight().hasShield())
        {
            attackGuard(fight, Zone.MID, Zone.MID);
            fight.until(duel -> fight.getLeft().getEndurance() >= Tuning.ENDURANCE);
        }

        assertEquals(1, fight.count(EventKind.SHIELD_BROKEN, Side.RIGHT));
        assertEquals(Tuning.HEALTH, fight.getRight().getHealth(), 0.0);
        final int blocks = fight.count(EventKind.BLOCK_SHIELD);
        fight.getIntent(Side.RIGHT).setBlock(false);
        fight.until(duel -> fight.getRight().getEndurance() >= Tuning.ENDURANCE);
        attackGuard(fight, Zone.MID, Zone.MID);

        assertEquals(1, fight.count(EventKind.BLOCK_WEAPON));
        assertTrue(fight.getRight().getHealth() < Tuning.HEALTH);
        assertEquals(0.0, fight.getRight().getShield(), 0.0);
        return blocks;
    }

    /**
     * Test that a blow that costs more than the endurance left breaks the guard, and that the exhausted soldier can
     * only drag its feet for a moment, open to a stronger hit.
     */
    @Test
    void testGuardBreaks()
    {
        final Fights fight = new Fights(GREATAXE, SWORD);
        while (fight.count(EventKind.GUARD_BROKEN) == 0)
        {
            fight.until(duel -> fight.getLeft().getMove() == Move.STAND
                                && fight.getLeft().getEndurance() >= GREATAXE.getAttackCost(Zone.MID));
            attackGuard(fight, Zone.MID, Zone.MID);
        }
        final Soldier right = fight.getRight();

        assertEquals(1, fight.count(EventKind.GUARD_BROKEN, Side.RIGHT));
        assertEquals(Move.EXHAUSTED, right.getMove());
        assertEquals(0.0, right.getEndurance(), 0.0);

        fight.attack(Side.RIGHT, Zone.LOW);
        fight.getIntent(Side.RIGHT).setWalk(1.0);
        final double place = right.getX();
        final int time = (int) Math.round(Tuning.EXHAUSTED_TIME / Fights.STEP);
        fight.steps(time - 1);

        assertEquals(Move.EXHAUSTED, right.getMove());
        assertEquals(0, fight.count(EventKind.SWING, Side.RIGHT));
        assertTrue(right.getX() > place);

        fight.step();

        assertTrue(right.getMove().isFree());
        assertTrue(right.getEndurance() > 0.0);
    }

    /**
     * Test that two strikes of the same zone clash, and throw both soldiers back unhurt.
     *
     * @param delay The steps between the two attacks.
     * @param clashes The clashes expected.
     */
    @ParameterizedTest
    @CsvSource({"0, 1", "3, 1", "7, 0"})
    void testClash(int delay, int clashes)
    {
        final Fights fight = new Fights(SWORD, SWORD);
        fight.face(NEAR);
        fight.attack(Side.LEFT, Zone.MID);
        fight.steps(delay);
        fight.attack(Side.RIGHT, Zone.MID);
        fight.until(EventKind.SWING);

        assertEquals(clashes, fight.count(EventKind.CLASH));
        assertEquals(1 - clashes, fight.count(EventKind.HIT_FLESH));
        fight.steps(10);

        assertEquals(Move.STAGGER, fight.getRight().getMove());
        assertEquals(clashes == 0, fight.getRight().getHealth() < Tuning.HEALTH);
        assertTrue(fight.getRight().getX() > NEAR / 2.0);
        assertEquals(clashes > 0, fight.getLeft().getX() < -NEAR / 2.0);
    }

    /**
     * Test that a clash belongs to no side and happens between the soldiers.
     */
    @Test
    void testClashEvent()
    {
        final Fights fight = new Fights(SWORD, SWORD);
        fight.face(NEAR);
        fight.attack(Side.LEFT, Zone.HIGH);
        fight.attack(Side.RIGHT, Zone.HIGH);
        final DuelEvent event = fight.until(EventKind.CLASH);

        assertNull(event.getSide());
        assertEquals(Zone.HIGH, event.getZone());
        assertEquals(0.0, event.getX(), PRECISION);
    }

    /**
     * Test that two strikes of different zones in the same step both land.
     */
    @Test
    void testTrade()
    {
        final Fights fight = new Fights(SWORD, GREATSWORD);
        fight.face(NEAR);
        fight.strikeTogether(Side.RIGHT, Zone.LOW, Zone.MID);

        assertEquals(1, fight.count(EventKind.HIT_FLESH, Side.LEFT));
        assertEquals(1, fight.count(EventKind.HIT_FLESH, Side.RIGHT));
    }

    /**
     * Test that a hop passes over a down attack, and over no other.
     *
     * @param zone The zone attacked.
     */
    @ParameterizedTest
    @EnumSource
    void testHop(Zone zone)
    {
        final Fights fight = new Fights(SWORD, SWORD);
        fight.face(NEAR);
        fight.attack(Side.LEFT, zone);
        fight.steps(4);
        fight.getIntent(Side.RIGHT).setJump(true);
        fight.until(EventKind.LAND);

        assertEquals(1, fight.count(EventKind.SWING, Side.LEFT));
        assertEquals(zone == Zone.LOW ? 0 : 1, fight.count(EventKind.HIT_FLESH, Side.RIGHT));
    }

    /**
     * Test that a hit in the air lands the soldier staggering, not hopping.
     */
    @Test
    void testHitInTheAir()
    {
        final Fights fight = new Fights(GREATAXE, SWORD);
        fight.face(NEAR);
        fight.attack(Side.LEFT, Zone.MID);
        fight.steps(8);
        fight.getIntent(Side.RIGHT).setJump(true);
        fight.until(EventKind.HIT_FLESH);

        assertTrue(fight.getRight().getHeight() > 0.0);

        fight.until(EventKind.LAND);

        assertEquals(Move.STAGGER, fight.getRight().getMove());
        assertEquals(0.0, fight.getRight().getHeight(), 0.0);
    }

    /**
     * Test that the soldiers never pass through each other nor out of the arena, whoever pushes.
     */
    @Test
    void testBodies()
    {
        final Fights fight = new Fights(SWORD, GREATAXE);
        final double limit = Tuning.ARENA_HALF - Tuning.BODY_HALF;
        fight.getIntent(Side.LEFT).setWalk(1.0);
        for (int i = 0; i < 600; i++)
        {
            fight.step();

            assertTrue(fight.getRight().getX() - fight.getLeft().getX() >= Tuning.BODY - PRECISION);
        }

        assertEquals(limit, fight.getRight().getX(), PRECISION);
        assertEquals(limit - Tuning.BODY, fight.getLeft().getX(), PRECISION);

        fight.getIntent(Side.LEFT).setWalk(0.0);
        fight.getIntent(Side.RIGHT).setWalk(-1.0);
        fight.steps(900);

        assertEquals(-limit, fight.getLeft().getX(), PRECISION);
        assertEquals(-limit + Tuning.BODY, fight.getRight().getX(), PRECISION);
    }

    /**
     * Test the blow that kills: its zone and its strength stay readable on the soldier, who falls to the ground.
     *
     * @param zone The zone.
     */
    @ParameterizedTest
    @EnumSource
    void testDeath(Zone zone)
    {
        final Fights fight = new Fights(GREATAXE, SWORD);
        while (fight.getRight().isAlive())
        {
            fight.face(NEAR);
            fight.attack(Side.LEFT, zone);
            fight.steps(120);
        }
        final Soldier right = fight.getRight();

        assertEquals(1, fight.count(EventKind.DEATH, Side.RIGHT));
        assertEquals(0.0, right.getHealth(), 0.0);
        assertEquals(zone, right.getZone());
        assertEquals(Math.min(1.0, GREATAXE.getDamage(zone) / Tuning.FULL_DAMAGE), right.getDeathStrength(), PRECISION);
        assertEquals(Move.FALL, right.getMove());

        fight.steps(60);

        assertEquals(1, fight.count(EventKind.FALL, Side.RIGHT));
        assertEquals(1.0, right.getProgress(), 0.0);
        assertFalse(right.isAlive());
    }

    /**
     * Test that the part of a blow that passes a guard can kill, in the zone of the guard.
     */
    @Test
    void testDeathBehindGuard()
    {
        final Fights fight = new Fights(GREATAXE, SWORD.withArmor(ArmorSlot.GAUNTLETS, ArmorGrade.NONE));
        for (int i = 0; i < 2; i++)
        {
            fight.face(NEAR);
            fight.attack(Side.LEFT, Zone.MID);
            fight.until(EventKind.HIT_FLESH);
            fight.steps(180);
        }

        attackGuard(fight, Zone.MID, Zone.MID);

        assertEquals(1, fight.count(EventKind.BLOCK_WEAPON));
        assertEquals(1, fight.count(EventKind.DEATH, Side.RIGHT));
        assertEquals(Move.FALL, fight.getRight().getMove());
    }
}
