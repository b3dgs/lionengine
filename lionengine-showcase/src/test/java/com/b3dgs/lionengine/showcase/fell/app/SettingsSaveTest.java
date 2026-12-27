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
package com.b3dgs.lionengine.showcase.fell.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.platform.PlatformEvent;
import com.b3dgs.lionengine.showcase.Language;
import com.b3dgs.lionengine.showcase.SettingsFixture;
import com.b3dgs.lionengine.showcase.fell.ArmorGrade;
import com.b3dgs.lionengine.showcase.fell.Difficulty;
import com.b3dgs.lionengine.showcase.fell.Loadout;
import com.b3dgs.lionengine.showcase.fell.Move;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.showcase.fell.Weapon;
import com.b3dgs.lionengine.showcase.fell.app.input.PadButtons;
import com.b3dgs.lionengine.showcase.fell.app.input.PlayerKeys;
import com.b3dgs.lionengine.showcase.fell.app.save.Device;
import com.b3dgs.lionengine.showcase.fell.app.save.Gore;
import com.b3dgs.lionengine.showcase.fell.app.save.Mode;
import com.b3dgs.lionengine.showcase.fell.app.save.Settings;
import com.b3dgs.lionengine.showcase.fell.app.save.Weather;
import com.b3dgs.lionengine.showcase.fell.app.stage.Stage;

/**
 * Tests that Crimson Fell keeps its settings between two runs: every option comes back from the file of the last run
 * and is applied, a file that cannot be read gives the defaults with a warning, and nothing is written during a match
 * (REQ-SAVE-006, REQ-SAVE-007, ADR-0193).
 */
final class SettingsSaveTest
{
    /** Name of the game: the folder of its settings file. */
    private static final String NAME = "fell";

    /** The saves, which stay between the starts of a test. */
    private final SettingsFixture saves = new SettingsFixture();

    /**
     * Starts the game on the saves.
     *
     * @return The game, its menu shown.
     */
    private FellRig start()
    {
        return new FellRig(saves, false);
    }

    /**
     * Every option, the loadouts and the keys come back, and are applied.
     */
    @Test
    void testComeBack()
    {
        try (FellRig rig = start())
        {
            assertEquals(0, saves.getWarnings());
            final Settings settings = rig.getGame().getSettings();
            rig.choose(Options.MODE);
            rig.tap(Key.RIGHT);
            assertEquals(0, saves.getWrites(NAME));
            settings.cycleDifficulty(1);
            settings.cycleRounds(1);
            settings.cycleWeather(-1);
            settings.cycleGore(-1);
            settings.changeMusic(1);
            settings.changeEffects(1);
            settings.toggleRumble();
            settings.cycleDevice(Side.LEFT, 1);
            settings.cycleDevice(Side.RIGHT, 2);
            settings.setLoadout(Side.LEFT, Loadout.of(Weapon.GREATAXE, false, ArmorGrade.PLATE));
            settings.setLoadout(Side.RIGHT, Loadout.of(Weapon.SWORD, true, ArmorGrade.NONE));
            settings.getKeys().set(PlayerKeys.getSlot(Side.RIGHT, PlayerKeys.ATTACK), Key.M);
            settings.getButtons(Side.RIGHT).set(PadButtons.ATTACK, GamepadAxis.RIGHT_TRIGGER);
            rig.getGame().getStrings().setLanguage(Language.ITALIAN);
            rig.openPage(Options.OPTIONS);
            assertEquals(1, saves.getWrites(NAME));
        }
        final int warnings = saves.getWarnings();

        try (FellRig rig = start())
        {
            final Settings settings = rig.getGame().getSettings();
            assertEquals(warnings, saves.getWarnings());
            assertEquals(Mode.TWO_PLAYERS, settings.getMode());
            assertEquals(Difficulty.HARD, settings.getDifficulty());
            assertEquals(3, settings.getRounds());
            assertEquals(Weather.DUST, settings.getWeather());
            assertEquals(Gore.BLOOD, settings.getGore());
            assertEquals(Stage.WEATHER_DUST, rig.getGame().getStage().getWeather());
            assertEquals(7, settings.getMusic());
            assertEquals(9, settings.getEffects());
            assertFalse(settings.isRumble());
            assertEquals(Device.KEYBOARD, settings.getDevice(Side.LEFT));
            assertEquals(Device.PAD_1, settings.getDevice(Side.RIGHT));
            assertEquals(Loadout.of(Weapon.GREATAXE, false, ArmorGrade.PLATE), settings.getLoadout(Side.LEFT));
            assertEquals(Loadout.of(Weapon.SWORD, true, ArmorGrade.NONE), settings.getLoadout(Side.RIGHT));
            assertEquals(Language.ITALIAN, rig.getGame().getStrings().getLanguage());
            assertFalse(rig.getGame().getControls().isRumble());
            assertFalse(rig.getGame().getFigures().isCuts());
            assertTrue(rig.getGame().getFigures().isBlood());

            final PlayScene scene = rig.play();
            rig.frames(150);
            rig.getPad(0).connect();
            rig.getPad(0).axis(GamepadAxis.RIGHT_TRIGGER, 1.0);
            rig.frames(1);
            assertEquals(Move.WINDUP,
                         scene.getBout().getDuel().getSoldier(Side.RIGHT).getMove());
            assertEquals(1, saves.getWrites(NAME));
        }
    }

    /**
     * An option changed is written when the application goes to the background, once.
     */
    @Test
    void testBackground()
    {
        try (FellRig rig = start())
        {
            rig.getGame().getSettings().cycleGore(1);
            rig.getPlatform().post(PlatformEvent.Kind.BACKGROUND);
            rig.frames(1);
            rig.getPlatform().post(PlatformEvent.Kind.FOREGROUND);
            rig.frames(1);
            assertEquals(1, saves.getWrites(NAME));
            assertTrue(saves.get(NAME).contains("\"gore\": \"OFF\""));
            assertTrue(saves.get(NAME).contains("\"crimson\""));
        }
    }

    /**
     * A file cut in the middle gives the defaults and a warning.
     */
    @Test
    void testCorrupt()
    {
        saves.put(NAME, "{\n  \"format\": \"showcase.fell.settings\",\n  \"version\": 1,\n  \"mode\": ");
        try (FellRig rig = start())
        {
            assertEquals(1, saves.getWarnings(), saves.getMessages().toString());
            assertEquals(Mode.VS_CPU, rig.getGame().getSettings().getMode());
            assertEquals(Loadout.DEFAULT, rig.getGame().getSettings().getLoadout(Side.LEFT));
        }
    }

    /**
     * A value the game does not offer gives the default of that option, and a shield no hand can hold is left.
     */
    @Test
    void testNotOffered()
    {
        saves.put(NAME,
                  "{\"format\": \"showcase.fell.settings\", \"version\": 1, \"mode\": \"ARENA\", \"rounds\": 9,"
                        + " \"weather\": \"HAIL\","
                        + " \"music\": 2, \"crimson\": {\"weapon\": \"GREATSWORD\", \"shield\": true,"
                        + " \"helmet\": \"MITHRIL\", \"greaves\": \"PLATE\"},"
                        + " \"crimson_device\": \"PAD_2\", \"azure_device\": \"PAD_2\","
                        + " \"crimson_buttons\": [\"GAMEPAD_X\", \"GAMEPAD_START\", \"GAMEPAD_A\"], \"keys\": [\"KEY_A\"]}");
        try (FellRig rig = start())
        {
            final Settings settings = rig.getGame().getSettings();
            assertEquals(6, saves.getWarnings(), saves.getMessages().toString());
            assertEquals(Mode.VS_CPU, settings.getMode());
            assertEquals(2, settings.getRounds());
            assertEquals(Weather.RANDOM, settings.getWeather());
            assertEquals(2, settings.getMusic());
            final Loadout loadout = settings.getLoadout(Side.LEFT);
            assertEquals(Weapon.GREATSWORD, loadout.weapon());
            assertFalse(loadout.shield());
            assertEquals(ArmorGrade.LEATHER, loadout.helmet());
            assertEquals(ArmorGrade.PLATE, loadout.greaves());
            assertEquals(Key.F, settings.getKeys().get(PlayerKeys.ATTACK));
            assertEquals(Device.PAD_2, settings.getDevice(Side.LEFT));
            assertEquals(GamepadButton.B, settings.getButtons(Side.LEFT).get(PadButtons.BLOCK));
            assertEquals(Device.AUTO, settings.getDevice(Side.RIGHT), "Two players never share a gamepad");
        }
    }
}
