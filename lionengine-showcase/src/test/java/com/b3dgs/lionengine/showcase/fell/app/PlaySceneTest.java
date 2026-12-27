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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.showcase.fell.ArmorGrade;
import com.b3dgs.lionengine.showcase.fell.Difficulty;
import com.b3dgs.lionengine.showcase.fell.Duel;
import com.b3dgs.lionengine.showcase.fell.EventKind;
import com.b3dgs.lionengine.showcase.fell.Loadout;
import com.b3dgs.lionengine.showcase.fell.Move;
import com.b3dgs.lionengine.showcase.fell.Phase;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.showcase.fell.Soldier;
import com.b3dgs.lionengine.showcase.fell.Weapon;
import com.b3dgs.lionengine.showcase.fell.Zone;
import com.b3dgs.lionengine.showcase.fell.app.save.Settings;
import com.b3dgs.lionengine.showcase.fell.app.stage.Stage;

/**
 * Tests of {@link PlayScene}: who plays each soldier in each mode, the pause and the way out, the hit stop, the slow
 * motion of the last blow, the notices and the new match (ADR-0504).
 */
final class PlaySceneTest
{
    /** Frames that hold a step of the rules in the slowest motion. */
    private static final int SLOW_FRAMES = 20;

    /** The game. */
    private FellRig rig;
    /** The settings. */
    private Settings settings;

    /**
     * Creates the game, one round to win.
     */
    @BeforeEach
    void create()
    {
        rig = new FellRig();
        settings = rig.getGame().getSettings();
        settings.cycleRounds(-1);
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
     * Starts a match of two players, the crimson one with a weapon that kills in a few blows, and waits for the fight.
     *
     * @return The scene.
     */
    private PlayScene fight()
    {
        settings.cycleMode(1);
        settings.setLoadout(Side.LEFT, Loadout.of(Weapon.GREATAXE, false, ArmorGrade.NONE));
        settings.setLoadout(Side.RIGHT, Loadout.of(Weapon.SWORD, false, ArmorGrade.NONE));
        final PlayScene scene = rig.play();
        rig.until(() -> scene.getBout().getDuel().getPhase() == Phase.FIGHT);
        return scene;
    }

    /**
     * Tells whether something happened in the last step.
     *
     * @param duel The duel.
     * @param kind What happened.
     * @return {@code true} if it happened.
     */
    private static boolean has(Duel duel, EventKind kind)
    {
        boolean found = false;
        for (int i = 0; i < duel.getEventCount(); i++)
        {
            found |= duel.getEvent(i).getKind() == kind;
        }
        return found;
    }

    /**
     * Tells whether the time is slow.
     *
     * @return {@code true} during a slow motion.
     */
    private boolean isSlow()
    {
        return rig.getGame().getSlowMotion().isActive();
    }

    /**
     * Walks the crimson soldier on the other one, striking, until something happens.
     *
     * @param scene The scene.
     * @param kind What happens.
     */
    private void strikeUntil(PlayScene scene, EventKind kind)
    {
        final Duel duel = scene.getBout().getDuel();
        rig.getGame().getInput().press(Key.D);
        while (!has(duel, kind))
        {
            rig.getGame().getInput().press(Key.F);
            rig.frames(1);
            if (!has(duel, kind))
            {
                rig.getGame().getInput().release(Key.F);
                rig.frames(1);
            }
        }
        rig.getGame().getInput().release(Key.F);
        rig.getGame().getInput().release(Key.D);
    }

    /**
     * The button {@code B} of a gamepad blocks: tapped just after the last blow, it does not leave the end of the
     * match; once a new match is offered, it does.
     */
    @Test
    void testBlockButtonKeepsEnd()
    {
        rig.getPad(0).connect();
        final PlayScene scene = fight();
        strikeUntil(scene, EventKind.DEATH);

        rig.tap(0, GamepadButton.B);
        rig.frames(SLOW_FRAMES);
        assertSame(scene, rig.getGame().getScenes().getActive());

        rig.until(scene::isAgainOffered);
        rig.tap(0, GamepadButton.B);
        assertInstanceOf(MenuScene.class, rig.getGame().getScenes().getActive());
    }

    /**
     * The back button of a gamepad, which plays nothing, leaves the end of a match at once.
     */
    @Test
    void testBackButtonLeavesEnd()
    {
        rig.getPad(0).connect();
        final PlayScene scene = fight();
        strikeUntil(scene, EventKind.DEATH);

        rig.tap(0, GamepadButton.BACK);
        rig.frames(SLOW_FRAMES);

        assertInstanceOf(MenuScene.class, rig.getGame().getScenes().getActive());
    }

    /**
     * The back key of Android leaves the end of a match at once.
     */
    @Test
    void testBackKeyLeavesEnd()
    {
        final PlayScene scene = fight();
        strikeUntil(scene, EventKind.DEATH);

        rig.tap(Key.BACK);
        rig.frames(SLOW_FRAMES);

        assertInstanceOf(MenuScene.class, rig.getGame().getScenes().getActive());
    }

    /**
     * Two players: each set of keys plays its own soldier.
     */
    @Test
    void testTwoPlayers()
    {
        final PlayScene scene = fight();
        final Soldier left = scene.getBout().getDuel().getSoldier(Side.LEFT);
        final Soldier right = scene.getBout().getDuel().getSoldier(Side.RIGHT);
        final double leftX = left.getX();
        final double rightX = right.getX();
        assertTrue(scene.getBout().isPlayer(Side.LEFT));
        assertTrue(scene.getBout().isPlayer(Side.RIGHT));

        rig.getGame().getInput().press(Key.A);
        rig.frames(10);
        assertTrue(left.getX() < leftX);
        assertEquals(rightX, right.getX());
        rig.getGame().getInput().release(Key.A);
        rig.getGame().getInput().press(Key.RIGHT);
        rig.frames(10);
        assertTrue(right.getX() > rightX);
        rig.getGame().getInput().release(Key.RIGHT);
        rig.getGame().getInput().press(Key.UP);
        rig.tap(Key.J);
        assertEquals(Move.WINDUP, right.getMove());
        assertEquals(Zone.HIGH, right.getZone());
        assertEquals(Move.STAND, left.getMove());
        rig.getGame().getInput().press(Key.G);
        rig.frames(1);
        assertEquals(Move.GUARD, left.getMove());
    }

    /**
     * A player against the computer: either set of keys plays the crimson soldier, the computer the azure one.
     */
    @Test
    void testAgainstCpu()
    {
        final PlayScene scene = rig.play();
        final Duel duel = scene.getBout().getDuel();
        assertTrue(scene.getBout().isPlayer(Side.LEFT));
        assertFalse(scene.getBout().isPlayer(Side.RIGHT));
        assertEquals(Difficulty.NORMAL, duel.getSettings().rightCpu());
        rig.until(() -> duel.getPhase() == Phase.FIGHT);
        final double x = duel.getSoldier(Side.LEFT).getX();
        final double other = duel.getSoldier(Side.RIGHT).getX();

        rig.getGame().getInput().press(Key.LEFT);
        rig.frames(30);

        assertTrue(duel.getSoldier(Side.LEFT).getX() < x);
        assertNotEquals(other, duel.getSoldier(Side.RIGHT).getX());
    }

    /**
     * The computer against itself: the keys play nobody, a confirmation pauses, and the match goes to its end.
     */
    @Test
    void testCpuAgainstCpu()
    {
        settings.cycleMode(-1);
        final PlayScene scene = rig.play();
        final Duel duel = scene.getBout().getDuel();
        assertFalse(scene.getBout().isPlayer(Side.LEFT));
        assertFalse(scene.getBout().isPlayer(Side.RIGHT));

        rig.tap(Key.ENTER);
        assertTrue(scene.isPaused());
        rig.tap(Key.ENTER);
        assertFalse(scene.isPaused());
        rig.until(() -> duel.getPhase() == Phase.MATCH_END && !isSlow());
        rig.tap(Key.ESCAPE);
        assertInstanceOf(MenuScene.class, rig.getGame().getScenes().getActive());
    }

    /**
     * A pause stops the fight and is drawn; one press of the way out only pauses, a second one leaves, and the pause
     * key or a confirmation resumes.
     */
    @Test
    void testPause()
    {
        final PlayScene scene = fight();
        final Duel duel = scene.getBout().getDuel();
        assertFalse(rig.isShown("play.paused", Palette.GOLD));

        rig.tap(Key.P);
        final double time = duel.getTimeLeft();
        rig.frames(30);
        assertTrue(scene.isPaused());
        assertEquals(time, duel.getTimeLeft());
        assertTrue(rig.isShown("play.paused", Palette.GOLD));
        assertTrue(rig.isShown("play.resume", Palette.PARCHMENT));

        rig.tap(Key.P);
        assertFalse(scene.isPaused());
        rig.frames(5);
        assertTrue(duel.getTimeLeft() < time);
        rig.tap(Key.ENTER);
        assertFalse(scene.isPaused());

        rig.tap(Key.ESCAPE);
        assertTrue(scene.isPaused());
        rig.tap(Key.ENTER);
        assertFalse(scene.isPaused());
        rig.tap(Key.ESCAPE);
        rig.tap(Key.ESCAPE);
        assertInstanceOf(MenuScene.class, rig.getGame().getScenes().getActive());
        assertFalse(rig.play().isPaused());
    }

    /**
     * A hit holds the soldiers still for a moment that grows with its strength, and an attack asked for meanwhile is
     * not lost.
     */
    @Test
    void testHitStop()
    {
        final PlayScene scene = fight();
        final Duel duel = scene.getBout().getDuel();
        strikeUntil(scene, EventKind.HIT_FLESH);
        assertTrue(scene.getBlows().isStopped());
        final double time = duel.getTimeLeft();

        rig.tap(Key.F);
        assertTrue(scene.getBout().getIntent(Side.LEFT).isAttack());
        assertEquals(time, duel.getTimeLeft());
        final int frames = 2 + rig.until(() -> !scene.getBlows().isStopped());

        assertTrue(frames >= 3 && frames <= 9, "Held " + frames);
        assertEquals(time, duel.getTimeLeft());
        rig.frames(1);
        assertTrue(duel.getTimeLeft() < time);
        assertFalse(scene.getBout().getIntent(Side.LEFT).isAttack());
    }

    /**
     * The last blow of a match plays in slow motion, then its winner is told and a new match offered; the key that
     * asks for it is not read before.
     */
    @Test
    void testLastBlow()
    {
        final PlayScene scene = fight();
        final Duel duel = scene.getBout().getDuel();
        strikeUntil(scene, EventKind.DEATH);
        assertEquals(Phase.MATCH_END, duel.getPhase());
        assertEquals(Side.LEFT, duel.getMatchWinner());
        assertTrue(isSlow());
        assertEquals("CRIMSON VICTORY!", scene.getNotices().getNext());
        final double before = duel.getPhaseTime();
        rig.frames(60);
        assertTrue(duel.getPhaseTime() - before < 0.4);
        rig.tap(Key.ENTER);
        assertEquals(Phase.MATCH_END, duel.getPhase());
        assertFalse(rig.isShown("play.again", Palette.PARCHMENT));

        rig.until(() -> !isSlow());
        rig.until(scene::isAgainOffered);
        rig.frames(1);
        assertEquals("CRIMSON VICTORY!", scene.getNotices().getShown());
        assertTrue(rig.isShown("play.again", Palette.PARCHMENT));
        final long seed = duel.getSettings().seed();

        rig.tap(Key.ENTER);

        assertEquals(Phase.INTRO, duel.getPhase());
        assertNotEquals(seed, duel.getSettings().seed());
        assertEquals(1, duel.getRound());
        assertEquals(scene, rig.getPlay());
        assertEquals("ROUND 1", scene.getNotices().getShown());
    }

    /**
     * Each match starts the stage in the weather of the settings, a new one asked for at its end included, and the menu
     * after it.
     */
    @Test
    void testWeather()
    {
        settings.cycleWeather(3);
        final Stage stage = rig.getGame().getStage();
        assertEquals(Stage.WEATHER_RANDOM, stage.getWeather());
        final PlayScene scene = fight();
        assertEquals(Stage.WEATHER_STORM, stage.getWeather());

        strikeUntil(scene, EventKind.DEATH);
        rig.until(scene::isAgainOffered);
        settings.cycleWeather(1);
        rig.tap(Key.ENTER);
        assertEquals(Phase.INTRO, scene.getBout().getDuel().getPhase());
        assertEquals(Stage.WEATHER_SNOW, stage.getWeather());

        settings.cycleWeather(-2);
        rig.tap(Key.ESCAPE);
        rig.tap(Key.ESCAPE);
        assertInstanceOf(MenuScene.class, rig.getGame().getScenes().getActive());
        assertEquals(Stage.WEATHER_RAIN, stage.getWeather());
    }

    /**
     * Left in its slow motion, the match gives the menu the normal speed back.
     */
    @Test
    void testLeaveSlow()
    {
        final PlayScene scene = fight();
        strikeUntil(scene, EventKind.DEATH);
        rig.getGame().getInput().press(Key.ESCAPE);
        rig.until(() -> rig.getGame().getScenes().getActive() instanceof MenuScene);
        rig.getGame().getInput().release(Key.ESCAPE);
        rig.frames(1);

        assertFalse(isSlow());
        final double time = rig.getGame().getAttract().getDuel().getPhaseTime();
        rig.frames(30);
        assertEquals(time + 0.5, rig.getGame().getAttract().getDuel().getPhaseTime(), 0.05);
    }

    /**
     * A round that is not the last one ends in the slow motion of its cut, and the next one follows by itself.
     */
    @Test
    void testNextRound()
    {
        settings.cycleRounds(1);
        final PlayScene scene = fight();
        final Duel duel = scene.getBout().getDuel();
        strikeUntil(scene, EventKind.DEATH);

        assertEquals(Phase.ROUND_END, duel.getPhase());
        assertTrue(isSlow());
        assertFalse(scene.getBlows().isStopped(), "The part cut leaves at once");
        assertEquals("CRIMSON WINS", scene.getNotices().getNext());
        rig.until(() -> duel.getPhase() == Phase.INTRO);
        rig.frames(1);
        assertEquals("ROUND 2", scene.getNotices().getShown());
        assertFalse(scene.isAgainOffered());
    }

    /**
     * A match won when the time is up has no last blow, so no slow motion.
     */
    @Test
    void testTimeUp()
    {
        final PlayScene scene = fight();
        final Duel duel = scene.getBout().getDuel();
        strikeUntil(scene, EventKind.HIT_FLESH);
        rig.until(() -> duel.getPhase() != Phase.FIGHT);

        assertEquals(Phase.MATCH_END, duel.getPhase());
        assertFalse(isSlow());
        assertEquals("TIME UP", scene.getNotices().getShown());
        rig.frames(90);
        assertEquals("CRIMSON VICTORY!", scene.getNotices().getShown());
        assertNull(scene.getNotices().getNext());
    }
}
