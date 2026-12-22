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
package com.b3dgs.lionengine.showcase.coast;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.GameStrings;

/**
 * The heads-up display of a run: the score and the turbo charges on the left, the clock and the progress along the
 * road in the middle, the speed on the right, and the messages of {@link Notices} over the road (ADR-0454).
 *
 * <p>
 * Everything is drawn in the top third of the frame, clear of the virtual buttons of a game played by touch, whose
 * pause button takes the top right corner: the speed then moves left of it. A pause darkens the picture under the
 * display. Nothing is allocated per frame.
 * </p>
 */
final class Hud
{
    /** Layer of the images of the display. */
    static final int LAYER = 8;

    /** Key of the label of the score. */
    private static final String SCORE = "hud.score";
    /** Key of the label of the clock. */
    private static final String TIME_KEY = "hud.time";
    /** Key of the unit of the speed. */
    private static final String SPEED = "hud.speed";
    /** Left edge of the score, in pixels. */
    private static final int LEFT = 10;
    /** Row of the labels. */
    private static final int LABEL_Y = 7;
    /** Row of the score. */
    private static final int SCORE_Y = 19;
    /** Row of the turbo charges. */
    private static final float CHARGE_Y = 54.0F;
    /** Pixels from a turbo charge to the next. */
    private static final int CHARGE_STEP = 18;
    /** Row of the clock. */
    private static final int CLOCK_Y = 17;
    /** Scale of the clock. */
    private static final int CLOCK_SCALE = 4;
    /** Scale of the speed. */
    private static final int SPEED_SCALE = 3;
    /** Row of the speed. */
    private static final int SPEED_Y = 8;
    /** Row of the unit of the speed. */
    private static final int UNIT_Y = 34;
    /** Right edge of the speed, in pixels. */
    private static final int RIGHT = 630;
    /** Right edge of the speed beside the pause button of a game played by touch, in pixels. */
    private static final int RIGHT_TOUCH = 584;
    /** Width of the progress bar, in pixels. */
    private static final int BAR_WIDTH = 200;
    /** Height of the progress bar, in pixels. */
    private static final int BAR_HEIGHT = 3;
    /** Row of the progress bar. */
    private static final int BAR_Y = 66;
    /** Color of the track of the progress bar. */
    private static final int TRACK = Lettering.SHADOW;
    /** Opacity of the track of the progress bar. */
    private static final float TRACK_ALPHA = 0.65F;
    /** Opacity of the veil of a pause. */
    private static final float VEIL_ALPHA = 0.55F;
    /** Cell of a turbo charge held. */
    private static final int CELL_CHARGE = 0;
    /** Cell of a turbo charge spent. */
    private static final int CELL_SPENT = 1;
    /** Cell of the mark of the roadster. */
    private static final int CELL_CAR = 2;
    /** Cell of the mark of a checkpoint. */
    private static final int CELL_CHECK = 3;
    /** Cell of the mark of the goal. */
    private static final int CELL_GOAL = 4;
    /** Seconds on the clock from which it blinks. */
    private static final double LOW = 5.0;
    /** Period of the blinking of the clock, in seconds. */
    private static final double BLINK = 0.4;
    /** Capacity of the number buffer. */
    private static final int CAPACITY = 12;

    /** The game. */
    private final Game game;
    /** The images. */
    private final Assets assets;
    /** The render commands of the frame. */
    private final CommandBuffer commands;
    /** The text drawer. */
    private final Lettering text;
    /** The texts. */
    private final GameStrings strings;
    /** The messages. */
    private final Notices notices;
    /** A number to draw. */
    private final StringBuilder number = new StringBuilder(CAPACITY);
    /** Real time, for the blinking. */
    private double time;

    /**
     * Creates the display.
     *
     * @param game The game.
     */
    Hud(Game game)
    {
        this.game = game;
        assets = game.getAssets();
        commands = game.getCommands();
        text = new Lettering(game.getText());
        strings = game.getStrings();
        notices = new Notices(strings, text);
    }

    /**
     * Forgets the messages, before a run.
     */
    void reset()
    {
        notices.reset();
    }

    /**
     * Reads the events of one update step of the run.
     *
     * @param race The run.
     * @param stepSeconds The step, in seconds.
     */
    void update(Race race, double stepSeconds)
    {
        notices.update(race, stepSeconds);
    }

    /**
     * Draws the display of the frame.
     *
     * @param race The run.
     * @param paused {@code true} while the run is paused.
     * @param newBest {@code true} if the run ended on a new best score.
     * @param seconds The real time since the last frame, in seconds.
     */
    void render(Race race, boolean paused, boolean newBest, double seconds)
    {
        time += seconds;
        final boolean touch = game.getControls().isTouch();
        if (paused)
        {
            fill(0.0F, 0.0F, Game.WIDTH, Game.HEIGHT, TRACK, VEIL_ALPHA);
        }
        text.left(strings.get(SCORE), LEFT, LABEL_Y, 1, MenuScene.SAND);
        text.left(write(race.getScore()), LEFT, SCORE_Y, 2, MenuScene.WHITE);
        for (int i = 0; i < Tuning.MAX_CHARGES; i++)
        {
            if (i < race.getCharges() || i < Tuning.START_CHARGES)
            {
                final int x = LEFT + CHARGE_STEP / 2 + i * CHARGE_STEP;
                icon(i < race.getCharges() ? CELL_CHARGE : CELL_SPENT, (float) x, CHARGE_Y);
            }
        }
        renderClock(race);
        final int right = touch ? RIGHT_TOUCH : RIGHT;
        text.right(write((int) Math.round(race.getSpeed() * Tuning.KMH)), right, SPEED_Y, SPEED_SCALE,
                       race.isTurbo() ? MenuScene.COPPER : MenuScene.WHITE);
        text.right(strings.get(SPEED), right, UNIT_Y, 1, MenuScene.SAND);
        notices.render(race, paused, newBest ? -1 : game.getBest(), touch, seconds);
    }

    /**
     * Draws the clock and the progress along the road.
     *
     * @param race The run.
     */
    private void renderClock(Race race)
    {
        final double center = Game.WIDTH / 2.0;
        final double clock = race.getClock();
        final boolean low = clock <= LOW && race.getPhase() != Phase.GOAL;
        final boolean lit = !low || time % BLINK < BLINK / 2.0;
        text.centered(strings.get(TIME_KEY), center, LABEL_Y, 1, MenuScene.SAND);
        text.centered(write((int) Math.ceil(clock)), center, CLOCK_Y, CLOCK_SCALE, lit ? MenuScene.WHITE : Notices.RED);
        final Course course = race.getCourse();
        final double start = course.getLine(0);
        final double length = course.getGoal() - start;
        final int left = (Game.WIDTH - BAR_WIDTH) / 2;
        fill((float) left, (float) BAR_Y, BAR_WIDTH, BAR_HEIGHT, TRACK, TRACK_ALPHA);
        fill((float) left, (float) BAR_Y, BAR_WIDTH * race.getProgress(), BAR_HEIGHT, MenuScene.COPPER, 1.0F);
        for (int line = 1; line < Course.LINES; line++)
        {
            final double part = (course.getLine(line) - start) / length;
            final int x = left + (int) Math.round(BAR_WIDTH * part);
            icon(line == Course.STAGES ? CELL_GOAL : CELL_CHECK, (float) x, (float) BAR_Y);
        }
        final int car = left + (int) Math.round(BAR_WIDTH * race.getProgress());
        icon(CELL_CAR, (float) car, (float) BAR_Y);
    }

    /**
     * Writes a number in the buffer.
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
     * Draws a cell of the sheet of the display, the middle of its bottom edge on a point.
     *
     * @param cell The cell.
     * @param x The horizontal position of the point, in pixels.
     * @param y The vertical position of the point, in pixels.
     */
    private void icon(int cell, float x, float y)
    {
        final SpriteSheet sheet = assets.getHud();
        commands.add(sheet.getImage().getTexture(),
                     sheet.getCellX(cell),
                     sheet.getCellY(cell),
                     sheet.getCellWidth(),
                     sheet.getCellHeight())
                .position(x, y)
                .pivot((float) (sheet.getCellWidth() / 2.0), (float) sheet.getCellHeight())
                .layer(LAYER);
    }

    /**
     * Fills a rectangle.
     *
     * @param x The left edge, in pixels.
     * @param y The top edge, in pixels.
     * @param width The width, in pixels.
     * @param height The height, in pixels.
     * @param color The color.
     * @param alpha The opacity.
     */
    private void fill(float x, float y, double width, double height, int color, float alpha)
    {
        final Image white = assets.getWhite();
        if (width > 0.0)
        {
            commands.add(white.getTexture(), 0, 0, white.getWidth(), white.getHeight())
                    .position(x, y)
                    .scale((float) (width / white.getWidth()), (float) (height / white.getHeight()))
                    .tint(color)
                    .alpha(alpha)
                    .layer(LAYER);
        }
    }

    /**
     * Returns the messages.
     *
     * @return The messages.
     */
    Notices getNotices()
    {
        return notices;
    }
}
