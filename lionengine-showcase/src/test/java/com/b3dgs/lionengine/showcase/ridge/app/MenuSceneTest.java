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

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.showcase.ridge.Landscape;
import com.b3dgs.lionengine.showcase.ridge.Match;
import com.b3dgs.lionengine.showcase.ridge.Phase;
import com.b3dgs.lionengine.showcase.ridge.Seat;
import com.b3dgs.lionengine.showcase.ridge.Skill;
import com.b3dgs.lionengine.showcase.ridge.Tuning;
import com.b3dgs.lionengine.showcase.ridge.app.save.Land;
import com.b3dgs.lionengine.showcase.ridge.app.save.Mode;
import com.b3dgs.lionengine.showcase.ridge.app.save.Settings;

/**
 * Tests of the menu and of the match behind it: both pages, every option of the game, and the help of the device used.
 */
final class MenuSceneTest
{
    /** The game. */
    private RidgeRig rig;
    /** The menu. */
    private MenuScene menu;
    /** The settings. */
    private Settings settings;

    /**
     * Creates the game, the menu shown.
     */
    @BeforeEach
    void create()
    {
        rig = new RidgeRig();
        menu = rig.getMenu();
        settings = rig.getGame().getSettings();
    }

    /**
     * Releases the game.
     */
    @AfterEach
    void close()
    {
        rig.close();
    }

    /**
     * The menu opens on play, with the defaults, the keys and the matches won; every row is inside its frame.
     */
    @Test
    void testMain()
    {
        assertEquals(Options.PLAY, menu.getSelected());
        assertEquals(7, menu.size());
        assertEquals("1 PLAYER", menu.getValue(0));
        assertEquals("NORMAL", menu.getValue(1));
        assertEquals("RANDOM", menu.getValue(2));
        assertTrue(menu.getFrame()[3] >= menu.getBounds(6)[1]);
        assertTrue(rig.isShown("page.main", Palette.CREAM));
        assertTrue(rig.isShown("menu.help.main", Palette.GOLD));
        assertTrue(rig.isShown("help.cart", Palette.CREAM));
        assertTrue(rig.isDrawn("WINS   EASY 0   NORMAL 0   HARD 0", Palette.CREAM));
    }

    /**
     * Every option of the main page cycles; the skill applies while the computer plays, and the landscape is shown at
     * once.
     */
    @Test
    void testPlayOptions()
    {
        rig.choose(Options.MODE);
        rig.tap(Key.RIGHT);
        assertEquals(Mode.TWO_PLAYERS, settings.getMode());
        assertFalse(menu.isActive(1));
        rig.tap(Key.RIGHT);
        assertEquals("DEMO", menu.getValue(0));
        assertTrue(menu.isActive(1));
        rig.tap(Key.RIGHT);
        assertEquals(Mode.ONE_PLAYER, settings.getMode());

        rig.choose(Options.SKILL);
        rig.tap(Key.RIGHT);
        assertEquals(Skill.HARD, settings.getSkill());
        assertEquals("HARD", menu.getValue(1));

        rig.choose(Options.LAND);
        final Match match = rig.getGame().getAttract().getMatch();
        for (final Landscape landscape : Landscape.values())
        {
            rig.tap(Key.RIGHT);
            assertEquals(landscape.name(), settings.getLand().name());
            assertEquals(landscape, match.getLandscape());
        }
        rig.tap(Key.RIGHT);
        assertEquals(Land.RANDOM, settings.getLand());
    }

    /**
     * Every option of the game on the options page changes its setting, and back shows the main page.
     */
    @Test
    void testOptions()
    {
        rig.openPage(Options.OPTIONS);
        assertEquals(8, menu.size());
        assertTrue(menu.getFrame()[3] >= menu.getBounds(7)[1]);
        assertTrue(menu.getFrame()[3] < 336);
        assertTrue(rig.isShown("page.options", Palette.CREAM));
        assertTrue(rig.isShown("menu.help", Palette.GOLD));
        rig.choose(Options.MUSIC);
        rig.tap(Key.RIGHT);
        assertEquals(7, settings.getMusic());
        assertEquals("7", menu.getValue(3));
        rig.choose(Options.EFFECTS);
        rig.tap(Key.LEFT);
        assertEquals(7, settings.getEffects());
        rig.choose(Options.RUMBLE);
        rig.tap(Key.RIGHT);
        assertFalse(settings.isRumble());
        assertEquals("OFF", menu.getValue(5));
        rig.tap(Key.ESCAPE);
        assertEquals(MenuPages.MAIN, menu.getPage());
    }

    /**
     * The match behind the menu is played by the computer, and another one starts after its end.
     */
    @Test
    void testAttract()
    {
        final Match match = rig.getGame().getAttract().getMatch();
        assertEquals(Seat.COMPUTER, match.getSeat(0));
        assertEquals(Seat.COMPUTER, match.getSeat(1));
        rig.until(() -> match.getPhase() == Phase.OVER);
        rig.until(() -> match.getPhase() == Phase.READY);
        assertEquals(Tuning.CREW_CARTS, match.getLeft(0));
        assertEquals(Tuning.CREW_CARTS, match.getLeft(1));
    }

    /**
     * A gamepad plays the menu, whose help then names its buttons, until a key is pressed.
     */
    @Test
    void testGamepad()
    {
        rig.getPad(1).connect();
        rig.getPad(1).press(GamepadButton.DPAD_DOWN);
        rig.frames(2);
        rig.getPad(1).release(GamepadButton.DPAD_DOWN);
        rig.frames(1);
        assertEquals(Options.NETWORK, menu.getSelected());
        rig.getPad(1).press(GamepadButton.DPAD_DOWN);
        rig.frames(2);
        rig.getPad(1).release(GamepadButton.DPAD_DOWN);
        rig.frames(1);
        assertEquals(Options.OPTIONS, menu.getSelected());
        assertTrue(rig.isShown("menu.help.main.pad", Palette.GOLD));
        assertTrue(rig.isShown("help.pad.shot", Palette.CREAM));
        rig.getPad(1).press(GamepadButton.A);
        rig.frames(2);
        assertEquals(MenuPages.OPTIONS, menu.getPage());
        assertTrue(rig.isShown("menu.help.pad", Palette.GOLD));
        rig.tap(Key.DOWN);
        assertTrue(rig.isShown("menu.help", Palette.GOLD));
    }
}
