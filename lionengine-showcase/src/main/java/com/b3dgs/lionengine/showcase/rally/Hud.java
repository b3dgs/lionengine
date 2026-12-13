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
package com.b3dgs.lionengine.showcase.rally;

import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.GameText;

/**
 * The heads-up display of a match: the time of play, the score of each player next to its side, the serve hint and the
 * end of the match.
 *
 * <p>
 * In the horizontal view the time is above the court and the scores are on the left and right of it, next to their
 * players. In the vertical view the time is on the left of the court and the scores on its right, player 2 at the top
 * and player 1 at the bottom, again next to their players. Every label is a text in the language of the player
 * (ADR-0204), read from the strings each frame or built when a match starts, so drawing allocates nothing.
 * </p>
 */
final class Hud
{
    /** Color of player 1. */
    static final int CYAN = 0xFF2DE2E6;
    /** Color of player 2. */
    static final int MAGENTA = 0xFFFF3F9E;
    /** Color of the wall and the hints. */
    static final int LAVENDER = 0xFFC8BEFF;
    /** Color of the time. */
    private static final int WHITE = 0xFFFFFFFF;
    /** Scale of the scores. */
    private static final int SCORE_SCALE = 6;
    /** Scale of the time. */
    private static final int TIME_SCALE = 3;
    /** Scale of the end banner. */
    private static final int BANNER_SCALE = 4;
    /** Distance from a label to the top of its score. */
    private static final int LABEL_GAP = 22;
    /** Distance from the top of the time label to the time. */
    private static final int TIME_GAP = 12;
    /** Center of the left column, horizontal view. */
    private static final int LEFT_X = 80;
    /** Center of the right column, horizontal view. */
    private static final int RIGHT_X = 560;
    /** Top of the scores, horizontal view. */
    private static final int SCORE_Y = 156;
    /** Top of the time, horizontal view. */
    private static final int TIME_Y = 18;
    /** Center of the time column, vertical view. */
    private static final int TIME_COLUMN_X = 100;
    /** Top of the time, vertical view. */
    private static final double TIME_COLUMN_Y = 176.0;
    /** Center of the score column, vertical view. */
    private static final int SCORE_COLUMN_X = 540;
    /** Top of the score of player 2, vertical view. */
    private static final int TOP_SCORE_Y = 58;
    /** Top of the score of player 1, vertical view. */
    private static final int BOTTOM_SCORE_Y = 262;
    /** Top of the hint line. */
    private static final int HINT_Y = 346;
    /** Left edge and top of the key reminder. */
    private static final int CORNER = 4;
    /** Top of the end banner. */
    private static final double BANNER_Y = 150.0;
    /** Distance from the banner to the line below it. */
    private static final int BANNER_GAP = 44;
    /** Key of the label of the time. */
    private static final String TIME = "hud.time";
    /** Key of the key reminder. */
    private static final String KEYS = "hud.keys";
    /** Key of the line below the end banner. */
    private static final String AGAIN = "hud.again";
    /** Start of the key of the label of a player. */
    private static final String LABEL = "hud.";
    /** Start of the key of the banner of a win of a player. */
    private static final String WINS = "hud.wins.";
    /** Key of the serve hint of the mouse player in the two-player mode: the label of the player is {@code {0}}. */
    private static final String SERVE_CLICK = "hud.serve.click";
    /**
     * Key of the serve hint of the keyboard player in the two-player mode: the label of the player is {@code {0}}, the
     * key {@code {1}}.
     */
    private static final String SERVE_KEY = "hud.serve.key";
    /** Key of the serve hint of a player with the mouse and the keyboard: the key is {@code {0}}. */
    private static final String SERVE_CLICK_OR_KEY = "hud.serve.click_or_key";
    /** Player 1 in the two-player mode, in the keys of its texts. */
    private static final String P1 = "p1";
    /** Player 2 in the two-player mode, in the keys of its texts. */
    private static final String P2 = "p2";
    /** The current run in solo, in the keys of its texts. */
    private static final String RUN = "run";
    /** The best run in solo, in the keys of its texts. */
    private static final String BEST = "best";
    /** The human player against the computer, in the keys of its texts. */
    private static final String YOU = "you";
    /** The computer, in the keys of its texts. */
    private static final String CPU = "cpu";
    /** The computer as player 1 in the demo, in the keys of its texts. */
    private static final String CPU1 = "cpu1";
    /** The computer as player 2 in the demo, in the keys of its texts. */
    private static final String CPU2 = "cpu2";
    /** No hint. */
    private static final String NONE = "";

    /** Text drawer. */
    private final GameText text;
    /** The texts of the game. */
    private final GameStrings strings;
    /** Label of player 1. */
    private String firstLabel = "";
    /** Label of player 2. */
    private String secondLabel = "";
    /** Hint of a serve of player 1. */
    private String firstHint = "";
    /** Hint of a serve of player 2, empty for the computer. */
    private String secondHint = "";
    /** Banner of a win of player 1. */
    private String firstWins = "";
    /** Banner of a win of player 2. */
    private String secondWins = "";

    /**
     * Creates the display.
     *
     * @param text The text drawer.
     * @param strings The texts of the game.
     */
    Hud(GameText text, GameStrings strings)
    {
        this.text = text;
        this.strings = strings;
    }

    /**
     * Computes the labels of a match, in the language of the player: it does not change during a match.
     *
     * @param settings The options of the match.
     */
    void prepare(Settings settings)
    {
        final String serve = settings.getKeys().getLabel(Settings.KEY_SERVE);
        final Settings.Mode mode = settings.getMode();
        if (mode == Settings.Mode.TWO_PLAYERS)
        {
            setLabels(P1, P2);
            firstHint = format(SERVE_CLICK, firstLabel);
            secondHint = format(SERVE_KEY, secondLabel, serve);
        }
        else if (mode.isDemo())
        {
            setLabels(CPU1, CPU2);
            firstHint = NONE;
            secondHint = NONE;
        }
        else
        {
            final boolean solo = mode == Settings.Mode.SOLO_WALL;
            setLabels(solo ? RUN : YOU, solo ? BEST : CPU);
            firstHint = format(SERVE_CLICK_OR_KEY, serve);
            secondHint = NONE;
        }
    }

    /**
     * Sets the player labels and the banners made from them.
     *
     * @param first Player 1 in the keys of its texts.
     * @param second Player 2 in the keys of its texts.
     */
    private void setLabels(String first, String second)
    {
        firstLabel = strings.get(LABEL + first);
        secondLabel = strings.get(LABEL + second);
        firstWins = strings.get(WINS + first);
        secondWins = strings.get(WINS + second);
    }

    /**
     * Returns a text with its arguments.
     *
     * @param key The key of the text.
     * @param arguments The arguments of {@code {0}} and {@code {1}}.
     * @return The text.
     */
    private String format(String key, CharSequence... arguments)
    {
        return strings.append(new StringBuilder(), key, arguments).toString();
    }

    /**
     * Draws the display of a match.
     *
     * @param match The match.
     * @param view The view.
     */
    void render(Match match, Settings.View view)
    {
        if (view == Settings.View.HORIZONTAL)
        {
            text.drawTime(match.getTime(), Game.WIDTH / 2.0, TIME_Y, TIME_SCALE, WHITE);
            renderScore(firstLabel, match.getFirstScore(), LEFT_X, SCORE_Y, CYAN);
            renderScore(secondLabel, match.getSecondScore(), RIGHT_X, SCORE_Y, MAGENTA);
        }
        else
        {
            text.drawCentered(strings.get(TIME), TIME_COLUMN_X, TIME_COLUMN_Y - TIME_GAP, 1, LAVENDER);
            text.drawTime(match.getTime(), TIME_COLUMN_X, TIME_COLUMN_Y, TIME_SCALE, WHITE);
            renderScore(secondLabel, match.getSecondScore(), SCORE_COLUMN_X, TOP_SCORE_Y, MAGENTA);
            renderScore(firstLabel, match.getFirstScore(), SCORE_COLUMN_X, BOTTOM_SCORE_Y, CYAN);
        }
        text.draw(strings.get(KEYS), CORNER, CORNER, 1, LAVENDER);
        if (match.isOver())
        {
            final boolean first = match.getWinner() == Match.FIRST;
            final int color = first ? CYAN : MAGENTA;
            text.drawCentered(first ? firstWins : secondWins, Game.WIDTH / 2.0, BANNER_Y, BANNER_SCALE, color);
            text.drawCentered(strings.get(AGAIN), Game.WIDTH / 2.0, BANNER_Y + BANNER_GAP, 1, WHITE);
        }
        else if (match.isServing())
        {
            final boolean first = match.getServer() == Match.FIRST;
            text.drawCentered(first ? firstHint : secondHint, Game.WIDTH / 2.0, HINT_Y, 1, first ? CYAN : MAGENTA);
        }
    }

    /**
     * Draws a score with its label above it.
     *
     * @param label The label.
     * @param score The score.
     * @param x The center.
     * @param y The top of the score.
     * @param color The color of the player.
     */
    private void renderScore(String label, int score, double x, double y, int color)
    {
        text.drawCentered(label, x, y - LABEL_GAP, 2, color);
        text.drawNumber(score, x, y, SCORE_SCALE, color);
    }
}
