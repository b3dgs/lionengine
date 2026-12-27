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
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.showcase.fell.ArmorGrade;
import com.b3dgs.lionengine.showcase.fell.Combo;
import com.b3dgs.lionengine.showcase.fell.Duel;
import com.b3dgs.lionengine.showcase.fell.Loadout;
import com.b3dgs.lionengine.showcase.fell.Move;
import com.b3dgs.lionengine.showcase.fell.Phase;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.showcase.fell.Soldier;
import com.b3dgs.lionengine.showcase.fell.Tuning;
import com.b3dgs.lionengine.showcase.fell.Weapon;
import com.b3dgs.lionengine.showcase.fell.Zone;
import com.b3dgs.lionengine.showcase.fell.app.input.PadButtons;

/**
 * Plays Crimson Fell with two gamepads: the menu, a match, the pause from either of them, the rumble of the soldier
 * hit, and the hot plug (REQ-IN-002, REQ-IN-004, REQ-IN-005, REQ-IN-007).
 */
final class GamepadGameTest
{
    /** The game. */
    private FellRig rig;

    /**
     * Creates the game, the menu shown, two gamepads plugged in.
     */
    @BeforeEach
    void create()
    {
        rig = new FellRig();
        rig.getPad(0).connect();
        rig.getPad(1).connect();
        rig.getGame().getSettings().cycleMode(1);
        rig.frames(1);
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
     * Starts a match from the menu with the first gamepad and waits for the fight.
     *
     * @return The duel.
     */
    private Duel fight()
    {
        rig.tap(0, GamepadButton.A);
        final Duel duel = rig.getPlay().getBout().getDuel();
        rig.until(() -> duel.getPhase() == Phase.FIGHT);
        return duel;
    }

    /**
     * The first gamepad plays the menu with the pad, the stick and the buttons, whose line replaces the keys.
     */
    @Test
    void testMenu()
    {
        final MenuScene menu = rig.getMenu();
        assertTrue(menu.getKeyLine(Side.LEFT).startsWith("GAMEPAD"));
        assertTrue(rig.isDrawn(menu.getKeyLine(Side.RIGHT), Palette.AZURE));
        rig.tap(0, GamepadButton.DPAD_DOWN);
        assertEquals(Options.MOVES, menu.getSelected());
        rig.getPad(0).axis(GamepadAxis.LEFT_Y, -1.0);
        rig.frames(1);
        rig.getPad(0).axis(GamepadAxis.LEFT_Y, 0.0);
        rig.frames(1);
        assertEquals(Options.PLAY, menu.getSelected());
        rig.tap(0, GamepadButton.DPAD_DOWN);
        rig.tap(0, GamepadButton.DPAD_DOWN);
        rig.tap(0, GamepadButton.A);
        assertEquals(MenuPages.OPTIONS, menu.getPage());
        rig.tap(0, GamepadButton.B);
        assertEquals(MenuPages.MAIN, menu.getPage());
        rig.getPad(1).disconnect();
        rig.frames(1);
        assertTrue(menu.getKeyLine(Side.RIGHT).startsWith("AZURE"));
    }

    /**
     * The second gamepad plays the menu too, whose help names its buttons until a key is pressed.
     */
    @Test
    void testMenuSecond()
    {
        assertTrue(rig.isShown("menu.help.main", Palette.PARCHMENT));
        rig.tap(1, GamepadButton.DPAD_DOWN);
        assertEquals(Options.MOVES, rig.getMenu().getSelected());
        assertTrue(rig.isShown("menu.help.main.pad", Palette.PARCHMENT));
        rig.tap(1, GamepadButton.A);
        assertEquals(MenuPages.MOVES, rig.getMenu().getPage());
        assertTrue(rig.isShown("menu.help.pad", Palette.PARCHMENT));
        rig.tap(1, GamepadButton.B);
        assertEquals(MenuPages.MAIN, rig.getMenu().getPage());
        rig.tap(Key.UP);
        assertTrue(rig.isShown("menu.help.main", Palette.PARCHMENT));
    }

    /**
     * The page of the controls gives a player a device, and tells the gamepads plugged in; a gamepad gives up the key
     * it cannot bind.
     */
    @Test
    void testDevices()
    {
        final MenuScene menu = rig.getMenu();
        rig.openPage(Options.OPTIONS);
        rig.choose(Options.KEYS_LEFT);
        rig.tap(0, GamepadButton.A);
        assertEquals(MenuPages.KEYS_LEFT, menu.getPage());
        assertEquals("PLAYS WITH", menu.getLabel(0));
        assertEquals("AUTO", menu.getValue(0));
        assertTrue(rig.isDrawn("PAD 1: ON   PAD 2: ON", Palette.PARCHMENT));
        rig.tap(0, GamepadButton.DPAD_RIGHT);
        assertEquals("KEYBOARD", menu.getValue(0));
        assertTrue(menu.getKeyLine(Side.LEFT).startsWith("CRIMSON"));

        rig.tap(0, GamepadButton.DPAD_DOWN);
        for (final int button : new int[] {GamepadButton.B, GamepadButton.BACK})
        {
            rig.tap(0, GamepadButton.A);
            assertTrue(menu.isWaiting(menu.getSelected()));
            rig.tap(0, button);
            assertFalse(menu.isWaiting(menu.getSelected()));
            assertEquals(MenuPages.KEYS_LEFT, menu.getPage());
            assertEquals("A", menu.getValue(1));
        }
    }

    /**
     * A page binds the buttons of a player to the next one pressed, a trigger included: a button of another action
     * takes its place, and what cannot be chosen is ignored; the back button and {@code ESCAPE} cancel.
     */
    @Test
    void testButtons()
    {
        final MenuScene menu = rig.getMenu();
        rig.openPage(Options.OPTIONS);
        rig.choose(Options.KEYS_LEFT);
        rig.tap(0, GamepadButton.A);
        rig.choose(Options.find(MenuPages.KEYS_LEFT, "option.buttons"));
        rig.tap(0, GamepadButton.A);
        assertEquals(MenuPages.PAD_LEFT, menu.getPage());
        assertTrue(rig.isShown("page.buttons.left", Palette.WHITE));
        assertEquals("X", menu.getValue(PadButtons.ATTACK));

        rig.tap(0, GamepadButton.A);
        assertTrue(rig.isShown("menu.capture.pad", Palette.PARCHMENT));
        rig.tap(0, GamepadButton.START);
        rig.tap(0, GamepadButton.DPAD_DOWN);
        rig.tap(Key.SPACE);
        assertTrue(menu.isWaiting(menu.getSelected()));
        rig.tap(0, GamepadButton.B);
        assertEquals(MenuPages.PAD_LEFT, menu.getPage());
        assertEquals("B", menu.getValue(PadButtons.ATTACK));
        assertEquals("X", menu.getValue(PadButtons.BLOCK));

        rig.tap(0, GamepadButton.A);
        rig.tap(0, GamepadButton.BACK);
        rig.tap(0, GamepadButton.A);
        rig.tap(Key.ESCAPE);
        assertFalse(menu.isWaiting(menu.getSelected()));
        assertEquals(MenuPages.PAD_LEFT, menu.getPage());
        assertEquals("B", menu.getValue(PadButtons.ATTACK));

        rig.tap(0, GamepadButton.A);
        rig.getPad(0).axis(GamepadAxis.RIGHT_TRIGGER, 1.0);
        rig.frames(1);
        rig.getPad(0).axis(GamepadAxis.RIGHT_TRIGGER, 0.0);
        rig.frames(1);
        assertEquals("RT", menu.getValue(PadButtons.ATTACK));
        assertTrue(menu.getKeyLine(Side.LEFT).endsWith("RT: ATTACK   X: BLOCK   A: JUMP"));
        assertTrue(menu.getKeyLine(Side.RIGHT).endsWith("X: ATTACK   B: BLOCK   A: JUMP"));
    }

    /**
     * The crimson player on the keyboard, the azure one on the only gamepad: each plays its own soldier; the gamepad
     * unplugged pauses the match, and the line tells the keys again.
     */
    @Test
    void testKeyboardAgainstGamepad()
    {
        rig.getPad(1).disconnect();
        final Game game = rig.getGame();
        game.getSettings().cycleDevice(Side.LEFT, 1);
        game.getSettings().cycleDevice(Side.RIGHT, 2);
        game.applyDevices();
        final Duel duel = fight();
        rig.tap(0, GamepadButton.X);
        assertEquals(Move.WINDUP, duel.getSoldier(Side.RIGHT).getMove());
        assertEquals(Move.STAND, duel.getSoldier(Side.LEFT).getMove());
        rig.tap(Key.F);
        assertEquals(Move.WINDUP, duel.getSoldier(Side.LEFT).getMove());

        rig.tap(0, GamepadButton.START);
        assertTrue(rig.isShown("play.resume.pad", Palette.PARCHMENT));
        rig.tap(0, GamepadButton.A);
        assertFalse(rig.getPlay().isPaused());
        rig.getPad(0).disconnect();
        rig.frames(1);
        assertTrue(rig.getPlay().isPaused());
        assertTrue(rig.isShown("play.resume", Palette.PARCHMENT));
    }

    /**
     * A gamepad nobody plays with does not pause when it is unplugged.
     */
    @Test
    void testIdleUnplugged()
    {
        final Game game = rig.getGame();
        game.getSettings().cycleDevice(Side.LEFT, 1);
        game.getSettings().cycleDevice(Side.RIGHT, 3);
        game.applyDevices();
        fight();
        rig.getPad(0).disconnect();
        rig.frames(1);
        assertFalse(rig.getPlay().isPaused());
    }

    /**
     * Three attacks in the zones of a combination make a special attack with the pad and the button that attacks.
     */
    @Test
    void testCombo()
    {
        final Duel duel = fight();
        final Soldier left = duel.getSoldier(Side.LEFT);
        final int[] pad = {GamepadButton.DPAD_UP, GamepadButton.DPAD_RIGHT, GamepadButton.DPAD_DOWN};
        rig.getPad(0).press(GamepadButton.DPAD_RIGHT);
        rig.until(() -> duel.getSoldier(Side.RIGHT).getX() - left.getX() < Tuning.BODY + 0.4);
        rig.getPad(0).release(GamepadButton.DPAD_RIGHT);
        for (final int arm : pad)
        {
            assertNull(left.getTechnique().getSpecial());
            rig.getPad(0).press(arm);
            rig.frames(6);
            rig.tap(0, GamepadButton.X);
            rig.until(() -> left.getMove() == Move.WINDUP);
            rig.getPad(0).release(arm);
            if (arm != GamepadButton.DPAD_DOWN)
            {
                rig.until(() -> left.getMove() != Move.WINDUP && left.getMove() != Move.STRIKE
                                && left.getMove() != Move.RECOVER);
            }
        }
        assertEquals(Combo.SCYTHE, left.getTechnique().getSpecial());
    }

    /**
     * Each gamepad plays its soldier; either one pauses, and {@code B} blocks during the fight but leaves the pause.
     */
    @Test
    void testFight()
    {
        final Duel duel = fight();
        rig.getPad(1).axis(GamepadAxis.LEFT_Y, 1.0);
        rig.getPad(1).press(GamepadButton.X);
        rig.frames(1);
        assertEquals(Move.WINDUP, duel.getSoldier(Side.RIGHT).getMove());
        assertEquals(Zone.LOW, duel.getSoldier(Side.RIGHT).getZone());
        assertEquals(Move.STAND, duel.getSoldier(Side.LEFT).getMove());
        rig.getPad(0).press(GamepadButton.B);
        rig.frames(2);
        assertEquals(Move.GUARD, duel.getSoldier(Side.LEFT).getMove());
        assertFalse(rig.getPlay().isPaused());
        rig.getPad(0).release(GamepadButton.B);

        rig.tap(1, GamepadButton.START);
        assertTrue(rig.getPlay().isPaused());
        rig.tap(1, GamepadButton.A);
        assertFalse(rig.getPlay().isPaused());
        rig.tap(0, GamepadButton.BACK);
        assertTrue(rig.getPlay().isPaused());
        rig.tap(0, GamepadButton.B);
        assertInstanceOf(MenuScene.class, rig.getGame().getScenes().getActive());
    }

    /**
     * A hit rumbles the gamepad of the soldier hit alone, and the pause stops it.
     */
    @Test
    void testRumble()
    {
        rig.getGame().getSettings().setLoadout(Side.LEFT, Loadout.of(Weapon.GREATAXE, false, ArmorGrade.NONE));
        final Duel duel = fight();
        final double health = duel.getSoldier(Side.RIGHT).getHealth();
        rig.getGame().getInput().press(Key.D);
        while (duel.getSoldier(Side.RIGHT).getHealth() >= health)
        {
            rig.tap(0, GamepadButton.X);
        }
        assertEquals(1, rig.getPad(1).getRumbleCount());
        assertEquals(0, rig.getPad(0).getRumbleCount());
        assertTrue(rig.getPad(1).getRumbleLow() > rig.getPad(1).getRumbleHigh());
    }
}
