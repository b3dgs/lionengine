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

import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.coast.Phase;
import com.b3dgs.lionengine.showcase.coast.Race;

/**
 * The messages shown over a run: the count of the start, the name of the stretch, a checkpoint and its time, a close
 * pass and its points, the clock at zero, the end of the run and the pause (ADR-0455).
 *
 * <p>
 * A message that holds a number is written once, when its event happens, into a buffer kept for it, so a frame
 * allocates nothing. The messages blink with the real time, so they go on during a pause.
 * </p>
 */
final class Notices
{
    /** Color of a warning. */
    static final int RED = 0xFFFF5A4A;

    /** Key of the start. */
    private static final String GO = "hud.go";
    /** Key of a checkpoint. */
    private static final String CHECKPOINT = "hud.checkpoint";
    /** Key of the time a checkpoint gives. */
    private static final String EXTENDED_KEY = "hud.extended";
    /** Key of a close pass. */
    private static final String CLOSE_KEY = "hud.close";
    /** Key of a turbo. */
    private static final String TURBO = "hud.turbo";
    /** Key of the clock at zero. */
    private static final String TIME_UP = "hud.timeup";
    /** Key of the run lost. */
    private static final String OVER = "hud.over";
    /** Key of the goal. */
    private static final String GOAL = "hud.goal";
    /** Key of the seconds left at the goal. */
    private static final String BONUS_KEY = "hud.bonus";
    /** Key of a new best score. */
    private static final String RECORD = "hud.record";
    /** Key of the score. */
    private static final String SCORE_KEY = "hud.score";
    /** Key of the best score. */
    private static final String BEST = "hud.best";
    /** Key of the pause. */
    private static final String PAUSED = "hud.paused";
    /** Key of the keys of a pause. */
    private static final String RESUME = "hud.resume";
    /** Key of the taps of a pause. */
    private static final String RESUME_TOUCH = "hud.resume.touch";
    /** Key of the key that leaves an ended run. */
    private static final String PROMPT = "hud.prompt";
    /** Key of the tap that leaves an ended run. */
    private static final String PROMPT_TOUCH = "hud.prompt.touch";
    /** Keys of the names of the stretches. */
    private static final String[] STAGES =
    {
        "hud.stage.1", "hud.stage.2", "hud.stage.3"
    };
    /** Row of the large messages. */
    private static final int TITLE_Y = 92;
    /** Row of the line under a large message. */
    private static final int DETAIL_Y = 142;
    /** Row of the second line under a large message. */
    private static final int SECOND_Y = 166;
    /** Row of the third line under a large message. */
    private static final int THIRD_Y = 190;
    /** Row of the key that leaves an ended run. */
    private static final int PROMPT_Y = 226;
    /** Row of the name of the stretch. */
    private static final int STAGE_Y = 78;
    /** Row of a close pass. */
    private static final int CLOSE_Y = 208;
    /** Scale of the count of the start. */
    private static final int COUNT_SCALE = 8;
    /** Scale of the large messages. */
    private static final int TITLE_SCALE = 5;
    /** Scale of a checkpoint. */
    private static final int CHECK_SCALE = 4;
    /** Time the start shows. */
    private static final double GO_TIME = 0.9;
    /** Time a checkpoint shows. */
    private static final double CHECK_TIME = 2.6;
    /** Time the name of a stretch shows. */
    private static final double STAGE_TIME = 3.0;
    /** Time a close pass shows. */
    private static final double CLOSE_TIME = 1.3;
    /** Time a turbo shows. */
    private static final double TURBO_TIME = 0.8;
    /** Period of a blinking message, in seconds. */
    private static final double BLINK = 0.5;
    /** Capacity of a message buffer. */
    private static final int CAPACITY = 32;
    /** Separator of a label and its value. */
    private static final char SPACE = ' ';

    /** The texts. */
    private final GameStrings strings;
    /** The text drawer. */
    private final Lettering text;
    /** Time given by the last checkpoint. */
    private final StringBuilder extended = new StringBuilder(CAPACITY);
    /** Points of the last close pass. */
    private final StringBuilder close = new StringBuilder(CAPACITY);
    /** Seconds left at the goal. */
    private final StringBuilder bonus = new StringBuilder(CAPACITY);
    /** Score of the end. */
    private final StringBuilder score = new StringBuilder(CAPACITY);
    /** A number given to a text. */
    private final StringBuilder number = new StringBuilder(CAPACITY);
    /** Time left of the start. */
    private double goTime;
    /** Time left of the checkpoint. */
    private double checkTime;
    /** Time left of the name of the stretch. */
    private double stageTime;
    /** Time left of the close pass. */
    private double closeTime;
    /** Time left of the turbo. */
    private double turboTime;
    /** Stretch last named. */
    private int stage;
    /** Real time, for the blinking. */
    private double time;

    /**
     * Creates the messages.
     *
     * @param strings The texts of the game.
     * @param text The text drawer.
     */
    Notices(GameStrings strings, Lettering text)
    {
        this.strings = strings;
        this.text = text;
    }

    /**
     * Forgets every message, before a run.
     */
    void reset()
    {
        goTime = 0.0;
        checkTime = 0.0;
        stageTime = 0.0;
        closeTime = 0.0;
        turboTime = 0.0;
        stage = -1;
    }

    /**
     * Reads the events of one update step of the run.
     *
     * @param race The run.
     * @param stepSeconds The step, in seconds.
     */
    void update(Race race, double stepSeconds)
    {
        goTime = Math.max(0.0, goTime - stepSeconds);
        checkTime = Math.max(0.0, checkTime - stepSeconds);
        stageTime = Math.max(0.0, stageTime - stepSeconds);
        closeTime = Math.max(0.0, closeTime - stepSeconds);
        turboTime = Math.max(0.0, turboTime - stepSeconds);
        final int events = race.getEvents();
        if ((events & Race.EVENT_GO) != 0)
        {
            goTime = GO_TIME;
        }
        if ((events & Race.EVENT_CHECKPOINT) != 0)
        {
            checkTime = CHECK_TIME;
            write(extended, EXTENDED_KEY, race.getLastBonus());
        }
        if ((events & Race.EVENT_CLOSE) != 0)
        {
            closeTime = CLOSE_TIME;
            write(close, CLOSE_KEY, race.getLastClose());
        }
        if ((events & Race.EVENT_TURBO) != 0)
        {
            turboTime = TURBO_TIME;
        }
        if ((events & Race.EVENT_GOAL) != 0)
        {
            write(bonus, BONUS_KEY, race.getLastBonus());
        }
        if (race.getPhase() == Phase.RACING && race.getStage() != stage)
        {
            stage = race.getStage();
            stageTime = STAGE_TIME;
        }
    }

    /**
     * Writes a text that holds a number.
     *
     * @param target The buffer of the text.
     * @param key The key of the text, with the placeholder of the number.
     * @param value The number.
     */
    private void write(StringBuilder target, String key, int value)
    {
        number.setLength(0);
        number.append(value);
        target.setLength(0);
        strings.append(target, key, number);
    }

    /**
     * Writes a number in its buffer.
     *
     * @param value The number.
     * @return The buffer.
     */
    private StringBuilder write(int value)
    {
        number.setLength(0);
        return number.append(value);
    }

    /**
     * Draws the messages of the frame.
     *
     * @param race The run.
     * @param paused {@code true} while the run is paused.
     * @param best The best score, or {@code -1} if the run ended on a new one.
     * @param touch {@code true} if the game is played by touch.
     * @param seconds The real time since the last frame, in seconds.
     */
    void render(Race race, boolean paused, int best, boolean touch, double seconds)
    {
        time += seconds;
        final double center = Game.WIDTH / 2.0;
        final Phase phase = race.getPhase();
        if (paused)
        {
            text.centered(strings.get(PAUSED), center, TITLE_Y, TITLE_SCALE, Palette.WHITE);
            text.centered(strings.get(touch ? RESUME_TOUCH : RESUME), center, DETAIL_Y, 1, Palette.SAND);
        }
        else if (phase == Phase.COUNTDOWN)
        {
            text.centered(write(race.getCount()), center, TITLE_Y, COUNT_SCALE, Palette.WHITE);
        }
        else if (phase == Phase.OVER || phase == Phase.GOAL)
        {
            renderEnd(race, best, touch);
        }
        else
        {
            renderRun(phase == Phase.COASTING);
        }
    }

    /**
     * Draws the messages of a run going on.
     *
     * @param coasting {@code true} while the clock is at zero.
     */
    private void renderRun(boolean coasting)
    {
        final double center = Game.WIDTH / 2.0;
        if (coasting)
        {
            if (isLit())
            {
                text.centered(strings.get(TIME_UP), center, TITLE_Y, TITLE_SCALE, RED);
            }
        }
        else if (goTime > 0.0)
        {
            text.centered(strings.get(GO), center, TITLE_Y, COUNT_SCALE, Palette.TEAL);
        }
        else if (checkTime > 0.0)
        {
            text.centered(strings.get(CHECKPOINT), center, TITLE_Y, CHECK_SCALE, Palette.TEAL);
            text.centered(extended, center, DETAIL_Y, 2, Palette.WHITE);
        }
        else if (stageTime > 0.0)
        {
            text.centered(strings.get(STAGES[stage]), center, STAGE_Y, 2, Palette.SAND);
        }
        if (closeTime > 0.0)
        {
            text.centered(close, center, CLOSE_Y, 1, Palette.COPPER);
        }
        else if (turboTime > 0.0)
        {
            text.centered(strings.get(TURBO), center, CLOSE_Y, 2, Palette.COPPER);
        }
    }

    /**
     * Draws the messages of an ended run.
     *
     * @param race The run.
     * @param best The best score, or {@code -1} if the run ended on a new one.
     * @param touch {@code true} if the game is played by touch.
     */
    private void renderEnd(Race race, int best, boolean touch)
    {
        final double center = Game.WIDTH / 2.0;
        final boolean won = race.getPhase() == Phase.GOAL;
        text.centered(strings.get(won ? GOAL : OVER), center, TITLE_Y, TITLE_SCALE,
                          won ? Palette.TEAL : RED);
        if (won)
        {
            text.centered(bonus, center, DETAIL_Y, 2, Palette.SAND);
        }
        score.setLength(0);
        score.append(strings.get(SCORE_KEY)).append(SPACE).append(race.getScore());
        text.centered(score, center, SECOND_Y, 2, Palette.WHITE);
        if (best < 0)
        {
            if (isLit())
            {
                text.centered(strings.get(RECORD), center, THIRD_Y, 2, Palette.COPPER);
            }
        }
        else
        {
            score.setLength(0);
            score.append(strings.get(BEST)).append(SPACE).append(best);
            text.centered(score, center, THIRD_Y, 1, Palette.SAND);
        }
        if (race.isOver())
        {
            text.centered(strings.get(touch ? PROMPT_TOUCH : PROMPT), center, PROMPT_Y, 1, Palette.SAND);
        }
    }

    /**
     * Tells whether a blinking message shows now.
     *
     * @return {@code true} during the lit half of its period.
     */
    private boolean isLit()
    {
        return time % BLINK < BLINK / 2.0;
    }

    /**
     * Tells whether the checkpoint message shows, for the tests.
     *
     * @return {@code true} while it shows.
     */
    boolean isCheckpointShown()
    {
        return checkTime > 0.0;
    }

    /**
     * Returns the text of the last close pass, for the tests.
     *
     * @return The text.
     */
    CharSequence getClose()
    {
        return close;
    }
}
