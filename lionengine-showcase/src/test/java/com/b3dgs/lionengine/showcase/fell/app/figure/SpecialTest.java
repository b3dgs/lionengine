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
package com.b3dgs.lionengine.showcase.fell.app.figure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Locale;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.showcase.fell.ArmorGrade;
import com.b3dgs.lionengine.showcase.fell.Combo;
import com.b3dgs.lionengine.showcase.fell.EventKind;
import com.b3dgs.lionengine.showcase.fell.Loadout;
import com.b3dgs.lionengine.showcase.fell.Move;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.showcase.fell.Soldier;
import com.b3dgs.lionengine.showcase.fell.Weapon;
import com.b3dgs.lionengine.showcase.fell.Zone;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests the looks of the special blows and of the counterattacks (ADR-0516).
 */
final class SpecialTest
{
    /** Precision of a time. */
    private static final double PRECISION = 1.0e-9;
    /** Distance the third blow starts at. */
    private static final double GAP = 1.5;
    /** Soldier that takes the blows. */
    private static final Loadout STRONG = Loadout.of(Weapon.SWORD, true, ArmorGrade.PLATE);

    /** Soldiers. */
    private Troupe troupe;

    /**
     * Creates the test.
     */
    SpecialTest()
    {
        super();
    }

    /**
     * Releases the figures.
     */
    @AfterEach
    void close()
    {
        if (troupe != null)
        {
            troupe.close();
        }
    }

    /**
     * Enters the soldiers.
     *
     * @param weapon The weapon of the left one.
     * @return The left one.
     */
    private Fighter start(Weapon weapon)
    {
        troupe = new Troupe(Loadout.of(weapon, false, ArmorGrade.NONE), STRONG, 2);
        return troupe.getFigures().getFighter(Side.LEFT);
    }

    /**
     * Counts the particles of a kind.
     *
     * @param kind The kind.
     * @return The number.
     */
    private int count(SprayKind kind)
    {
        return troupe.getFigures().getEffects().getSprays().getCount(kind);
    }

    /**
     * A special blow plays its own animation at the times of an attack, burns from its start to its end, and bursts at
     * the contact.
     *
     * @param combo The combination.
     */
    @ParameterizedTest
    @EnumSource(Combo.class)
    void testSpecial(Combo combo)
    {
        for (final Weapon weapon : new Weapon[]
        {
            Weapon.SWORD, Weapon.GREATSWORD
        })
        {
            close();
            final Fighter fighter = start(weapon);
            final Posture posture = fighter.getPosture();
            final Soldier soldier = troupe.getFights().getLeft();
            assertEquals(0.0, fighter.getGlow().getLight(), PRECISION);

            troupe.combine(Side.LEFT, combo, GAP);
            assertEquals(combo, soldier.getTechnique().getSpecial());
            final String end = weapon.isTwoHanded() ? "-two" : "-one";
            assertEquals("special-" + combo.name().toLowerCase(Locale.ROOT) + end, posture.getName());
            assertTrue(fighter.getFigure().getSkeleton().getBase().isBlending());
            assertTrue(count(SprayKind.STEP_DUST) > 0);
            double last = -1.0;
            while (soldier.getMove() == Move.WINDUP)
            {
                assertTrue(posture.getTime() > last && posture.getTime() < Posture.CONTACT);
                assertTrue(fighter.getGlow().getLight() > 0.4 && fighter.getGlow().getLight() < 1.0);
                last = posture.getTime();
                troupe.step();
            }
            assertEquals(Posture.CONTACT, posture.getTime(), PRECISION);
            assertEquals(1.0, fighter.getGlow().getLight(), PRECISION);
            assertTrue(count(SprayKind.EMBERS) > 20);
            assertEquals(1, count(SprayKind.GREAT_FLASH));

            while (soldier.getMove() == Move.STRIKE)
            {
                assertNull(fighter.getGlow().getSlam());
                troupe.step();
            }
            assertEquals(Posture.THROUGH, posture.getTime(), PRECISION);
            assertEquals(combo, fighter.getGlow().getSlam());
            troupe.step();
            assertNull(fighter.getGlow().getSlam());
            assertTrue(fighter.getGlow().getLight() < 1.0);
            while (soldier.getMove() == Move.RECOVER)
            {
                troupe.step();
            }
            troupe.step();
            assertEquals(0.0, fighter.getGlow().getLight(), PRECISION);
        }
    }

    /**
     * A guard that holds stops the weight of a special blow.
     */
    @Test
    void testStopped()
    {
        final Fighter fighter = start(Weapon.GREATAXE);
        troupe.getFights().guard(Side.RIGHT, Zone.HIGH);
        troupe.combine(Side.LEFT, Combo.CRUSHER, 3.0);
        // The blow waits for the end of the parry of a guard that has just gone up.
        troupe.steps(12);
        troupe.getFights().face(GAP);
        troupe.until(EventKind.BLOCK_SHIELD);
        assertTrue(fighter.getPosture().isStopped());
        while (troupe.getFights().getLeft().getMove() == Move.STRIKE)
        {
            troupe.step();
        }
        assertNull(fighter.getGlow().getSlam());
    }

    /**
     * The body of a lunge travels with its feet off the ground, and does not shuffle.
     */
    @Test
    void testLunge()
    {
        final Fighter fighter = start(Weapon.GREATSWORD);
        troupe.combine(Side.LEFT, Combo.LUNGE, 3.0);
        final double from = troupe.getFights().getLeft().getX();
        final Figure figure = fighter.getFigure();
        while (fighter.getPosture().getTime() < Posture.BACK)
        {
            if (fighter.getPosture().getTime() > 0.1)
            {
                assertTrue(figure.getBoneHeight(Bones.FOOT) > 0.2, "front foot");
                assertTrue(figure.getBoneHeight("foot-near") > 0.2, "back foot");
            }
            troupe.step();
        }
        assertTrue(troupe.getFights().getLeft().getX() - from > 0.6);
    }

    /**
     * The light is drawn around the weapon and over it, in the color of the army, and leaves a trail.
     */
    @Test
    void testLight()
    {
        final Fighter fighter = start(Weapon.GREATAXE);
        final int before = troupe.draw().size();
        troupe.combine(Side.LEFT, Combo.SCYTHE, GAP);
        // The trail of the second blow fades first.
        troupe.steps(8);
        assertEquals(5L, troupe.draw().stream().filter(entry -> entry.getAlpha() < 0.61F && entry.getLayer() == 4)
                               .count());
        assertTrue(troupe.draw().size() > before);
        troupe.until(EventKind.SWING);
        assertTrue(fighter.getTrail().getCount() > 0);

        final Art art = Art.create(Troupe.createResources(), new RecordingBackend());
        final Image left = art.getGlow(Side.LEFT);
        assertNotEquals(left, art.getGlow(Side.RIGHT));
        assertFalse(left.isReleased());
        art.release();
        assertTrue(left.isReleased());
    }

    /**
     * A block opens a counterattack: a star on the shield, then a flash of the weapon at its start, a quicker windup,
     * and a burst when it lands.
     */
    @Test
    void testCounter()
    {
        troupe = new Troupe(STRONG, STRONG, 2);
        final Fighter fighter = troupe.getFigures().getFighter(Side.LEFT);
        final Soldier soldier = troupe.getFights().getLeft();
        troupe.getFights().guard(Side.LEFT, Zone.MID);
        troupe.steps(40);
        troupe.getFights().face(1.3);
        troupe.getFights().attack(Side.RIGHT, Zone.MID);
        troupe.until(EventKind.BLOCK_SHIELD);
        troupe.getFights().getIntent(Side.LEFT).setBlock(false);
        assertTrue(soldier.getTechnique().isCounterReady());
        assertTrue(fighter.getGlow().getStar() > 0.5);
        final int entries = troupe.draw().size();
        assertFalse(fighter.getGlow().isFlicking());

        while (soldier.getMove() != Move.WINDUP)
        {
            troupe.getFights().attack(Side.LEFT, Zone.MID);
            troupe.step();
        }
        assertTrue(soldier.getTechnique().isCounter());
        assertTrue(fighter.getGlow().isFlicking());
        assertEquals(0.0, fighter.getGlow().getStar(), PRECISION);
        assertTrue(count(SprayKind.GLINTS) >= 5);
        assertTrue(entries > 0 && !troupe.draw().isEmpty());
        troupe.getFights().face(1.3);
        double last = -1.0;
        while (soldier.getMove() == Move.WINDUP)
        {
            assertTrue(fighter.getPosture().getTime() > last);
            last = fighter.getPosture().getTime();
            troupe.step();
        }
        // The swing has begun when the rules strike, although the windup is shorter.
        assertTrue(last > Posture.BACK, "swing at " + last);
        assertEquals(Posture.CONTACT, fighter.getPosture().getTime(), PRECISION);
        assertTrue(count(SprayKind.FLASH) + count(SprayKind.GREAT_FLASH) > 0);
        troupe.steps(30);
        assertFalse(fighter.getGlow().isFlicking());
    }
}
