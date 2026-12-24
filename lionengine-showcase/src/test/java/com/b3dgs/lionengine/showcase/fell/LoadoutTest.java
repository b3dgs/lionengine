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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.b3dgs.lionengine.RandomSource;

/**
 * Test {@link Loadout}, with {@link Weapon}, {@link ArmorGrade} and {@link Zone}.
 */
final class LoadoutTest
{
    /** Precision of a number. */
    private static final double PRECISION = 1.0e-9;

    /**
     * Test that a shield goes with a one-hand weapon only.
     *
     * @param weapon The weapon.
     */
    @ParameterizedTest
    @EnumSource
    void testShield(Weapon weapon)
    {
        if (weapon.isTwoHanded())
        {
            final String message = assertThrows(IllegalArgumentException.class,
                                                () -> Loadout.of(weapon, true, ArmorGrade.NONE)).getMessage();

            assertTrue(message.endsWith(weapon.name()), message);
        }
        else
        {
            assertTrue(Loadout.of(weapon, true, ArmorGrade.NONE).shield());
        }
        assertFalse(Loadout.of(weapon, false, ArmorGrade.NONE).shield());
    }

    /**
     * Test the choices of a menu: each changes one thing, and a two-hand weapon leaves the shield.
     */
    @Test
    void testWith()
    {
        final Loadout start = Loadout.DEFAULT;

        assertEquals(new Loadout(Weapon.AXE,
                                 true,
                                 ArmorGrade.LEATHER,
                                 ArmorGrade.LEATHER,
                                 ArmorGrade.LEATHER,
                                 ArmorGrade.LEATHER),
                     start.withWeapon(Weapon.AXE));
        assertFalse(start.withWeapon(Weapon.GREATSWORD).shield());
        assertFalse(start.withWeapon(Weapon.GREATSWORD).withWeapon(Weapon.SWORD).shield());
        assertFalse(start.withShield(false).shield());
        final Loadout two = start.withWeapon(Weapon.GREATAXE);
        assertThrows(IllegalArgumentException.class, () -> two.withShield(true));
    }

    /**
     * Test that a piece of armor changes alone.
     *
     * @param slot The piece.
     */
    @ParameterizedTest
    @EnumSource
    void testArmor(ArmorSlot slot)
    {
        final Loadout loadout = Loadout.DEFAULT.withArmor(slot, ArmorGrade.PLATE);

        for (final ArmorSlot other : ArmorSlot.values())
        {
            assertEquals(other == slot ? ArmorGrade.PLATE : ArmorGrade.LEATHER, loadout.getArmor(other));
        }
        assertEquals(Loadout.DEFAULT.getWeight() + ArmorGrade.PLATE.getWeight() - ArmorGrade.LEATHER.getWeight(),
                     loadout.getWeight(),
                     PRECISION);
    }

    /**
     * Test that each zone is protected by its piece.
     */
    @Test
    void testProtection()
    {
        final Loadout loadout = new Loadout(Weapon.SWORD,
                                            false,
                                            ArmorGrade.PLATE,
                                            ArmorGrade.LEATHER,
                                            ArmorGrade.NONE,
                                            ArmorGrade.NONE);

        assertEquals(ArmorGrade.PLATE.getProtection(), loadout.getProtection(Zone.HIGH), 0.0);
        assertEquals(ArmorGrade.LEATHER.getProtection(), loadout.getProtection(Zone.MID), 0.0);
        assertEquals(0.0, loadout.getProtection(Zone.LOW), 0.0);
    }

    /**
     * Test that weight is the price of armor: slower, a lower hop, dearer attacks and a slower rest.
     */
    @Test
    void testWeight()
    {
        final Loadout light = Loadout.of(Weapon.SWORD, true, ArmorGrade.NONE);
        final Loadout heavy = Loadout.of(Weapon.SWORD, true, ArmorGrade.PLATE);

        assertTrue(heavy.getWeight() > light.getWeight());
        assertTrue(heavy.getSpeed() < light.getSpeed());
        assertTrue(heavy.getBackSpeed() < light.getBackSpeed());
        assertTrue(heavy.getJumpSpeed() < light.getJumpSpeed());
        assertTrue(heavy.getAttackCost(Zone.MID) > light.getAttackCost(Zone.MID));
        assertTrue(heavy.getRest() < light.getRest());
        assertEquals(light.getDamage(Zone.MID), heavy.getDamage(Zone.MID), 0.0);
        assertEquals(light.getWindup(Zone.MID), heavy.getWindup(Zone.MID), 0.0);
        assertTrue(light.withShield(false).getWeight() < light.getWeight());
    }

    /**
     * Test the three attacks of a weapon: the top one is the strongest and the slowest, the down one the weakest and
     * the fastest.
     *
     * @param weapon The weapon.
     */
    @ParameterizedTest
    @EnumSource
    void testZones(Weapon weapon)
    {
        final Loadout loadout = Loadout.of(weapon, false, ArmorGrade.NONE);

        assertTrue(loadout.getDamage(Zone.HIGH) > loadout.getDamage(Zone.MID));
        assertTrue(loadout.getDamage(Zone.MID) > loadout.getDamage(Zone.LOW));
        assertTrue(loadout.getWindup(Zone.HIGH) > loadout.getWindup(Zone.MID));
        assertTrue(loadout.getWindup(Zone.MID) > loadout.getWindup(Zone.LOW));
        assertEquals(loadout.getWindup(Zone.LOW) + weapon.getStrike() + weapon.getRecovery(),
                     loadout.getAttackTime(Zone.LOW),
                     PRECISION);
        assertTrue(loadout.getReach() > Tuning.BODY);
    }

    /**
     * Test that a two-hand weapon hits harder than a one-hand one of its kind, more slowly.
     */
    @Test
    void testTwoHanded()
    {
        assertTrue(Weapon.GREATSWORD.getDamage() > Weapon.SWORD.getDamage());
        assertTrue(Weapon.GREATAXE.getDamage() > Weapon.AXE.getDamage());
        assertTrue(Weapon.GREATSWORD.getWindup() > Weapon.SWORD.getWindup());
        assertTrue(Weapon.GREATAXE.getWindup() > Weapon.AXE.getWindup());
        assertTrue(Weapon.AXE.isAxe());
        assertTrue(Weapon.GREATAXE.isAxe());
        assertFalse(Weapon.SWORD.isAxe());
        assertFalse(Weapon.GREATSWORD.isAxe());
    }

    /**
     * Test the guards: a shield stops everything for the least endurance, a two-hand weapon comes next, and the
     * gauntlets help each.
     */
    @Test
    void testGuard()
    {
        final Loadout shield = Loadout.of(Weapon.SWORD, true, ArmorGrade.NONE);
        final Loadout two = Loadout.of(Weapon.GREATSWORD, false, ArmorGrade.NONE);
        final Loadout one = shield.withShield(false);

        assertEquals(0.0, shield.getGuardLeak(), 0.0);
        assertTrue(two.getGuardLeak() > 0.0);
        assertTrue(one.getGuardLeak() > two.getGuardLeak());
        assertTrue(two.getGuardCost() > shield.getGuardCost());
        assertTrue(one.getGuardCost() > two.getGuardCost());
        final Loadout gloves = one.withArmor(ArmorSlot.GAUNTLETS, ArmorGrade.PLATE);
        assertTrue(gloves.getGuardCost() < one.getGuardCost());
        assertTrue(gloves.getGuardLeak() < one.getGuardLeak());
    }

    /**
     * Test that a drawn loadout is valid, covers every weapon and is the same for the same seed.
     */
    @Test
    void testDraw()
    {
        final RandomSource first = new RandomSource(1L);
        final RandomSource second = new RandomSource(1L);
        int weapons = 0;
        int shields = 0;
        for (int i = 0; i < 100; i++)
        {
            final Loadout loadout = Loadout.draw(first);
            weapons |= 1 << loadout.weapon().ordinal();
            shields += loadout.shield() ? 1 : 0;

            assertEquals(loadout, Loadout.draw(second));
        }

        assertEquals((1 << Weapon.values().length) - 1, weapons);
        assertTrue(shields > 0);
    }
}
