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
package com.b3dgs.lionengine.showcase.fell.app.save;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.showcase.KeySlots;
import com.b3dgs.lionengine.showcase.fell.ArmorGrade;
import com.b3dgs.lionengine.showcase.fell.ArmorSlot;
import com.b3dgs.lionengine.showcase.fell.Difficulty;
import com.b3dgs.lionengine.showcase.fell.Loadout;
import com.b3dgs.lionengine.showcase.fell.MatchSettings;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.showcase.fell.Weapon;

/**
 * Tests of {@link Settings}: the values an option goes through, the loadouts always valid, and the match they make. The
 * file is tested with the game.
 */
final class SettingsTest
{
    /** The settings. */
    private final Settings settings = new Settings(new KeySlots(Key.A),
                                                   new KeySlots(GamepadButton.X),
                                                   new KeySlots(GamepadButton.Y));

    /**
     * Each option goes through its values and wraps.
     */
    @Test
    void testCycle()
    {
        settings.cycleMode(-1);
        assertEquals(Mode.CPU_VS_CPU, settings.getMode());
        settings.cycleDifficulty(1);
        settings.cycleDifficulty(1);
        assertEquals(Difficulty.EASY, settings.getDifficulty());
        assertEquals(2, settings.getRounds());
        settings.cycleRounds(1);
        settings.cycleRounds(1);
        assertEquals(1, settings.getRounds());
        settings.cycleRounds(-1);
        assertEquals(3, settings.getRounds());
        assertEquals(Weather.RANDOM, settings.getWeather());
        settings.cycleWeather(-1);
        assertEquals(Weather.DUST, settings.getWeather());
        settings.cycleWeather(2);
        assertEquals(Weather.CLEAR, settings.getWeather());
        settings.cycleGore(1);
        assertEquals(Gore.OFF, settings.getGore());
        settings.changeMusic(-7);
        assertEquals(10, settings.getMusic());
        settings.changeEffects(3);
        assertEquals(0, settings.getEffects());
        settings.toggleRumble();
        assertFalse(settings.isRumble());
        assertEquals("10", Settings.getLabel(settings.getMusic()));
        assertEquals(Key.A, settings.getKeys().get(0));
        assertEquals(GamepadButton.X, settings.getButtons(Side.LEFT).get(0));
        assertEquals(GamepadButton.Y, settings.getButtons(Side.RIGHT).get(0));
    }

    /**
     * What a player plays with goes through the devices, past the gamepad the other player chose.
     */
    @Test
    void testDevice()
    {
        assertEquals(Device.AUTO, settings.getDevice(Side.LEFT));
        settings.cycleDevice(Side.LEFT, 1);
        assertEquals(Device.KEYBOARD, settings.getDevice(Side.LEFT));
        settings.cycleDevice(Side.LEFT, 1);
        assertEquals(Device.PAD_1, settings.getDevice(Side.LEFT));
        settings.cycleDevice(Side.RIGHT, 1);
        assertEquals(Device.KEYBOARD, settings.getDevice(Side.RIGHT));
        settings.cycleDevice(Side.RIGHT, 1);
        assertEquals(Device.PAD_2, settings.getDevice(Side.RIGHT));
        settings.cycleDevice(Side.LEFT, 1);
        assertEquals(Device.AUTO, settings.getDevice(Side.LEFT));
        settings.cycleDevice(Side.LEFT, -1);
        assertEquals(Device.PAD_1, settings.getDevice(Side.LEFT));
    }

    /**
     * What each gore shows.
     */
    @Test
    void testGore()
    {
        assertFalse(Gore.OFF.isBlood());
        assertFalse(Gore.OFF.isCuts());
        assertTrue(Gore.BLOOD.isBlood());
        assertFalse(Gore.BLOOD.isCuts());
        assertTrue(Gore.FULL.isBlood());
        assertTrue(Gore.FULL.isCuts());
    }

    /**
     * A two-hand weapon leaves the shield, which cannot be taken back until the weapon is changed; the armor is changed
     * piece by piece, one side at a time.
     */
    @Test
    void testLoadout()
    {
        final Loadout other = settings.getLoadout(Side.RIGHT);
        assertTrue(settings.getLoadout(Side.LEFT).shield());
        settings.toggleShield(Side.LEFT);
        assertFalse(settings.getLoadout(Side.LEFT).shield());
        settings.toggleShield(Side.LEFT);

        settings.cycleWeapon(Side.LEFT, 1);
        assertTrue(settings.getLoadout(Side.LEFT).shield());
        settings.cycleWeapon(Side.LEFT, 1);
        assertEquals(Weapon.GREATSWORD, settings.getLoadout(Side.LEFT).weapon());
        assertFalse(settings.getLoadout(Side.LEFT).shield());
        settings.toggleShield(Side.LEFT);
        assertFalse(settings.getLoadout(Side.LEFT).shield());

        settings.cycleArmor(Side.LEFT, ArmorSlot.HELMET, 1);
        assertEquals(ArmorGrade.PLATE, settings.getLoadout(Side.LEFT).helmet());
        assertEquals(ArmorGrade.LEATHER, settings.getLoadout(Side.LEFT).cuirass());
        assertEquals(other, settings.getLoadout(Side.RIGHT));
    }

    /**
     * The match has the loadouts, the rounds and the seed, and the computer where no player plays.
     */
    @Test
    void testMatch()
    {
        final MatchSettings alone = settings.createMatch(7L);
        assertNull(alone.leftCpu());
        assertEquals(Difficulty.NORMAL, alone.rightCpu());
        assertEquals(settings.getLoadout(Side.LEFT), alone.left());
        assertEquals(settings.getLoadout(Side.RIGHT), alone.right());
        assertEquals(2, alone.rounds());
        assertEquals(7L, alone.seed());

        settings.cycleMode(1);
        assertNull(settings.createMatch(7L).rightCpu());
        settings.cycleMode(1);
        assertEquals(Difficulty.NORMAL, settings.createMatch(7L).leftCpu());
    }
}
