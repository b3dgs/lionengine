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
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.graphics.skeleton.Skeleton;
import com.b3dgs.lionengine.showcase.fell.ArmorGrade;
import com.b3dgs.lionengine.showcase.fell.EventKind;
import com.b3dgs.lionengine.showcase.fell.Fights;
import com.b3dgs.lionengine.showcase.fell.Loadout;
import com.b3dgs.lionengine.showcase.fell.Move;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.showcase.fell.Soldier;
import com.b3dgs.lionengine.showcase.fell.Weapon;
import com.b3dgs.lionengine.showcase.fell.Zone;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests the animation and its time chosen for each move, zone and grip, against the progress of the rules
 * (REQ-SKEL-003, REQ-SKEL-004).
 */
final class PostureTest
{
    /** Precision of a time. */
    private static final double PRECISION = 1.0e-9;
    /** Distance no weapon reaches from. */
    private static final double FAR = 6.0;
    /** Distance of a blow. */
    private static final double CLOSE = 1.2;

    /** Files. */
    private final Art art = Art.create(Troupe.createResources(), new RecordingBackend());
    /** Left soldier. */
    private final Skeleton skeleton = art.createSkeleton();
    /** Its pose. */
    private final Posture posture = new Posture(art);
    /** Duel. */
    private Fights fights;

    /**
     * Creates the test.
     */
    PostureTest()
    {
        super();
    }

    /**
     * Releases the files.
     */
    @AfterEach
    void release()
    {
        art.release();
    }

    /**
     * Starts a fight.
     *
     * @param weapon The weapon of the left soldier.
     * @param shield {@code true} for a shield.
     * @param gap The distance.
     */
    private void start(Weapon weapon, boolean shield, double gap)
    {
        fights = new Fights(Loadout.of(weapon, shield, ArmorGrade.NONE),
                            Loadout.of(Weapon.GREATAXE, false, ArmorGrade.NONE));
        fights.face(gap);
        posture.reset(skeleton.getBase());
        step();
    }

    /**
     * Advances the duel and the pose.
     */
    private void step()
    {
        fights.step();
        posture.update(fights.getLeft(), Fights.STEP);
        skeleton.update(Fights.STEP);
    }

    /**
     * Advances until a move of the left soldier.
     *
     * @param move The move.
     */
    private void until(Move move)
    {
        for (int i = 0; i < 1000 && fights.getLeft().getMove() != move; i++)
        {
            step();
        }
        assertEquals(move, fights.getLeft().getMove());
    }

    /**
     * An attack goes from its windup to its contact at the first step of the strike, then through and back, one
     * animation for the three moves.
     *
     * @param weapon The weapon.
     * @param zone The zone.
     * @param expected The animation.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "SWORD, HIGH, attack-high-one", "SWORD, MID, attack-thrust-one", "SWORD, LOW, attack-low-one",
        "AXE, HIGH, attack-high-one", "AXE, MID, attack-swing-one", "AXE, LOW, attack-low-one",
        "GREATSWORD, HIGH, attack-high-two", "GREATSWORD, MID, attack-thrust-two", "GREATSWORD, LOW, attack-low-two",
        "GREATAXE, HIGH, attack-high-two", "GREATAXE, MID, attack-swing-two", "GREATAXE, LOW, attack-low-two"
    })
    void testAttack(Weapon weapon, Zone zone, String expected)
    {
        start(weapon, false, FAR);
        fights.attack(Side.LEFT, zone);
        step();
        assertEquals(expected, posture.getName());
        assertEquals(expected, skeleton.getBase().getAnimation());
        double last = -1.0;
        boolean swung = false;
        while (fights.getLeft().getMove() == Move.WINDUP)
        {
            assertTrue(posture.getTime() > last && posture.getTime() < Posture.CONTACT);
            swung |= posture.isSwinging(fights.getLeft());
            last = posture.getTime();
            step();
        }
        assertTrue(swung);
        assertEquals(Move.STRIKE, fights.getLeft().getMove());
        assertEquals(Posture.CONTACT, posture.getTime(), PRECISION);
        assertTrue(posture.isSwinging(fights.getLeft()));

        until(Move.RECOVER);
        assertEquals(Posture.THROUGH, posture.getTime(), PRECISION);
        assertFalse(posture.isSwinging(fights.getLeft()));
        until(Move.STAND);
        assertTrue(posture.getName().startsWith("stand-"));
    }

    /**
     * A second attack of the same zone right after the first one starts its animation again.
     */
    @Test
    void testAgain()
    {
        start(Weapon.SWORD, false, FAR);
        fights.attack(Side.LEFT, Zone.MID);
        until(Move.RECOVER);
        for (int i = 0; i < 10; i++)
        {
            step();
        }
        fights.attack(Side.LEFT, Zone.MID);
        until(Move.WINDUP);

        assertTrue(posture.getTime() < 0.1);
        assertTrue(skeleton.getBase().isBlending());
    }

    /**
     * A guard covers its zone with the shield if there is one, else with the weapon, and stays raised.
     *
     * @param weapon The weapon.
     * @param shield {@code true} for a shield.
     * @param zone The zone.
     * @param expected The animation.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "SWORD, true, HIGH, guard-high-shield", "SWORD, true, MID, guard-mid-shield",
        "SWORD, true, LOW, guard-low-shield", "AXE, false, HIGH, guard-high-one", "AXE, false, MID, guard-mid-one",
        "AXE, false, LOW, guard-low-one", "GREATSWORD, false, HIGH, guard-high-two",
        "GREATAXE, false, MID, guard-mid-two", "GREATAXE, false, LOW, guard-low-two"
    })
    void testGuard(Weapon weapon, boolean shield, Zone zone, String expected)
    {
        start(weapon, shield, FAR);
        fights.guard(Side.LEFT, zone);
        for (int i = 0; i < 30; i++)
        {
            step();
        }

        assertEquals(expected, posture.getName());
        assertEquals(art.getDuration(expected), posture.getTime(), PRECISION);
    }

    /**
     * The feet follow the stride of the rules, forward then backward.
     */
    @Test
    void testWalk()
    {
        start(Weapon.GREATSWORD, false, FAR);
        final Soldier soldier = fights.getLeft();
        fights.getIntent(Side.LEFT).setWalk(1.0);
        for (int i = 0; i < 20; i++)
        {
            step();
        }
        assertEquals("walk-forward-two", posture.getName());
        assertEquals(soldier.getStride() * art.getDuration(posture.getName()), posture.getTime(), PRECISION);

        fights.getIntent(Side.LEFT).setWalk(-1.0);
        for (int i = 0; i < 20; i++)
        {
            step();
        }
        assertEquals("walk-back-two", posture.getName());
        assertEquals((1.0 - soldier.getStride()) * art.getDuration(posture.getName()), posture.getTime(), PRECISION);
    }

    /**
     * A hop goes up then down with the feet, and its landing bends the knees before the soldier stands.
     */
    @Test
    void testHop()
    {
        start(Weapon.AXE, false, FAR);
        fights.getIntent(Side.LEFT).setJump(true);
        until(Move.JUMP);
        double last = 0.0;
        while (fights.getLeft().getMove() == Move.JUMP)
        {
            assertEquals("hop-one", posture.getName());
            assertTrue(posture.getTime() >= last);
            last = posture.getTime();
            step();
        }
        posture.land();
        step();
        assertEquals("hop-one", posture.getName());
        assertTrue(posture.getTime() > last);
        for (int i = 0; i < 12; i++)
        {
            step();
        }
        assertEquals("stand-one", posture.getName());
    }

    /**
     * A soldier hit is shaken by the zone of the blow; a clash throws it back as a parry does.
     *
     * @param zone The zone.
     * @param expected The animation.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "HIGH, stagger-high-one", "MID, stagger-mid-one", "LOW, stagger-low-one"
    })
    void testStagger(Zone zone, String expected)
    {
        start(Weapon.SWORD, false, CLOSE);
        fights.attack(Side.RIGHT, zone);
        until(Move.STAGGER);
        assertEquals(expected, posture.getName());

        posture.clash();
        step();
        assertEquals("parried-one", posture.getName());
        until(Move.STAND);
        step();
        assertEquals("stand-one", posture.getName());
    }

    /**
     * A strike parried throws the soldier off balance.
     */
    @Test
    void testParried()
    {
        start(Weapon.GREATSWORD, false, CLOSE);
        fights.attack(Side.LEFT, Zone.MID);
        while (posture.getTime() < Posture.BACK || !posture.getName().startsWith("attack"))
        {
            step();
        }
        fights.guard(Side.RIGHT, Zone.MID);
        until(Move.PARRIED);

        assertEquals("parried-two", posture.getName());
    }

    /**
     * A strike stopped by a guard stays on the guard, then the weapon is drawn back without going through.
     */
    @Test
    void testStopped()
    {
        start(Weapon.SWORD, false, CLOSE);
        fights.guard(Side.RIGHT, Zone.HIGH);
        for (int i = 0; i < 30; i++)
        {
            step();
        }
        fights.attack(Side.LEFT, Zone.HIGH);
        until(Move.STRIKE);
        assertEquals(1, fights.count(EventKind.BLOCK_WEAPON));
        posture.stop();
        while (fights.getLeft().getMove() == Move.STRIKE)
        {
            assertEquals(Posture.CONTACT, posture.getTime(), PRECISION);
            step();
        }

        assertTrue(posture.getTime() > Posture.THROUGH + 0.1);
        assertTrue(skeleton.getBase().isBlending());
    }

    /**
     * A killed soldier falls by what the last blow cut, and meets the ground when the rules say so.
     */
    @Test
    void testFall()
    {
        for (final Cut cut : new Cut[]
        {
            null, Cut.HEAD, Cut.ARM, Cut.LEG
        })
        {
            start(Weapon.SWORD, false, CLOSE);
            while (fights.getLeft().isAlive())
            {
                fights.face(CLOSE);
                fights.attack(Side.RIGHT, Zone.MID);
                step();
            }
            posture.cut(cut);
            step();
            final String name = cut == null ? "fall" : cut.getFall();
            assertEquals(name, posture.getName());
            while (fights.getLeft().getProgress() < 1.0)
            {
                assertTrue(posture.getTime() < art.getDuration(name));
                step();
            }
            for (int i = 0; i < 60; i++)
            {
                step();
            }
            assertTrue(posture.getTime() > art.getDuration(name));
            assertTrue(skeleton.getBase().isFinished());
        }
    }

    /**
     * A winner raises its weapon.
     */
    @Test
    void testVictory()
    {
        start(Weapon.GREATAXE, false, CLOSE);
        while (fights.getRight().isAlive())
        {
            fights.face(CLOSE);
            fights.attack(Side.LEFT, Zone.HIGH);
            step();
        }
        until(Move.VICTORY);

        assertEquals("victory-two", posture.getName());
    }

    /**
     * A soldier whose guard broke is out of breath.
     */
    @Test
    void testExhausted()
    {
        start(Weapon.SWORD, false, CLOSE);
        fights.guard(Side.LEFT, Zone.LOW);
        while (fights.getLeft().getMove() != Move.EXHAUSTED && fights.getLeft().isAlive())
        {
            fights.face(CLOSE);
            fights.attack(Side.RIGHT, Zone.LOW);
            step();
        }

        assertEquals("exhausted-one", posture.getName());
    }
}
