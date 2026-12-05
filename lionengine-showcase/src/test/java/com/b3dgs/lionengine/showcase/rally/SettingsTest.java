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
package com.b3dgs.lionengine.showcase.rally;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.input.Key;

/**
 * Test {@link Settings}: defaults, cycling of the options with wrap-around, rotation and key rebinding.
 */
final class SettingsTest
{
    /**
     * The defaults are a game against the computer, normal difficulty, standard speed, horizontal view and the
     * arrow keys with space to serve.
     */
    @Test
    void testDefaults()
    {
        final Settings settings = new Settings();

        assertEquals(Settings.Mode.VS_CPU, settings.getMode());
        assertEquals(Settings.Difficulty.NORMAL, settings.getDifficulty());
        assertEquals(Settings.Speed.STANDARD, settings.getSpeed());
        assertEquals(Settings.Smoothness.LOW, settings.getSmoothness());
        assertEquals(Settings.Length.NORMAL, settings.getLength());
        assertEquals(Settings.View.HORIZONTAL, settings.getView());
        assertEquals(Key.UP, settings.getKeys().get(Settings.KEY_UP));
        assertEquals(Key.DOWN, settings.getKeys().get(Settings.KEY_DOWN));
        assertEquals(Key.LEFT, settings.getKeys().get(Settings.KEY_LEFT));
        assertEquals(Key.RIGHT, settings.getKeys().get(Settings.KEY_RIGHT));
        assertEquals(Key.SPACE, settings.getKeys().get(Settings.KEY_SERVE));
        assertEquals("UP", settings.getKeys().getLabel(Settings.KEY_UP));
        assertEquals("DOWN", settings.getKeys().getLabel(Settings.KEY_DOWN));
        assertEquals("LEFT", settings.getKeys().getLabel(Settings.KEY_LEFT));
        assertEquals("RIGHT", settings.getKeys().getLabel(Settings.KEY_RIGHT));
        assertEquals("SPACE", settings.getKeys().getLabel(Settings.KEY_SERVE));
    }

    /**
     * The mode cycles forward and backward over its three values and wraps around.
     */
    @Test
    void testCycleMode()
    {
        final Settings settings = new Settings();

        settings.cycleMode(1);
        assertEquals(Settings.Mode.TWO_PLAYERS, settings.getMode());
        settings.cycleMode(1);
        assertEquals(Settings.Mode.SOLO_WALL, settings.getMode());
        settings.cycleMode(-1);
        assertEquals(Settings.Mode.TWO_PLAYERS, settings.getMode());
        settings.cycleMode(-1);
        assertEquals(Settings.Mode.VS_CPU, settings.getMode());
        settings.cycleMode(-1);
        settings.cycleMode(-1);
        assertEquals(Settings.Mode.TWO_PLAYERS, settings.getMode());
    }

    /**
     * The difficulty cycles forward and backward and wraps around.
     */
    @Test
    void testCycleDifficulty()
    {
        final Settings settings = new Settings();

        settings.cycleDifficulty(1);
        assertEquals(Settings.Difficulty.HARD, settings.getDifficulty());
        settings.cycleDifficulty(1);
        assertEquals(Settings.Difficulty.EASY, settings.getDifficulty());
        settings.cycleDifficulty(-1);
        assertEquals(Settings.Difficulty.HARD, settings.getDifficulty());
        settings.cycleDifficulty(-1);
        assertEquals(Settings.Difficulty.NORMAL, settings.getDifficulty());
    }

    /**
     * The speed cycles forward and backward and wraps around.
     */
    @Test
    void testCycleSpeed()
    {
        final Settings settings = new Settings();

        settings.cycleSpeed(1);
        assertEquals(Settings.Speed.FAST, settings.getSpeed());
        settings.cycleSpeed(1);
        assertEquals(Settings.Speed.STANDARD, settings.getSpeed());
        settings.cycleSpeed(-1);
        assertEquals(Settings.Speed.FAST, settings.getSpeed());
        assertEquals(Tuning.FAST_FACTOR, settings.getSpeed().factor, 0.0);
    }

    /**
     * The values of the difficulties, the speeds and the lengths are the tuned ones.
     */
    @Test
    void testValues()
    {
        assertEquals(Tuning.EASY_SPEED, Settings.Difficulty.EASY.speed, 0.0);
        assertEquals(Tuning.NORMAL_ERROR, Settings.Difficulty.NORMAL.error, 0.0);
        assertEquals(Tuning.HARD_REACTION, Settings.Difficulty.HARD.reaction, 0.0);
        assertEquals(1.0, Settings.Speed.STANDARD.factor, 0.0);
        assertEquals(32.0, Settings.Length.SHORT.size, 0.0);
        assertEquals(44.0, Settings.Length.NORMAL.size, 0.0);
        assertEquals(64.0, Settings.Length.LONG.size, 0.0);
        assertEquals(96.0, Settings.Length.SHRINK.size, 0.0);
    }

    /**
     * The smoothness cycles over its four values, from none to the strongest, and wraps around.
     */
    @Test
    void testCycleSmoothness()
    {
        final Settings settings = new Settings();

        settings.cycleSmoothness(1);
        assertEquals(Settings.Smoothness.MEDIUM, settings.getSmoothness());
        settings.cycleSmoothness(1);
        assertEquals(Settings.Smoothness.HIGH, settings.getSmoothness());
        settings.cycleSmoothness(1);
        assertEquals(Settings.Smoothness.OFF, settings.getSmoothness());
        settings.cycleSmoothness(-1);
        assertEquals(Settings.Smoothness.HIGH, settings.getSmoothness());
        assertFalse(Settings.Smoothness.OFF.isSmooth());
        assertTrue(Settings.Smoothness.LOW.isSmooth());
        assertTrue(Settings.Smoothness.LOW.follow > Settings.Smoothness.MEDIUM.follow);
        assertTrue(Settings.Smoothness.MEDIUM.follow > Settings.Smoothness.HIGH.follow);
        assertTrue(Settings.Smoothness.LOW.acceleration > Settings.Smoothness.MEDIUM.acceleration);
        assertTrue(Settings.Smoothness.MEDIUM.acceleration > Settings.Smoothness.HIGH.acceleration);
    }

    /**
     * The length cycles over its four values and wraps around.
     */
    @Test
    void testCycleLength()
    {
        final Settings settings = new Settings();

        settings.cycleLength(1);
        assertEquals(Settings.Length.LONG, settings.getLength());
        settings.cycleLength(1);
        assertEquals(Settings.Length.SHRINK, settings.getLength());
        settings.cycleLength(1);
        assertEquals(Settings.Length.SHORT, settings.getLength());
        settings.cycleLength(-1);
        assertEquals(Settings.Length.SHRINK, settings.getLength());
    }

    /**
     * The generic cycle wraps with steps larger than the number of values.
     */
    @Test
    void testCycleWrap()
    {
        assertEquals(Settings.Mode.VS_CPU, Settings.cycle(Settings.Mode.VS_CPU, Settings.Mode.values().length));
        assertEquals(Settings.Mode.SOLO_WALL, Settings.cycle(Settings.Mode.VS_CPU, -1));
        assertEquals(Settings.View.VERTICAL, Settings.cycle(Settings.View.HORIZONTAL, -1));
    }

    /**
     * Rotating switches between the two views.
     */
    @Test
    void testRotate()
    {
        final Settings settings = new Settings();

        settings.rotate();
        assertEquals(Settings.View.VERTICAL, settings.getView());
        settings.rotate();
        assertEquals(Settings.View.HORIZONTAL, settings.getView());
    }

    /**
     * The label of a choice is its name with spaces for the underscores, computed once.
     */
    @Test
    void testLabel()
    {
        assertEquals("VS CPU", Settings.label(Settings.Mode.VS_CPU));
        assertEquals("SOLO WALL", Settings.label(Settings.Mode.SOLO_WALL));
        assertEquals("SHRINK", Settings.label(Settings.Length.SHRINK));
        assertSame(Settings.label(Settings.Mode.TWO_PLAYERS), Settings.label(Settings.Mode.TWO_PLAYERS));
    }

    /**
     * Setting a key updates its code and its label.
     */
    @Test
    void testSetKey()
    {
        final Settings settings = new Settings();

        settings.getKeys().set(Settings.KEY_SERVE, Key.CONTROL_LEFT);

        assertEquals(Key.CONTROL_LEFT, settings.getKeys().get(Settings.KEY_SERVE));
        assertEquals("CONTROL LEFT", settings.getKeys().getLabel(Settings.KEY_SERVE));
        assertEquals(Key.UP, settings.getKeys().get(Settings.KEY_UP));
    }

    /**
     * Setting a key already used by another slot gives that slot the previous key of the edited one.
     */
    @Test
    void testSetKeySwap()
    {
        final Settings settings = new Settings();

        settings.getKeys().set(Settings.KEY_UP, Key.DOWN);

        assertEquals(Key.DOWN, settings.getKeys().get(Settings.KEY_UP));
        assertEquals("DOWN", settings.getKeys().getLabel(Settings.KEY_UP));
        assertEquals(Key.UP, settings.getKeys().get(Settings.KEY_DOWN));
        assertEquals("UP", settings.getKeys().getLabel(Settings.KEY_DOWN));
        assertEquals(Key.LEFT, settings.getKeys().get(Settings.KEY_LEFT));
    }
}
