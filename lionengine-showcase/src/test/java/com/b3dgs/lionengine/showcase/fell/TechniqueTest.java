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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Test {@link Technique} and {@link Combo} through scripted duels: the sequences that lead to a special attack, what
 * each special attack does, and the counterattack.
 */
final class TechniqueTest
{
    /** Precision of a number. */
    private static final double PRECISION = 1.0e-6;
    /** Distance of an exchange, within the reach of every weapon. */
    private static final double NEAR = 1.2;
    /** Distance no weapon reaches from. */
    private static final double FAR = 6.0;
    /** Steps after which a guard raised no longer parries. */
    private static final int SETTLED = 20;
    /** Sword alone, no armor. */
    private static final Loadout SWORD = Loadout.of(Weapon.SWORD, false, ArmorGrade.NONE);
    /** Sword and shield, no armor. */
    private static final Loadout SHIELD = Loadout.of(Weapon.SWORD, true, ArmorGrade.NONE);

    /**
     * Returns the feat of a kind of the last step.
     *
     * @param fight The fight.
     * @param kind The kind.
     * @return The feat, {@code null} if the step has none.
     */
    private static Feat find(Fights fight, FeatKind kind)
    {
        Feat found = null;
        for (int i = 0; i < fight.getDuel().getFeatCount(); i++)
        {
            final Feat feat = fight.getDuel().getFeat(i);
            found = feat.getKind() == kind ? feat : found;
        }
        return found;
    }

    /**
     * Advances a fight until a feat, at least one step.
     *
     * @param fight The fight.
     * @param kind The kind.
     * @return The feat.
     */
    private static Feat until(Fights fight, FeatKind kind)
    {
        fight.step();
        fight.until(duel -> find(fight, kind) != null);
        return find(fight, kind);
    }

    /**
     * Has the left soldier land a blow on the right one, from its distance.
     *
     * @param fight The fight.
     * @param zone The zone.
     */
    private static void land(Fights fight, Zone zone)
    {
        fight.face(NEAR);
        fight.attack(Side.LEFT, zone);
        fight.until(EventKind.SWING);
    }

    /**
     * Has the left soldier land the first two blows of a combination.
     *
     * @param loadout The loadout of the left soldier.
     * @param other The loadout of the right soldier.
     * @param combo The combination.
     * @return The fight, in the step of the second blow.
     */
    private static Fights prepare(Loadout loadout, Loadout other, Combo combo)
    {
        final Fights fight = new Fights(loadout, other);
        land(fight, combo.getZone(0));
        fight.until(duel -> fight.getLeft().getMove() == Move.STAND);
        land(fight, combo.getZone(1));
        return fight;
    }

    /**
     * Starts the special attack of a combination ready.
     *
     * @param fight The fight.
     * @param combo The combination.
     */
    private static void finish(Fights fight, Combo combo)
    {
        fight.face(NEAR);
        fight.attack(Side.LEFT, combo.getZone(2));
        until(fight, FeatKind.SPECIAL_START);
    }

    /**
     * Has the right soldier block a blow of the left one, its guard no longer a parry.
     *
     * @param fight The fight.
     */
    private static void block(Fights fight)
    {
        fight.face(NEAR);
        fight.guard(Side.RIGHT, Zone.MID);
        fight.steps(SETTLED);
        fight.attack(Side.LEFT, Zone.MID);
        fight.until(EventKind.SWING);
        fight.getIntent(Side.RIGHT).setBlock(false);
    }

    /**
     * Test that no two combinations start alike, so that the third zone is always known.
     */
    @Test
    void testDistinct()
    {
        final Set<String> starts = new HashSet<>();
        for (final Combo combo : Combo.values())
        {
            assertTrue(starts.add(combo.getZone(0).name() + combo.getZone(1).name()), combo.name());
            assertThrows(IndexOutOfBoundsException.class, () -> combo.getZone(Combo.LENGTH));
        }
    }

    /**
     * Test a combination from its first blow to the end of its special attack, with every weapon.
     *
     * @param combo The combination.
     */
    @ParameterizedTest
    @EnumSource
    void testCombo(Combo combo)
    {
        for (final Weapon weapon : Weapon.values())
        {
            final Loadout loadout = Loadout.of(weapon, false, ArmorGrade.NONE);
            final Zone zone = combo.getZone(2);
            final Fights fight = new Fights(loadout, Loadout.of(Weapon.SWORD, false, ArmorGrade.PLATE));
            final Soldier left = fight.getLeft();
            final Technique technique = left.getTechnique();
            land(fight, combo.getZone(0));

            assertEquals(1, technique.getProgress(combo));
            assertNull(technique.getReady());

            fight.until(duel -> left.getMove() == Move.STAND);
            land(fight, combo.getZone(1));

            final Feat ready = find(fight, FeatKind.COMBO_READY);
            assertSame(combo, ready.getCombo());
            assertEquals(zone, ready.getZone());
            assertEquals(Side.LEFT, ready.getSide());
            assertEquals(2, technique.getProgress(combo));
            assertSame(combo, technique.getReady());
            assertEquals(Tuning.COMBO_WINDOW, technique.getTimeLeft(), PRECISION);

            fight.until(duel -> left.getMove() == Move.RECOVER);
            final double endurance = left.getEndurance();
            fight.face(NEAR);
            fight.attack(Side.LEFT, zone);
            fight.step();

            assertSame(combo, find(fight, FeatKind.SPECIAL_START).getCombo());
            assertSame(combo, technique.getSpecial());
            assertFalse(technique.isCounter());
            assertEquals(Move.WINDUP, left.getMove());
            assertEquals(endurance - loadout.getAttackCost(zone) * combo.getEffort(), left.getEndurance(), PRECISION);

            fight.steps(1);
            assertEquals(Fights.STEP / (loadout.getWindup(zone) * combo.getTempo()), left.getProgress(), PRECISION);
            final double health = fight.getRight().getHealth();
            final Feat landed = until(fight, FeatKind.SPECIAL_LANDED);

            assertSame(combo, landed.getCombo());
            assertEquals(Side.LEFT, landed.getSide());
            assertEquals(zone.getHeight(), landed.getHeight(), PRECISION);
            assertEquals(fight.getRight().getX(), landed.getX(), 0.1);
            assertTrue(landed.getStrength() > 0.0);
            assertEquals(Math.max(0.0,
                                  health - loadout.getDamage(zone) * combo.getPower()
                                           * (1.0 - ArmorGrade.PLATE.getProtection())),
                         fight.getRight().getHealth(),
                         PRECISION);
            assertEquals(0, technique.getLanded());

            assertEquals(1.0, until(fight, FeatKind.SPECIAL_END).getStrength(), 0.0);
            assertNull(technique.getSpecial());
        }
    }

    /**
     * Test that a blow stopped by a guard goes on with a sequence, and one that is parried ends it.
     */
    @Test
    void testBlockedAndParried()
    {
        final Fights fight = new Fights(SWORD, SHIELD);
        block(fight);

        assertEquals(1, fight.getLeft().getTechnique().getLanded());

        fight.until(duel -> fight.getLeft().getMove() == Move.STAND);
        fight.face(NEAR);
        fight.attack(Side.LEFT, Zone.LOW);
        fight.step();
        fight.until(duel -> fight.getLeft().getRemaining() <= 2 * Fights.STEP + PRECISION);
        fight.guard(Side.RIGHT, Zone.LOW);
        fight.until(EventKind.PARRY);

        assertEquals(0, fight.getLeft().getTechnique().getLanded());
        assertNull(fight.getLeft().getTechnique().getReady());
    }

    /**
     * Test that a miss, a clash, a hit taken and the time each end a sequence.
     */
    @Test
    void testBroken()
    {
        final Fights fight = prepare(SWORD, SWORD, Combo.LUNGE);
        final Technique technique = fight.getLeft().getTechnique();
        fight.until(duel -> fight.getLeft().getMove() == Move.STAND);
        fight.steps(Fights.count(Tuning.COMBO_WINDOW) - 2);

        assertSame(Combo.LUNGE, technique.getReady());
        assertTrue(technique.getTimeLeft() < 3.0 * Fights.STEP);

        fight.steps(2);

        assertNull(technique.getReady());
        assertEquals(0.0, technique.getTimeLeft(), 0.0);

        fight.steps(120);
        land(fight, Zone.MID);
        fight.until(duel -> fight.getLeft().getMove() == Move.STAND);

        assertEquals(1, technique.getLanded());

        fight.face(FAR);
        fight.attack(Side.LEFT, Zone.LOW);
        fight.until(EventKind.SWING);
        fight.until(duel -> fight.getLeft().getMove() == Move.RECOVER);

        assertEquals(0, technique.getLanded());

        fight.steps(120);
        land(fight, Zone.MID);
        fight.until(duel -> fight.getLeft().getMove() == Move.STAND);
        fight.face(NEAR);
        fight.attack(Side.RIGHT, Zone.LOW);
        fight.until(EventKind.HIT_FLESH);

        assertEquals(0, technique.getLanded());
    }

    /**
     * Test that two blows of the same step end the sequences of both soldiers.
     */
    @Test
    void testTrade()
    {
        final Fights fight = new Fights(SWORD, SWORD);
        fight.face(NEAR);
        fight.strikeTogether(Side.RIGHT, Zone.MID, Zone.LOW);

        assertEquals(2, fight.count(EventKind.HIT_FLESH));
        assertEquals(0, fight.getLeft().getTechnique().getLanded());
        assertEquals(0, fight.getRight().getTechnique().getLanded());
    }

    /**
     * Test what is told of the blows landed: a third one that ends no combination leaves the last two.
     */
    @Test
    void testLanded()
    {
        final Fights fight = prepare(SWORD, Loadout.of(Weapon.SWORD, false, ArmorGrade.PLATE), Combo.SCYTHE);
        final Technique technique = fight.getLeft().getTechnique();

        assertEquals(Zone.HIGH, technique.getLandedZone(0));
        assertEquals(Zone.MID, technique.getLandedZone(1));
        assertThrows(IndexOutOfBoundsException.class, () -> technique.getLandedZone(2));
        assertThrows(IndexOutOfBoundsException.class, () -> technique.getLandedZone(-1));
        final Duel duel = fight.getDuel();
        assertThrows(IndexOutOfBoundsException.class, () -> duel.getFeat(EventList.MAX_FEATS));

        fight.until(state -> fight.getLeft().getMove() == Move.STAND);
        land(fight, Zone.HIGH);

        assertEquals(2, technique.getLanded());
        assertEquals(Zone.MID, technique.getLandedZone(0));
        assertEquals(Zone.HIGH, technique.getLandedZone(1));
        assertEquals(1, technique.getProgress(Combo.SCYTHE));
        assertEquals(0, technique.getProgress(Combo.SPLITTER));
        assertNull(technique.getReady());
    }

    /**
     * Test that a special attack starts as soon as the second blow is over, and that a plain one waits.
     */
    @Test
    void testCutsRecovery()
    {
        final Fights special = prepare(SWORD, SWORD, Combo.SCYTHE);
        special.until(duel -> special.getLeft().getMove() == Move.RECOVER);
        special.attack(Side.LEFT, Zone.LOW);
        special.step();

        assertEquals(Move.WINDUP, special.getLeft().getMove());

        final Fights plain = prepare(SWORD, SWORD, Combo.SCYTHE);
        plain.until(duel -> plain.getLeft().getMove() == Move.RECOVER);
        plain.attack(Side.LEFT, Zone.HIGH);
        plain.step();

        assertEquals(Move.RECOVER, plain.getLeft().getMove());
    }

    /**
     * Test that a combination ends by a plain attack without the endurance of its special one.
     */
    @Test
    void testTired()
    {
        final Fights fight = prepare(SWORD, SWORD, Combo.SCYTHE);
        final Soldier left = fight.getLeft();
        fight.until(duel -> left.getMove() == Move.STAND);
        final double cost = SWORD.getAttackCost(Zone.LOW);
        left.tire(left.getEndurance() - cost * (1.0 + Combo.SCYTHE.getEffort()) / 2.0);
        fight.attack(Side.LEFT, Zone.LOW);
        fight.step();

        assertEquals(Move.WINDUP, left.getMove());
        assertNull(left.getTechnique().getSpecial());
        assertEquals(0, fight.getDuel().getFeatCount());
        assertEquals(1.0, left.getTechnique().getTempo(), 0.0);
    }

    /**
     * Test that the sweep leaves its target staggering for long, and that a hop passes over it.
     */
    @Test
    void testScythe()
    {
        final Fights hit = prepare(SWORD, SWORD, Combo.SCYTHE);
        finish(hit, Combo.SCYTHE);
        until(hit, FeatKind.SPECIAL_LANDED);

        assertEquals(Move.STAGGER, hit.getRight().getMove());
        assertTrue(hit.getRight().getRemaining() > Tuning.STAGGER_TIME + Tuning.SCYTHE_DAZE);

        final Fights over = prepare(SWORD, SWORD, Combo.SCYTHE);
        over.until(duel -> over.getLeft().getMove() == Move.STAND && over.getRight().getMove() == Move.STAND);
        finish(over, Combo.SCYTHE);
        over.steps(3);
        over.getIntent(Side.RIGHT).setJump(true);
        final double health = over.getRight().getHealth();

        assertEquals(0.0, until(over, FeatKind.SPECIAL_END).getStrength(), 0.0);
        assertEquals(health, over.getRight().getHealth(), 0.0);
    }

    /**
     * Test that the rising blow breaks a guard of its zone, and that a parry stops it.
     *
     * @param steps The steps of the guard before the blow.
     * @param broken The guards broken.
     */
    @ParameterizedTest
    @CsvSource({"14, 1", "3, 0"})
    void testSplitter(int steps, int broken)
    {
        final Fights fight = prepare(Loadout.of(Weapon.GREATSWORD, false, ArmorGrade.NONE), SHIELD, Combo.SPLITTER);
        fight.until(duel -> fight.getRight().getMove() == Move.STAND);
        finish(fight, Combo.SPLITTER);
        fight.until(duel -> fight.getLeft().getRemaining() <= steps * Fights.STEP + PRECISION);
        fight.guard(Side.RIGHT, Zone.HIGH);
        fight.until(EventKind.SWING);

        assertEquals(broken, fight.count(EventKind.GUARD_BROKEN, Side.RIGHT));
        assertEquals(1 - broken, fight.count(EventKind.PARRY, Side.RIGHT));
        assertEquals(broken > 0 ? Move.EXHAUSTED : Move.GUARD, fight.getRight().getMove());
        assertEquals(broken > 0, find(fight, FeatKind.SPECIAL_LANDED) != null);
        assertFalse(fight.getRight().getTechnique().isCounterReady() && broken > 0);
        assertEquals((double) broken, until(fight, FeatKind.SPECIAL_END).getStrength(), 0.0);
    }

    /**
     * Test that the thrust lands from farther than the reach of the weapon.
     */
    @Test
    void testLunge()
    {
        final Fights fight = prepare(SWORD, SWORD, Combo.LUNGE);
        fight.until(duel -> fight.getLeft().getMove() == Move.STAND && fight.getRight().getMove() == Move.STAND);
        fight.face(SWORD.getReach() + Tuning.LUNGE_ADVANCE / 2.0);
        fight.attack(Side.LEFT, Zone.MID);

        assertNotNull(until(fight, FeatKind.SPECIAL_LANDED));
    }

    /**
     * Test that the crushing blow takes the breath of a soldier, on its body and on its guard.
     */
    @Test
    void testCrusher()
    {
        final Fights hit = prepare(SWORD, SHIELD, Combo.CRUSHER);
        finish(hit, Combo.CRUSHER);
        until(hit, FeatKind.SPECIAL_LANDED);

        assertEquals(Tuning.ENDURANCE - Tuning.CRUSHER_DRAIN, hit.getRight().getEndurance(), PRECISION);

        final Fights guarded = prepare(SWORD, SHIELD, Combo.CRUSHER);
        guarded.until(duel -> guarded.getRight().getMove() == Move.STAND);
        guarded.guard(Side.RIGHT, Zone.HIGH);
        guarded.steps(SETTLED / 2);
        finish(guarded, Combo.CRUSHER);
        until(guarded, FeatKind.SPECIAL_LANDED);
        final double damage = SWORD.getDamage(Zone.HIGH) * Combo.CRUSHER.getPower();

        assertEquals(1, guarded.count(EventKind.BLOCK_SHIELD));
        assertEquals(Tuning.ENDURANCE - damage * SHIELD.getGuardCost() - Tuning.CRUSHER_DRAIN,
                     guarded.getRight().getEndurance(),
                     PRECISION);
    }

    /**
     * Test that a hit stops a special attack, whose end is told.
     */
    @Test
    void testSpecialStopped()
    {
        final Fights fight = prepare(Loadout.of(Weapon.GREATAXE, false, ArmorGrade.NONE),
                                     Loadout.of(Weapon.SWORD, false, ArmorGrade.PLATE),
                                     Combo.CRUSHER);
        fight.until(duel -> fight.getLeft().getMove() == Move.STAND && fight.getRight().getMove() == Move.STAND);
        finish(fight, Combo.CRUSHER);
        fight.attack(Side.RIGHT, Zone.LOW);
        fight.until(EventKind.HIT_FLESH);

        assertEquals(Move.STAGGER, fight.getLeft().getMove());
        assertNull(fight.getLeft().getTechnique().getSpecial());

        fight.step();

        assertEquals(0.0, find(fight, FeatKind.SPECIAL_END).getStrength(), 0.0);
    }

    /**
     * Test the counterattack after a block: it is faster and stronger, and gives endurance back when it lands.
     */
    @Test
    void testCounter()
    {
        final Fights fight = new Fights(SWORD, SHIELD);
        block(fight);
        final Soldier right = fight.getRight();

        assertTrue(right.getTechnique().isCounterReady());
        assertEquals(1.0, right.getTechnique().getCounterShare(), PRECISION);

        fight.steps(Fights.count(Tuning.GUARD_STUN) - 2);
        fight.attack(Side.RIGHT, Zone.HIGH);
        final Feat start = until(fight, FeatKind.COUNTER_START);

        assertEquals(Side.RIGHT, start.getSide());
        assertEquals(Zone.HIGH, start.getZone());
        assertNull(start.getCombo());
        assertTrue(right.getTechnique().isCounter());
        assertFalse(right.getTechnique().isCounterReady());
        assertEquals(Tuning.COUNTER_TEMPO, right.getTechnique().getTempo(), 0.0);

        final double endurance = right.getEndurance();
        fight.face(NEAR);
        fight.steps(1);

        assertEquals(Fights.STEP / (SHIELD.getWindup(Zone.HIGH) * Tuning.COUNTER_TEMPO),
                     right.getProgress(),
                     PRECISION);

        final Feat landed = until(fight, FeatKind.COUNTER_LANDED);

        assertEquals(Side.RIGHT, landed.getSide());
        assertEquals(fight.getLeft().getX(), landed.getX(), 0.1);
        assertEquals(endurance + Tuning.COUNTER_GAIN, right.getEndurance(), PRECISION);
        assertEquals(Tuning.HEALTH - SHIELD.getDamage(Zone.HIGH) * Tuning.COUNTER_POWER,
                     fight.getLeft().getHealth(),
                     PRECISION);
        assertEquals(1, right.getTechnique().getLanded());
    }

    /**
     * Test that an attack after the moment for a counterattack is a plain one.
     */
    @Test
    void testCounterTooLate()
    {
        final Fights fight = new Fights(SWORD, SHIELD);
        block(fight);
        fight.steps(Fights.count(Tuning.COUNTER_WINDOW));

        assertFalse(fight.getRight().getTechnique().isCounterReady());
        assertEquals(0.0, fight.getRight().getTechnique().getCounterShare(), PRECISION);

        fight.attack(Side.RIGHT, Zone.MID);
        fight.steps(2);

        assertEquals(Move.WINDUP, fight.getRight().getMove());
        assertFalse(fight.getRight().getTechnique().isCounter());
    }

    /**
     * Test that a parry gives a longer moment than a block, free from its first step.
     */
    @Test
    void testCounterAfterParry()
    {
        final Fights fight = new Fights(SWORD, SHIELD);
        fight.face(NEAR);
        fight.attack(Side.LEFT, Zone.MID);
        fight.steps(8);
        fight.guard(Side.RIGHT, Zone.MID);
        fight.until(EventKind.PARRY);
        fight.getIntent(Side.RIGHT).setBlock(false);
        fight.steps(Fights.count(Tuning.COUNTER_WINDOW) + 2);

        assertTrue(fight.getRight().getTechnique().isCounterReady());

        fight.attack(Side.RIGHT, Zone.LOW);
        fight.step();

        assertTrue(fight.getRight().getTechnique().isCounter());
    }

    /**
     * Test that a counterattack that misses gives nothing back, and that a hit taken ends the moment for one.
     */
    @Test
    void testCounterMissed()
    {
        final Fights fight = new Fights(SWORD, SHIELD);
        block(fight);
        fight.steps(Fights.count(Tuning.GUARD_STUN));
        fight.attack(Side.RIGHT, Zone.MID);
        until(fight, FeatKind.COUNTER_START);
        final double endurance = fight.getRight().getEndurance();
        fight.face(FAR);
        fight.until(duel -> fight.getRight().getMove() == Move.RECOVER);

        assertEquals(endurance, fight.getRight().getEndurance(), 0.0);

        final Fights hurt = new Fights(SWORD, SHIELD);
        block(hurt);
        hurt.getRight().hurt(Zone.MID, 1.0, 0.0, 0.0);

        assertFalse(hurt.getRight().getTechnique().isCounterReady());
    }
}
