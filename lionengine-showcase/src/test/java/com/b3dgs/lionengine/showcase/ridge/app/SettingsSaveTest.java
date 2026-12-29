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
package com.b3dgs.lionengine.showcase.ridge.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.showcase.Language;
import com.b3dgs.lionengine.showcase.SettingsFixture;
import com.b3dgs.lionengine.showcase.ridge.Skill;
import com.b3dgs.lionengine.showcase.ridge.app.save.Land;
import com.b3dgs.lionengine.showcase.ridge.app.save.Mode;
import com.b3dgs.lionengine.showcase.ridge.app.save.Settings;

/**
 * Tests that Windfall Ridge keeps its settings between two runs: every option and the matches won come back from the
 * file of the last run, and what cannot be read gives the defaults with a warning (REQ-SAVE-006, REQ-SAVE-007).
 */
final class SettingsSaveTest
{
    /** Name of the game: the folder of its settings file. */
    private static final String NAME = "ridge";

    /** The saves, which stay between the starts of a test. */
    private final SettingsFixture saves = new SettingsFixture();

    /**
     * Every option comes back, with the matches won, shown by the menu.
     */
    @Test
    void testComeBack()
    {
        try (RidgeRig rig = new RidgeRig(saves))
        {
            final Settings settings = rig.getGame().getSettings();
            settings.cycleMode(1);
            settings.cycleSkill(1);
            settings.cycleLand(-1);
            settings.changeMusic(1);
            settings.changeEffects(3);
            settings.toggleRumble();
            settings.addWin();
            settings.addWin();
            rig.getGame().getStrings().setLanguage(Language.ITALIAN);
            rig.openPage(Options.OPTIONS);
            assertEquals(1, saves.getWrites(NAME));
        }

        try (RidgeRig rig = new RidgeRig(saves))
        {
            final Settings settings = rig.getGame().getSettings();
            assertEquals(0, saves.getWarnings(), saves.getMessages().toString());
            assertEquals(Mode.TWO_PLAYERS, settings.getMode());
            assertEquals(Skill.HARD, settings.getSkill());
            assertEquals(Land.BLUFFS, settings.getLand());
            assertEquals(7, settings.getMusic());
            assertEquals(0, settings.getEffects());
            assertFalse(settings.isRumble());
            assertEquals(2, settings.getWins(Skill.HARD));
            assertEquals(0, settings.getWins(Skill.EASY));
            assertEquals(Language.ITALIAN, rig.getGame().getStrings().getLanguage());
            assertTrue(rig.isDrawn("VITTORIE   FACILE 0   NORMALE 0   DIFFICILE 2", Palette.CREAM));
            rig.play();
            rig.tap(Key.P);
            assertEquals(1, saves.getWrites(NAME));
        }
    }

    /**
     * A file cut in the middle gives the defaults and a warning.
     */
    @Test
    void testCorrupt()
    {
        saves.put(NAME, "{\n  \"format\": \"showcase.ridge.settings\",\n  \"version\": 1,\n  \"mode\": ");
        try (RidgeRig rig = new RidgeRig(saves))
        {
            assertEquals(1, saves.getWarnings(), saves.getMessages().toString());
            assertEquals(Mode.ONE_PLAYER, rig.getGame().getSettings().getMode());
        }
    }

    /**
     * A value the game does not offer gives the default of that option alone.
     */
    @Test
    void testNotOffered()
    {
        saves.put(NAME,
                  "{\"format\": \"showcase.ridge.settings\", \"version\": 1, \"mode\": \"DUEL\", \"skill\": \"EASY\","
                        + " \"land\": \"MOON\", \"music\": 11, \"effects\": 2, \"rumble\": 3, \"wins_easy\": -1,"
                        + " \"wins_hard\": 4}");
        try (RidgeRig rig = new RidgeRig(saves))
        {
            final Settings settings = rig.getGame().getSettings();
            assertEquals(5, saves.getWarnings(), saves.getMessages().toString());
            assertEquals(Mode.ONE_PLAYER, settings.getMode());
            assertEquals(Skill.EASY, settings.getSkill());
            assertEquals(Land.RANDOM, settings.getLand());
            assertEquals(6, settings.getMusic());
            assertEquals(2, settings.getEffects());
            assertTrue(settings.isRumble());
            assertEquals(0, settings.getWins(Skill.EASY));
            assertEquals(4, settings.getWins(Skill.HARD));
        }
    }
}
