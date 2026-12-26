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
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.showcase.fell.ArmorGrade;
import com.b3dgs.lionengine.showcase.fell.Combo;
import com.b3dgs.lionengine.showcase.fell.Difficulty;
import com.b3dgs.lionengine.showcase.fell.Duel;
import com.b3dgs.lionengine.showcase.fell.Loadout;
import com.b3dgs.lionengine.showcase.fell.Move;
import com.b3dgs.lionengine.showcase.fell.Phase;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.showcase.fell.Soldier;
import com.b3dgs.lionengine.showcase.fell.Technique;
import com.b3dgs.lionengine.showcase.fell.Tuning;
import com.b3dgs.lionengine.showcase.fell.Weapon;
import com.b3dgs.lionengine.showcase.fell.Zone;
import com.b3dgs.lionengine.showcase.fell.app.save.Settings;

/**
 * Headless tests of the game played by touch, as on Android (ADR-0145): a tap in the menu, the virtual buttons of a
 * player alone, several fingers, the pause, the tap that resumes, the back key, and the buttons hidden for two players
 * and while a gamepad plays.
 */
final class TouchGameTest
{
    /** Middle of the row of play in the menu. */
    private static final double PLAY_Y = 231.0;
    /** Middle of the menu. */
    private static final double MENU_X = 200.0;
    /** Column of the arm of the cross that walks left. */
    private static final double LEFT_X = 36.0;
    /** Column of the arms of the cross that aim. */
    private static final double AIM_X = 96.0;
    /** Line of the arms of the cross that walk. */
    private static final double WALK_Y = 279.0;
    /** Line of the arm of the cross that aims high. */
    private static final double HIGH_Y = 229.0;
    /** Column of the arm of the cross that walks right. */
    private static final double RIGHT_X = 156.0;
    /** Line of the arm of the cross that aims low. */
    private static final double LOW_Y = 329.0;
    /** Frames a player takes to answer the end of a blow: a quarter of a second. */
    private static final int ANSWER = 15;
    /** Line of the buttons that attack and block. */
    private static final double BUTTONS_Y = 316.0;
    /** Column of the button that attacks. */
    private static final double ATTACK_X = 596.0;
    /** Column of the button that blocks. */
    private static final double BLOCK_X = 520.0;
    /** Line of the button that hops. */
    private static final double JUMP_Y = 240.0;
    /** Line of the pause button, in the middle of the frame. */
    private static final double PAUSE_Y = 70.0;
    /** Number of virtual buttons. */
    private static final int BUTTONS = 8;

    /** The game, played by touch. */
    private FellRig rig;

    /**
     * Creates the game, the menu shown.
     */
    @BeforeEach
    void create()
    {
        rig = new FellRig(null, true);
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
     * Puts a finger on the frame.
     *
     * @param finger The index of the finger.
     * @param x The column.
     * @param y The line.
     */
    private void touch(int finger, double x, double y)
    {
        rig.getGame().getInput().setPointer(finger, x, y, true);
        rig.frames(1);
    }

    /**
     * Lifts a finger.
     *
     * @param finger The index of the finger.
     */
    private void lift(int finger)
    {
        rig.getGame().getInput().setPointer(finger, 0.0, 0.0, false);
        rig.frames(1);
    }

    /**
     * Starts a match by a tap on play and waits for the fight.
     *
     * @return The duel.
     */
    private Duel fight()
    {
        rig.tapAt(MENU_X, PLAY_Y);
        final Duel duel = rig.getPlay().getBout().getDuel();
        rig.until(() -> duel.getPhase() == Phase.FIGHT);
        return duel;
    }

    /**
     * Counts the virtual buttons drawn.
     *
     * @return The number of rectangles on their layer.
     */
    private int countButtons()
    {
        return rig.getDrawn(Layers.PANEL).size();
    }

    /**
     * The menu tells a player by touch to tap, and a tap on play starts the match, which draws the buttons.
     */
    @Test
    void testMenu()
    {
        assertTrue(rig.isShown("menu.help.touch", Palette.PARCHMENT));
        assertFalse(rig.isShown("menu.aim", Palette.PARCHMENT));

        fight();

        assertEquals(BUTTONS, countButtons());
        assertEquals(BUTTONS, rig.getDrawn(Layers.VEIL).size(), "A plate under each");
        assertTrue(rig.isShown("touch.attack", Palette.WHITE));
        assertTrue(rig.isShown("touch.jump", Palette.WHITE));
    }

    /**
     * The cross walks and aims, the buttons block, attack and hop, with several fingers at once.
     */
    @Test
    void testButtons()
    {
        final Soldier soldier = fight().getSoldier(Side.LEFT);
        final double x = soldier.getX();
        touch(0, LEFT_X, WALK_Y);
        rig.frames(3);
        assertTrue(soldier.getX() < x);
        lift(0);

        touch(0, AIM_X, HIGH_Y);
        touch(1, BLOCK_X, BUTTONS_Y);
        assertEquals(Move.GUARD, soldier.getMove());
        assertEquals(Zone.HIGH, soldier.getZone());
        lift(1);
        touch(1, ATTACK_X, BUTTONS_Y);
        assertEquals(Move.WINDUP, soldier.getMove());
        assertEquals(Zone.HIGH, soldier.getZone());
        assertFalse(rig.getPlay().isPaused());
    }

    /**
     * A combination is played at the pace of a hand: the thumb leaves for the next arm of the cross at least
     * {@value #ANSWER} frames after a blow is over, before the other one attacks.
     */
    @Test
    void testCombo()
    {
        final Settings settings = rig.getGame().getSettings();
        settings.cycleDifficulty(Difficulty.EASY.ordinal() - settings.getDifficulty().ordinal());
        settings.setLoadout(Side.RIGHT, Loadout.of(Weapon.SWORD, false, ArmorGrade.NONE));
        final Duel duel = fight();
        final Soldier soldier = duel.getSoldier(Side.LEFT);
        final Technique technique = soldier.getTechnique();
        boolean done = false;
        while (!done && duel.getPhase() == Phase.FIGHT)
        {
            // Walks on until it is near, breathed, then goes on with the sequence, or starts it again
            aim(null);
            rig.until(() -> duel.getPhase() != Phase.FIGHT
                            || duel.getSoldier(Side.RIGHT).getX() - soldier.getX() < Tuning.BODY + 0.5
                               && (technique.getLanded() > 0 || soldier.getEndurance() > 60.0));
            aim(Combo.SCYTHE.getZone(technique.getProgress(Combo.SCYTHE)));
            rig.frames(6);
            touch(1, ATTACK_X, BUTTONS_Y);
            rig.frames(4);
            done = technique.getSpecial() == Combo.SCYTHE;
            lift(1);
            rig.until(() -> isOver(soldier.getMove()));
            rig.frames(ANSWER);
        }
        assertTrue(done, "The special attack");
    }

    /**
     * Tells whether an attack is over.
     *
     * @param move What the soldier does.
     * @return {@code false} while it attacks.
     */
    private static boolean isOver(Move move)
    {
        return move != Move.WINDUP && move != Move.STRIKE && move != Move.RECOVER;
    }

    /**
     * Lifts the thumb of the cross and puts it on another arm.
     *
     * @param zone The zone aimed at, {@code null} to walk on.
     */
    private void aim(Zone zone)
    {
        lift(0);
        rig.frames(3);
        if (zone == Zone.HIGH)
        {
            touch(0, AIM_X, HIGH_Y);
        }
        else if (zone == Zone.LOW)
        {
            touch(0, AIM_X, LOW_Y);
        }
        else
        {
            touch(0, RIGHT_X, WALK_Y);
        }
    }

    /**
     * The hop has its button.
     */
    @Test
    void testJump()
    {
        final Soldier soldier = fight().getSoldier(Side.LEFT);
        touch(0, ATTACK_X, JUMP_Y);

        assertEquals(Move.JUMP, soldier.getMove());
    }

    /**
     * The pause button pauses; a tap beside the buttons resumes; the back key pauses, then leaves.
     */
    @Test
    void testPause()
    {
        fight();
        rig.tapAt(Game.WIDTH / 2.0, PAUSE_Y);
        assertTrue(rig.getPlay().isPaused());
        assertTrue(rig.isShown("play.resume.touch", Palette.PARCHMENT));
        rig.tapAt(Game.WIDTH / 2.0, WALK_Y);
        assertFalse(rig.getPlay().isPaused());
        rig.tapAt(Game.WIDTH / 2.0, WALK_Y);
        assertFalse(rig.getPlay().isPaused());

        rig.tap(Key.BACK);
        assertTrue(rig.getPlay().isPaused());
        rig.tap(Key.BACK);
        assertInstanceOf(MenuScene.class, rig.getGame().getScenes().getActive());
        rig.frames(2);
        assertFalse(rig.isShown("touch.attack", Palette.WHITE));
    }

    /**
     * Two players have no virtual buttons, nor a player alone while a gamepad is plugged in; unplugged, it pauses.
     */
    @Test
    void testHidden()
    {
        final Duel duel = fight();
        rig.getPad(0).connect();
        rig.frames(1);
        assertEquals(0, countButtons());
        final double x = duel.getSoldier(Side.LEFT).getX();
        touch(0, LEFT_X, WALK_Y);
        rig.frames(3);
        assertEquals(x, duel.getSoldier(Side.LEFT).getX());
        lift(0);
        rig.getPad(0).disconnect();
        rig.frames(1);
        assertEquals(BUTTONS, countButtons());
        assertTrue(rig.getPlay().isPaused());

        rig.tap(Key.BACK);
        rig.getGame().getSettings().cycleMode(1);
        fight();
        assertEquals(0, countButtons());
    }

    /**
     * Once the match is over the buttons go, and a tap anywhere fights again, with the buttons.
     */
    @Test
    void testAgain()
    {
        rig.getGame().getSettings().cycleRounds(-1);
        final Duel duel = fight();
        rig.until(() -> duel.getPhase() == Phase.MATCH_END);
        rig.until(rig.getPlay()::isAgainOffered);
        rig.frames(1);
        assertEquals(0, countButtons());
        assertTrue(rig.isShown("play.again.touch", Palette.PARCHMENT));

        rig.tapAt(ATTACK_X, BUTTONS_Y);

        assertEquals(Phase.INTRO, duel.getPhase());
        assertEquals(BUTTONS, countButtons());
    }

    /**
     * In a match of the computer against itself a tap pauses.
     */
    @Test
    void testWatched()
    {
        rig.getGame().getSettings().cycleMode(-1);
        fight();
        assertEquals(0, countButtons());

        rig.tapAt(Game.WIDTH / 2.0, WALK_Y);

        assertTrue(rig.getPlay().isPaused());
    }
}
