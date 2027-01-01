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
    /** Column where the thumb that walks lands, in the border beside the frame. */
    private static final double STICK_X = -30.0;
    /** Line where the thumbs land. */
    private static final double THUMB_Y = 250.0;
    /** Way of a thumb that walks, aims or slides. */
    private static final double WAY = 40.0;
    /** Frames a player takes to answer the end of a blow: a quarter of a second. */
    private static final int ANSWER = 15;
    /** Column where the thumb that attacks lands. */
    private static final double ATTACK_X = 500.0;
    /** Finger that walks and aims. */
    private static final int STICK = 1;
    /** Finger that attacks, blocks and hops. */
    private static final int HAND = 2;
    /** Line of the pause button, in the middle of the frame. */
    private static final double PAUSE_Y = 70.0;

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
     * Lands the thumb that walks beside the frame, then slides it.
     *
     * @param wayX The horizontal way.
     * @param wayY The vertical way, positive down.
     */
    private void thumb(double wayX, double wayY)
    {
        rig.getGame().getInput().setPointer(STICK, STICK_X, THUMB_Y, false, true);
        rig.frames(1);
        rig.getGame().getInput().setPointer(STICK, STICK_X + wayX, THUMB_Y + wayY, false, true);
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
     * Tells whether the controls are drawn.
     *
     * @return {@code true} if something is on their layer.
     */
    private boolean isDrawn()
    {
        return !rig.getDrawn(Layers.PANEL).isEmpty();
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

        assertTrue(isDrawn());
        assertEquals(1, rig.getDrawn(Layers.VEIL).size(), "A plate under the pause");
        assertTrue(rig.isShown("touch.attack", Palette.WHITE));
        assertTrue(rig.isShown("touch.jump", Palette.WHITE));
    }

    /**
     * One thumb walks and aims from where it lands, the other one slides down to block and taps to attack.
     */
    @Test
    void testButtons()
    {
        final Soldier soldier = fight().getSoldier(Side.LEFT);
        final double x = soldier.getX();
        thumb(-WAY, 0.0);
        rig.frames(3);
        assertTrue(soldier.getX() < x);
        lift(STICK);

        thumb(0.0, -WAY);
        touch(HAND, ATTACK_X, THUMB_Y);
        touch(HAND, ATTACK_X, THUMB_Y + WAY);
        assertEquals(Move.GUARD, soldier.getMove());
        assertEquals(Zone.HIGH, soldier.getZone());
        lift(HAND);
        touch(HAND, ATTACK_X, THUMB_Y);
        lift(HAND);
        rig.frames(1);
        assertEquals(Move.WINDUP, soldier.getMove());
        assertEquals(Zone.HIGH, soldier.getZone());
        assertFalse(rig.getPlay().isPaused());
    }

    /**
     * A combination is played at the pace of a hand: the thumb slides to the next aim at least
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
        thumb(WAY, 0.0);
        while (!done && duel.getPhase() != Phase.MATCH_END)
        {
            // Walks on until it is near, breathed, then goes on with the sequence, or starts it again
            aim(null);
            rig.until(() -> duel.getPhase() != Phase.FIGHT
                            || duel.getSoldier(Side.RIGHT).getX() - soldier.getX() < Tuning.BODY + 0.5
                               && (technique.getLanded() > 0 || soldier.getEndurance() > 60.0));
            if (duel.getPhase() != Phase.FIGHT)
            {
                rig.until(() -> duel.getPhase() == Phase.FIGHT || duel.getPhase() == Phase.MATCH_END);
                continue;
            }
            aim(Combo.SCYTHE.getZone(technique.getProgress(Combo.SCYTHE)));
            rig.frames(6);
            touch(HAND, ATTACK_X, THUMB_Y);
            lift(HAND);
            rig.frames(4);
            done = technique.getSpecial() == Combo.SCYTHE;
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
     * Slides the thumb that aims another way, without lifting it.
     *
     * @param zone The zone aimed at, {@code null} to walk on.
     */
    private void aim(Zone zone)
    {
        final double wayX = zone == Zone.HIGH || zone == Zone.LOW ? 0.0 : WAY;
        final double wayY = zone == Zone.HIGH ? -WAY : WAY - wayX;
        rig.getGame().getInput().setPointer(STICK, STICK_X + wayX, THUMB_Y + wayY, false, true);
        rig.frames(1);
    }

    /**
     * A slide up hops, without an attack first.
     */
    @Test
    void testJump()
    {
        final Soldier soldier = fight().getSoldier(Side.LEFT);
        touch(HAND, ATTACK_X, THUMB_Y);
        touch(HAND, ATTACK_X, THUMB_Y - WAY);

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
        rig.tapAt(Game.WIDTH / 2.0, THUMB_Y);
        assertFalse(rig.getPlay().isPaused());
        rig.tapAt(Game.WIDTH / 2.0, THUMB_Y);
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
        assertFalse(isDrawn());
        final double x = duel.getSoldier(Side.LEFT).getX();
        thumb(-WAY, 0.0);
        rig.frames(3);
        assertEquals(x, duel.getSoldier(Side.LEFT).getX());
        lift(STICK);
        rig.getPad(0).disconnect();
        rig.frames(1);
        assertTrue(isDrawn());
        assertTrue(rig.getPlay().isPaused());

        rig.tap(Key.BACK);
        rig.getGame().getSettings().cycleMode(1);
        fight();
        assertFalse(isDrawn());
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
        assertFalse(isDrawn());
        assertTrue(rig.isShown("play.again.touch", Palette.PARCHMENT));

        rig.tapAt(ATTACK_X, THUMB_Y);

        assertEquals(Phase.INTRO, duel.getPhase());
        assertTrue(isDrawn());
    }

    /**
     * In a match of the computer against itself a tap pauses.
     */
    @Test
    void testWatched()
    {
        rig.getGame().getSettings().cycleMode(-1);
        fight();
        assertFalse(isDrawn());

        rig.tapAt(Game.WIDTH / 2.0, THUMB_Y);

        assertTrue(rig.getPlay().isPaused());
    }
}
