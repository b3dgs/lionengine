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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.showcase.MenuOption;
import com.b3dgs.lionengine.showcase.fell.ArmorGrade;
import com.b3dgs.lionengine.showcase.fell.Difficulty;
import com.b3dgs.lionengine.showcase.fell.Duel;
import com.b3dgs.lionengine.showcase.fell.Loadout;
import com.b3dgs.lionengine.showcase.fell.Phase;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.showcase.fell.Weapon;
import com.b3dgs.lionengine.showcase.fell.app.input.PlayerKeys;
import com.b3dgs.lionengine.showcase.fell.app.save.Gore;
import com.b3dgs.lionengine.showcase.fell.app.save.Mode;
import com.b3dgs.lionengine.showcase.fell.app.save.Settings;
import com.b3dgs.lionengine.showcase.fell.app.stage.Stage;

/**
 * Tests of {@link MenuScene}, {@link MenuPages}, {@link Armory} and {@link Attract}: every page and every option, the
 * loadouts always valid, the keys captured, and the duel behind the menu (ADR-0504).
 */
final class MenuSceneTest
{
    /** Most of the cycle of the hours that passes while a row is changed a few times. */
    private static final double HOUR_STEP = 0.01;

    /** The game. */
    private FellRig rig;
    /** The settings. */
    private Settings settings;

    /**
     * Creates the game, the menu shown.
     */
    @BeforeEach
    void create()
    {
        rig = new FellRig();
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
     * Checks that the page shown is inside its frame, above the help line.
     *
     * @param rows The number of rows expected.
     */
    private void checkPage(int rows)
    {
        final MenuScene menu = rig.getMenu();
        assertEquals(rows, menu.size());
        assertTrue(menu.getFrame()[1] <= menu.getBounds(0)[0]);
        assertTrue(menu.getFrame()[3] >= menu.getBounds(rows - 1)[1]);
        assertTrue(menu.getFrame()[3] <= 336);
        assertTrue(menu.getFrame()[2] <= Armory.LEFT);
        assertTrue(Armory.LEFT + Armory.WIDTH < Game.WIDTH);
    }

    /**
     * The menu opens on play; the main page has what changes the play above it, one empty row apart.
     */
    @Test
    void testMain()
    {
        final MenuScene menu = rig.getMenu();
        assertEquals(Options.PLAY, menu.getSelected());
        checkPage(10);
        assertEquals(MenuScene.LAYOUT.row(), menu.getBounds(6)[0] - menu.getBounds(5)[1]);
        assertEquals("VS CPU", menu.getValue(0));
        assertEquals("NORMAL", menu.getValue(1));
        assertEquals("2", menu.getValue(2));
        assertEquals("RANDOM", menu.getValue(3));
        assertEquals("SWORD", menu.getValue(4));
        assertEquals("AXE", menu.getValue(5));
        assertTrue(rig.isShown("page.main", Palette.WHITE));
        assertTrue(rig.isShown("menu.help.main", Palette.PARCHMENT));
        assertEquals("CRIMSON: W A S D   ATTACK: F   BLOCK: G   JUMP: H", menu.getKeyLine(Side.LEFT));
        assertEquals("AZURE: UP LEFT DOWN RIGHT   ATTACK: J   BLOCK: K   JUMP: L", menu.getKeyLine(Side.RIGHT));
        assertTrue(rig.isDrawn(menu.getKeyLine(Side.LEFT), Palette.CRIMSON));
        assertFalse(rig.isDrawn(menu.getKeyLine(Side.RIGHT), Palette.AZURE));
    }

    /**
     * The mode chooses who plays: the difficulty applies while the computer plays, and the keys of the players that
     * play are shown.
     */
    @Test
    void testMode()
    {
        final MenuScene menu = rig.getMenu();
        rig.choose(Options.MODE);
        rig.tap(Key.RIGHT);
        assertEquals(Mode.TWO_PLAYERS, settings.getMode());
        assertFalse(menu.isActive(1));
        assertTrue(rig.isDrawn(menu.getKeyLine(Side.LEFT), Palette.CRIMSON));
        assertTrue(rig.isDrawn(menu.getKeyLine(Side.RIGHT), Palette.AZURE));
        rig.tap(Key.DOWN);
        assertEquals(Options.ROUNDS, menu.getSelected());
        rig.tap(Key.RIGHT);
        assertEquals("3", menu.getValue(2));
        rig.tap(Key.RIGHT);
        assertEquals(1, settings.getRounds());

        rig.choose(Options.MODE);
        rig.tap(Key.RIGHT);
        assertEquals("CPU VS CPU", menu.getValue(0));
        assertFalse(rig.isDrawn(menu.getKeyLine(Side.LEFT), Palette.CRIMSON));
        rig.tap(Key.DOWN);
        assertEquals(Options.DIFFICULTY, menu.getSelected());
        rig.tap(Key.RIGHT);
        assertEquals(Difficulty.HARD, settings.getDifficulty());
        assertEquals("HARD", menu.getValue(1));
    }

    /**
     * The weather is chosen after the rounds, among five; the stage behind the menu comes to it at once, its hour and
     * the duel going on.
     */
    @Test
    void testWeather()
    {
        final MenuScene menu = rig.getMenu();
        final Stage stage = rig.getGame().getStage();
        final Duel duel = rig.getGame().getAttract().getDuel();
        assertEquals(Stage.WEATHER_RANDOM, stage.getWeather());
        rig.frames(60);
        final double hour = stage.getHour();
        final long seed = duel.getSettings().seed();
        rig.choose(Options.WEATHER);
        assertEquals("WEATHER", menu.getLabel(3));
        final String[] values = {"CLEAR", "RAIN", "STORM", "SNOW", "FOG", "DUST", "RANDOM"};
        final int[] kinds =
        {
            Stage.WEATHER_CLEAR,
            Stage.WEATHER_RAIN,
            Stage.WEATHER_STORM,
            Stage.WEATHER_SNOW,
            Stage.WEATHER_FOG,
            Stage.WEATHER_DUST,
            Stage.WEATHER_RANDOM
        };
        for (int i = 0; i < values.length; i++)
        {
            rig.tap(Key.RIGHT);
            assertEquals(values[i], menu.getValue(3));
            assertEquals(kinds[i], stage.getWeather());
            assertTrue((stage.getHour() - hour + 1.0) % 1.0 < HOUR_STEP, "The hour goes on");
        }
        assertEquals(seed, duel.getSettings().seed());
    }

    /**
     * A page teaches the special attacks and the counterattack: the zones of each, and what the chosen one does.
     */
    @Test
    void testMoves()
    {
        final MenuScene menu = rig.getMenu();
        rig.openPage(Options.MOVES);
        assertEquals(MenuPages.MOVES, menu.getPage());
        checkPage(6);
        assertTrue(rig.isShown("page.moves", Palette.WHITE));
        assertTrue(rig.isShown("menu.moves", Palette.PARCHMENT));
        final String[] names = {"SCYTHE", "SPLITTER", "LUNGE", "CRUSHER", "COUNTER"};
        final String[] zones = {"HIGH FRONT LOW", "LOW LOW HIGH", "FRONT LOW FRONT", "LOW FRONT HIGH", "AFTER A BLOCK"};
        final String[] effects = {"scythe", "splitter", "lunge", "crusher", "counter"};
        for (int i = 0; i < names.length; i++)
        {
            assertEquals(names[i], menu.getLabel(i));
            assertEquals(zones[i], menu.getValue(i));
            assertTrue(rig.isShown("move." + effects[i], Palette.GOLD));
            rig.tap(Key.ENTER);
            assertEquals(MenuPages.MOVES, menu.getPage());
            rig.tap(Key.DOWN);
        }
        assertFalse(rig.isShown("move.counter", Palette.GOLD));
        rig.tap(Key.ENTER);
        assertEquals(MenuPages.MAIN, menu.getPage());
    }

    /**
     * A page arms each soldier; the shield is offered with a one-hand weapon only, so that no loadout is refused.
     */
    @Test
    void testArms()
    {
        final MenuScene menu = rig.getMenu();
        rig.openPage(Options.LEFT);
        assertEquals(MenuPages.ARM_LEFT, menu.getPage());
        checkPage(8);
        assertTrue(rig.isShown("page.arms.left", Palette.WHITE));
        assertTrue(rig.isShown("stat.damage", Palette.PARCHMENT));
        assertTrue(rig.isShown("stat.cost", Palette.PARCHMENT));
        assertEquals("SWORD", menu.getValue(0));
        assertEquals("SHIELD", menu.getLabel(1));
        assertEquals("WOODEN", menu.getValue(1));

        rig.choose(Options.find(MenuPages.ARM_LEFT, "option.shield"));
        rig.tap(Key.RIGHT);
        assertEquals("NONE", menu.getValue(1));
        rig.tap(Key.RIGHT);
        rig.tap(Key.UP);
        rig.tap(Key.RIGHT);
        rig.tap(Key.RIGHT);
        assertEquals(Weapon.GREATSWORD, settings.getLoadout(Side.LEFT).weapon());
        assertFalse(settings.getLoadout(Side.LEFT).shield());
        checkPage(7);
        assertEquals("HELMET", menu.getLabel(1));

        rig.tap(Key.DOWN);
        for (final String piece : new String[] {"helmet", "cuirass", "gauntlets", "greaves"})
        {
            assertEquals("option." + piece, menu.getSelected().label());
            rig.tap(Key.RIGHT);
            rig.tap(Key.DOWN);
        }
        assertEquals(Loadout.of(Weapon.GREATSWORD, false, ArmorGrade.PLATE), settings.getLoadout(Side.LEFT));

        final MenuOption<Game> random = Options.find(MenuPages.ARM_LEFT, "option.random");
        assertEquals(random, menu.getSelected());
        final Loadout before = settings.getLoadout(Side.LEFT);
        rig.tap(Key.ENTER);
        assertNotEquals(before, settings.getLoadout(Side.LEFT));

        rig.openPage(Options.RIGHT);
        assertEquals(MenuPages.ARM_RIGHT, menu.getPage());
        assertTrue(rig.isShown("page.arms.right", Palette.WHITE));
        assertEquals("AXE", menu.getValue(0));
        rig.tap(Key.ESCAPE);
        assertEquals(Options.RIGHT, menu.getSelected());
    }

    /**
     * The bars go from the least to the most of all loadouts, in the direction of what they show.
     */
    @Test
    void testBars()
    {
        final Armory armory = new Armory(rig.getGame());
        final Loadout light = Loadout.of(Weapon.SWORD, false, ArmorGrade.NONE);
        final Loadout heavy = Loadout.of(Weapon.GREATAXE, false, ArmorGrade.PLATE);

        assertTrue(armory.getShare(Armory.Stat.DAMAGE, light) < 0.2);
        assertEquals(1.0, armory.getShare(Armory.Stat.DAMAGE, heavy));
        assertEquals(1.0, armory.getShare(Armory.Stat.SWIFTNESS, light));
        assertEquals(1.0, armory.getShare(Armory.Stat.SPEED, light));
        assertEquals(1.0, armory.getShare(Armory.Stat.WEIGHT, Loadout.of(Weapon.AXE, true, ArmorGrade.PLATE)));
        assertEquals(1.0, armory.getShare(Armory.Stat.COST, heavy));
        for (final Weapon weapon : Weapon.values())
        {
            for (final ArmorGrade grade : ArmorGrade.values())
            {
                for (final Armory.Stat stat : Armory.Stat.values())
                {
                    final double share = armory.getShare(stat, Loadout.of(weapon, !weapon.isTwoHanded(), grade));
                    assertTrue(share > 0.0 && share <= 1.0, weapon + " " + grade + " " + stat + " " + share);
                }
            }
        }
    }

    /**
     * The options page changes the volumes, the gore, the rumble and the language, applied at once.
     */
    @Test
    void testOptions()
    {
        final MenuScene menu = rig.getMenu();
        rig.openPage(Options.OPTIONS);
        assertEquals(MenuPages.OPTIONS, menu.getPage());
        checkPage(11);
        rig.choose(Options.CRT);
        rig.tap(Key.RIGHT);
        assertTrue(rig.getGame().getDisplay().isCrtOn());
        rig.tap(Key.ENTER);
        assertEquals(MenuPages.CRT, menu.getPage());
        assertTrue(rig.isShown("page.crt", Palette.WHITE));
        rig.tap(Key.ESCAPE);

        rig.choose(Options.MUSIC);
        rig.tap(Key.LEFT);
        assertEquals(5, settings.getMusic());
        assertEquals("5", menu.getValue(3));
        rig.choose(Options.EFFECTS);
        rig.tap(Key.RIGHT);
        assertEquals(9, settings.getEffects());

        rig.choose(Options.GORE);
        assertEquals("FULL", menu.getValue(5));
        rig.tap(Key.LEFT);
        assertEquals(Gore.BLOOD, settings.getGore());
        assertTrue(rig.getGame().getFigures().isBlood());
        assertFalse(rig.getGame().getFigures().isCuts());
        rig.tap(Key.LEFT);
        assertFalse(rig.getGame().getFigures().isBlood());

        rig.choose(Options.RUMBLE);
        assertEquals("ON", menu.getValue(6));
        rig.tap(Key.RIGHT);
        assertEquals("OFF", menu.getValue(6));
        assertFalse(rig.getGame().getControls().isRumble());

        rig.choose(Options.LANGUAGE);
        rig.tap(Key.RIGHT);
        assertEquals("GORE", menu.getLabel(5));
        assertEquals("SANS", menu.getValue(5));
    }

    /**
     * A page of controls binds the next key pressed, which the way back cancels; the line of the main page follows.
     */
    @Test
    void testKeys()
    {
        final MenuScene menu = rig.getMenu();
        rig.openPage(Options.OPTIONS);
        rig.choose(Options.KEYS_LEFT);
        rig.tap(Key.ENTER);
        assertEquals(MenuPages.KEYS_LEFT, menu.getPage());
        checkPage(10);
        rig.choose(Options.find(MenuPages.KEYS_LEFT, "option.attack"));
        rig.tap(Key.ENTER);
        assertTrue(menu.isWaiting(menu.getSelected()));
        assertTrue(rig.isDrawn("PRESS THE NEW KEY FOR ATTACK  -  ESC OR PAD B: CANCEL", Palette.PARCHMENT));
        rig.tap(Key.ESCAPE);
        assertEquals(MenuPages.KEYS_LEFT, menu.getPage());
        assertEquals("F", menu.getValue(1 + PlayerKeys.ATTACK));
        rig.tap(Key.ENTER);
        rig.tap(Key.SPACE);
        assertEquals("SPACE", menu.getValue(1 + PlayerKeys.ATTACK));
        assertEquals("CRIMSON: W A S D   ATTACK: SPACE   BLOCK: G   JUMP: H", menu.getKeyLine(Side.LEFT));

        rig.tap(Key.ESCAPE);
        rig.choose(Options.KEYS_RIGHT);
        rig.tap(Key.ENTER);
        assertEquals(MenuPages.KEYS_RIGHT, menu.getPage());
        assertEquals("LEFT", menu.getValue(1 + PlayerKeys.WALK_LEFT));
        assertEquals("J", menu.getValue(1 + PlayerKeys.ATTACK));
    }

    /**
     * The duel is fought beside the options: the feet of both soldiers are in the free part of the frame for almost all
     * of the fights, over several duels.
     */
    @Test
    void testDuelBeside()
    {
        final Duel duel = rig.getGame().getAttract().getDuel();
        final int edge = rig.getMenu().getFrame()[2];
        int steps = 0;
        int hidden = 0;
        for (int i = 0; i < 12_000; i++)
        {
            rig.frames(1);
            if (duel.getPhase() == Phase.FIGHT)
            {
                steps++;
                for (final Side side : Side.values())
                {
                    final Stage stage = rig.getGame().getStage();
                    final double place = Attract.PLACE + duel.getSoldier(side).getX();
                    final double column = stage.getOriginX() + place * stage.getPixelsPerMeter();
                    hidden += column < edge || column > Game.WIDTH ? 1 : 0;
                }
            }
        }

        assertTrue(steps > 1000);
        assertTrue(hidden < steps / 20, hidden + " of " + steps);
    }

    /**
     * On a page that arms a soldier, that soldier stands where the duel is fought: the duel waits and is not drawn,
     * while the hours go on; it resumes on the other pages.
     */
    @Test
    void testDuelWaits()
    {
        final Duel duel = rig.getGame().getAttract().getDuel();
        rig.openPage(Options.LEFT);
        final double time = duel.getPhaseTime();
        final double hour = rig.getGame().getStage().getHour();
        rig.frames(30);
        assertEquals(time, duel.getPhaseTime());
        assertNotEquals(hour, rig.getGame().getStage().getHour());
        assertTrue(rig.getDrawn(Layers.FIGURES).size() > 5, "The soldier armed");
        assertTrue(Armory.BOTTOM < 180, "The bars are over the raised weapon");

        rig.tap(Key.ESCAPE);
        rig.frames(10);
        assertTrue(duel.getPhaseTime() > time);
    }

    /**
     * A duel of the computer plays behind the menu, the soldiers in any loadout, and another one follows its end.
     */
    @Test
    void testAttract()
    {
        final Duel duel = rig.getGame().getAttract().getDuel();
        assertEquals(1, duel.getSettings().rounds());
        assertEquals(Difficulty.HARD, duel.getSettings().leftCpu());
        final long seed = duel.getSettings().seed();

        rig.until(() -> duel.getPhase() == Phase.MATCH_END);
        rig.until(() -> duel.getPhase() == Phase.INTRO);

        assertNotEquals(seed, duel.getSettings().seed());
    }
}
