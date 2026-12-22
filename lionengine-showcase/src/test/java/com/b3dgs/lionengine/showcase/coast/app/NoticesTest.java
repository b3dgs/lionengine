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
package com.b3dgs.lionengine.showcase.coast.app;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.showcase.coast.Difficulty;
import com.b3dgs.lionengine.showcase.coast.Drives;
import com.b3dgs.lionengine.showcase.coast.Phase;
import com.b3dgs.lionengine.showcase.coast.Race;
import com.b3dgs.lionengine.showcase.coast.Tuning;

/**
 * Tests the messages of a run of Copper Coast by the texts drawn: the count and the start, the stretch, a checkpoint, a
 * close pass, a turbo, the clock at zero, the ends and the pause (REQ-DOC-001, ADR-0455).
 */
final class NoticesTest
{
    /** A best score that the run did not beat. */
    private static final int BEST = 123456;

    /** The messages. */
    private Notices notices;
    /** The run. */
    private Race race;
    /** The game. */
    private CoastRig rig;

    /**
     * Creates the test.
     */
    NoticesTest()
    {
        super();
    }

    /**
     * Starts the game and a run on its count.
     */
    @BeforeEach
    void start()
    {
        rig = new CoastRig(true);
        notices = new Notices(rig.getGame().getStrings(), new Lettering(rig.getGame().getText()));
        notices.reset();
        race = new Race();
        race.start(Difficulty.NORMAL);
    }

    /**
     * Closes the game.
     */
    @AfterEach
    void close()
    {
        rig.close();
    }

    /**
     * Draws the messages alone.
     *
     * @param paused {@code true} for a paused run.
     * @param best {@code true} for a new best score.
     * @param touch {@code true} for a game played by touch.
     */
    private void render(boolean paused, boolean best, boolean touch)
    {
        rig.getGame().getCommands().clear();
        notices.render(race, paused, best ? -1 : BEST, touch, 0.0);
    }

    /**
     * Tells whether a text with a number is drawn.
     *
     * @param key The key of the text.
     * @param value The number.
     * @param color The color.
     * @return {@code true} if it is drawn, its placeholder filled.
     */
    private boolean isShown(String key, int value, int color)
    {
        final StringBuilder text = new StringBuilder();
        rig.getGame().getStrings().append(text, key, Integer.toString(value));
        assertTrue(text.toString().contains(Integer.toString(value)));
        return !rig.find(text, color).isEmpty();
    }

    /**
     * Drives with the pilot until an event, which the messages read as the scene does.
     *
     * @param event The event.
     */
    private void drive(int event)
    {
        Drives.pilot(race, run ->
        {
            notices.update(run, Drives.STEP);
            return (run.getEvents() & event) != 0;
        });
    }

    /**
     * Lets time pass for the messages, without a new event.
     *
     * @param seconds The time.
     */
    private void pass(double seconds)
    {
        race.update(0.0, false, false, false, Drives.STEP);
        notices.update(race, seconds);
    }

    /**
     * The count is shown, then the start, then the name of the stretch, then nothing.
     */
    @Test
    void testStart()
    {
        render(false, false, false);
        assertFalse(rig.find(Integer.toString(Tuning.COUNTS), Palette.WHITE).isEmpty());
        assertFalse(rig.isShown("hud.go", Palette.TEAL));

        drive(Race.EVENT_GO);
        render(false, false, false);
        assertTrue(rig.isShown("hud.go", Palette.TEAL));
        assertFalse(rig.isShown("hud.stage.1", Palette.SAND));

        pass(1.0);
        render(false, false, false);
        assertFalse(rig.isShown("hud.go", Palette.TEAL));
        assertTrue(rig.isShown("hud.stage.1", Palette.SAND));

        pass(10.0);
        render(false, false, false);
        assertTrue(rig.getDrawn().isEmpty());
    }

    /**
     * A checkpoint is shown with the seconds it gives, then the name of the new stretch.
     */
    @Test
    void testCheckpoint()
    {
        assertFalse(notices.isCheckpointShown());
        drive(Race.EVENT_CHECKPOINT);

        assertTrue(notices.isCheckpointShown());
        render(false, false, false);
        assertTrue(rig.isShown("hud.checkpoint", Palette.TEAL));
        assertTrue(isShown("hud.extended", (int) Difficulty.NORMAL.getBonusSeconds(), Palette.WHITE));

        while (notices.isCheckpointShown())
        {
            pass(Drives.STEP);
        }
        render(false, false, false);
        assertFalse(rig.isShown("hud.checkpoint", Palette.TEAL));
        assertTrue(rig.isShown("hud.stage.2", Palette.SAND));
    }

    /**
     * A close pass is shown with its points for a moment, over a turbo.
     */
    @Test
    void testClose()
    {
        Drives.hold(race, 0.0, false, run -> run.getPhase() == Phase.RACING);
        Drives.chase(race, 2.4, Drives.on(Race.EVENT_CLOSE));
        notices.update(race, Drives.STEP);
        render(false, false, false);

        assertTrue(race.getLastClose() > 0);
        assertTrue(notices.getClose().toString().contains(Integer.toString(race.getLastClose())));
        assertTrue(isShown("hud.close", race.getLastClose(), Palette.COPPER));

        pass(10.0);
        render(false, false, false);
        assertFalse(isShown("hud.close", race.getLastClose(), Palette.COPPER));
    }

    /**
     * A turbo is shown for a moment.
     */
    @Test
    void testTurbo()
    {
        drive(Race.EVENT_GO);
        race.update(0.0, true, false, true, Drives.STEP);
        notices.update(race, Drives.STEP);
        render(false, false, false);
        assertTrue(rig.isShown("hud.turbo", Palette.COPPER));

        pass(10.0);
        render(false, false, false);
        assertFalse(rig.isShown("hud.turbo", Palette.COPPER));
    }

    /**
     * The clock at zero blinks while the roadster rolls on.
     */
    @Test
    void testTimeUp()
    {
        Drives.hold(race, 0.0, false, run -> run.getClock() < 4.0);
        Drives.hold(race, 0.0, true, run -> run.getPhase() == Phase.COASTING);
        int shown = 0;
        for (int i = 0; i < 60; i++)
        {
            rig.getGame().getCommands().clear();
            notices.render(race, false, BEST, false, Drives.STEP);
            shown += rig.isShown("hud.timeup", Notices.RED) ? 1 : 0;
        }

        assertTrue(shown > 0 && shown < 60, "Frames shown: " + shown);
    }

    /**
     * A lost run shows its score and its new best, then how to leave it once it can be left, not before.
     */
    @Test
    void testOver()
    {
        Drives.hold(race, 0.0, false, run -> run.getPhase() == Phase.OVER);
        assertFalse(race.isOver());
        render(false, true, false);
        assertTrue(rig.isShown("hud.over", Notices.RED));
        assertFalse(rig.isShown("hud.goal", Palette.TEAL));
        assertFalse(rig.find("SCORE 0", Palette.WHITE).isEmpty());
        assertTrue(rig.isShown("hud.record", Palette.COPPER));
        assertFalse(rig.isShown("hud.prompt", Palette.SAND));

        Drives.hold(race, 0.0, false, Race::isOver);
        render(false, false, false);
        assertFalse(rig.isShown("hud.record", Palette.COPPER));
        assertFalse(rig.find("BEST " + BEST, Palette.SAND).isEmpty());
        assertTrue(rig.isShown("hud.prompt", Palette.SAND));
        render(false, false, true);
        assertFalse(rig.isShown("hud.prompt", Palette.SAND));
        assertTrue(rig.isShown("hud.prompt.touch", Palette.SAND));
    }

    /**
     * The goal shows the seconds left and the score, then how to leave the run once it can be left, not before.
     */
    @Test
    void testGoal()
    {
        drive(Race.EVENT_GOAL);
        render(false, false, false);
        assertTrue(rig.isShown("hud.goal", Palette.TEAL));
        assertFalse(rig.isShown("hud.over", Notices.RED));
        assertTrue(isShown("hud.bonus", race.getLastBonus(), Palette.SAND));
        assertFalse(rig.find("SCORE " + race.getScore(), Palette.WHITE).isEmpty());
        assertFalse(rig.isShown("hud.record", Palette.COPPER));
        assertFalse(rig.isShown("hud.prompt", Palette.SAND));

        Drives.hold(race, 0.0, false, Race::isOver);
        render(false, true, false);
        assertTrue(rig.isShown("hud.record", Palette.COPPER));
        assertTrue(rig.isShown("hud.prompt", Palette.SAND));
    }

    /**
     * A pause shows its own message only, with the keys or the taps that end it.
     *
     * @param touch {@code true} for a game played by touch.
     * @param key The key of the line shown.
     * @param other The key of the line of the other way to play.
     */
    @ParameterizedTest
    @CsvSource({ "false, hud.resume, hud.resume.touch", "true, hud.resume.touch, hud.resume" })
    void testPause(boolean touch, String key, String other)
    {
        drive(Race.EVENT_GO);
        render(true, false, touch);

        assertTrue(rig.isShown("hud.paused", Palette.WHITE));
        assertTrue(rig.isShown(key, Palette.SAND));
        assertFalse(rig.isShown(other, Palette.SAND));
        assertFalse(rig.isShown("hud.go", Palette.TEAL));
    }
}
