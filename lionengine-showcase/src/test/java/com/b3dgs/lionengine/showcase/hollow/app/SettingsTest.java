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
package com.b3dgs.lionengine.showcase.hollow.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.showcase.hollow.Tuning;

/**
 * Tests of the options chosen in the menu: the monsters to slay and the volumes, which wrap around (REQ-DOC-001,
 * ADR-0183).
 */
final class SettingsTest
{
    /** Music volume by default. */
    private static final int MUSIC = 6;
    /** Effects volume by default. */
    private static final int EFFECTS = 8;

    /** The settings. */
    private final Settings settings = new Settings();

    /**
     * Creates the test.
     */
    SettingsTest()
    {
        super();
    }

    /**
     * The options start at their defaults.
     */
    @Test
    void testDefaults()
    {
        assertEquals(Tuning.DEFAULT_FOES, settings.getFoes());
        assertEquals(MUSIC, settings.getMusic());
        assertEquals(EFFECTS, settings.getEffects());
    }

    /**
     * The monsters to slay go by steps of ten from ten to sixty, and wrap around in both directions.
     */
    @Test
    void testFoes()
    {
        settings.changeFoes(1);
        assertEquals(Tuning.DEFAULT_FOES + Tuning.FOES_STEP, settings.getFoes());
        settings.changeFoes(1);
        settings.changeFoes(1);
        assertEquals(Tuning.MAX_FOES, settings.getFoes());
        settings.changeFoes(1);
        assertEquals(Tuning.FOES_STEP, settings.getFoes());
        settings.changeFoes(-1);
        assertEquals(Tuning.MAX_FOES, settings.getFoes());
        settings.changeFoes(-1);
        assertEquals(Tuning.MAX_FOES - Tuning.FOES_STEP, settings.getFoes());
    }

    /**
     * The volumes go from zero to the largest and wrap around in both directions.
     */
    @Test
    void testVolumes()
    {
        for (int i = 0; i < Settings.MAX_VOLUME - MUSIC; i++)
        {
            settings.changeMusic(1);
        }
        assertEquals(Settings.MAX_VOLUME, settings.getMusic());
        settings.changeMusic(1);
        assertEquals(0, settings.getMusic());
        settings.changeMusic(-1);
        assertEquals(Settings.MAX_VOLUME, settings.getMusic());

        settings.changeEffects(1);
        assertEquals(EFFECTS + 1, settings.getEffects());
        settings.changeEffects(1);
        assertEquals(Settings.MAX_VOLUME, settings.getEffects());
        settings.changeEffects(1);
        assertEquals(0, settings.getEffects());
        settings.changeEffects(-1);
        assertEquals(Settings.MAX_VOLUME, settings.getEffects());
    }

    /**
     * The labels of the values are their digits, and the same string each time.
     */
    @Test
    void testLabels()
    {
        assertEquals("0", Settings.label(0));
        assertEquals("30", Settings.label(Tuning.DEFAULT_FOES));
        assertEquals("60", Settings.label(Tuning.MAX_FOES));
        assertSame(Settings.label(Settings.MAX_VOLUME), Settings.label(Settings.MAX_VOLUME));
    }
}
