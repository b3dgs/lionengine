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

        assertEquals(Mode.CPU, settings.getMode());
        assertEquals(Difficulty.NORMAL, settings.getDifficulty());
        assertEquals(Speed.STANDARD, settings.getSpeed());
        assertEquals(View.HORIZONTAL, settings.getView());
        assertEquals(Key.UP, settings.getKey(Settings.KEY_UP));
        assertEquals(Key.DOWN, settings.getKey(Settings.KEY_DOWN));
        assertEquals(Key.LEFT, settings.getKey(Settings.KEY_LEFT));
        assertEquals(Key.RIGHT, settings.getKey(Settings.KEY_RIGHT));
        assertEquals(Key.SPACE, settings.getKey(Settings.KEY_SERVE));
        assertEquals("UP", settings.getKeyLabel(Settings.KEY_UP));
        assertEquals("DOWN", settings.getKeyLabel(Settings.KEY_DOWN));
        assertEquals("LEFT", settings.getKeyLabel(Settings.KEY_LEFT));
        assertEquals("RIGHT", settings.getKeyLabel(Settings.KEY_RIGHT));
        assertEquals("SPACE", settings.getKeyLabel(Settings.KEY_SERVE));
    }

    /**
     * The mode cycles forward and backward over its three values and wraps around.
     */
    @Test
    void testCycleMode()
    {
        final Settings settings = new Settings();

        settings.cycleMode(1);
        assertEquals(Mode.DUO, settings.getMode());
        settings.cycleMode(1);
        assertEquals(Mode.SOLO, settings.getMode());
        settings.cycleMode(-1);
        assertEquals(Mode.DUO, settings.getMode());
        settings.cycleMode(-1);
        assertEquals(Mode.CPU, settings.getMode());
        settings.cycleMode(-1);
        settings.cycleMode(-1);
        assertEquals(Mode.DUO, settings.getMode());
    }

    /**
     * The difficulty cycles forward and backward and wraps around.
     */
    @Test
    void testCycleDifficulty()
    {
        final Settings settings = new Settings();

        settings.cycleDifficulty(1);
        assertEquals(Difficulty.HARD, settings.getDifficulty());
        settings.cycleDifficulty(1);
        assertEquals(Difficulty.EASY, settings.getDifficulty());
        settings.cycleDifficulty(-1);
        assertEquals(Difficulty.HARD, settings.getDifficulty());
        settings.cycleDifficulty(-1);
        assertEquals(Difficulty.NORMAL, settings.getDifficulty());
    }

    /**
     * The speed cycles forward and backward and wraps around.
     */
    @Test
    void testCycleSpeed()
    {
        final Settings settings = new Settings();

        settings.cycleSpeed(1);
        assertEquals(Speed.FAST, settings.getSpeed());
        settings.cycleSpeed(1);
        assertEquals(Speed.STANDARD, settings.getSpeed());
        settings.cycleSpeed(-1);
        assertEquals(Speed.FAST, settings.getSpeed());
        assertEquals(Tuning.FAST_FACTOR, settings.getSpeed().getFactor(), 0.0);
    }

    /**
     * The generic cycle wraps with steps larger than the number of values.
     */
    @Test
    void testCycleWrap()
    {
        assertEquals(Mode.CPU, Settings.cycle(Mode.values(), Mode.CPU, Mode.values().length));
        assertEquals(Mode.SOLO, Settings.cycle(Mode.values(), Mode.CPU, -1));
        assertEquals(View.VERTICAL, Settings.cycle(View.values(), View.HORIZONTAL, -1));
    }

    /**
     * Rotating switches between the two views.
     */
    @Test
    void testRotate()
    {
        final Settings settings = new Settings();

        settings.rotate();
        assertEquals(View.VERTICAL, settings.getView());
        settings.rotate();
        assertEquals(View.HORIZONTAL, settings.getView());
    }

    /**
     * The label of a key drops the prefix and replaces underscores by spaces.
     */
    @Test
    void testLabel()
    {
        assertEquals("CONTROL LEFT", Settings.label(Key.CONTROL_LEFT));
        assertEquals("A", Settings.label(Key.A));
    }

    /**
     * Setting a key updates its code and its label.
     */
    @Test
    void testSetKey()
    {
        final Settings settings = new Settings();

        settings.setKey(Settings.KEY_SERVE, Key.CONTROL_LEFT);

        assertEquals(Key.CONTROL_LEFT, settings.getKey(Settings.KEY_SERVE));
        assertEquals("CONTROL LEFT", settings.getKeyLabel(Settings.KEY_SERVE));
        assertEquals(Key.UP, settings.getKey(Settings.KEY_UP));
    }

    /**
     * Setting a key already used by another slot gives that slot the previous key of the edited one.
     */
    @Test
    void testSetKeySwap()
    {
        final Settings settings = new Settings();

        settings.setKey(Settings.KEY_UP, Key.DOWN);

        assertEquals(Key.DOWN, settings.getKey(Settings.KEY_UP));
        assertEquals("DOWN", settings.getKeyLabel(Settings.KEY_UP));
        assertEquals(Key.UP, settings.getKey(Settings.KEY_DOWN));
        assertEquals("UP", settings.getKeyLabel(Settings.KEY_DOWN));
        assertEquals(Key.LEFT, settings.getKey(Settings.KEY_LEFT));
    }
}
