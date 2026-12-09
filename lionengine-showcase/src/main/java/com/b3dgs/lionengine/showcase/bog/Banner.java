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
package com.b3dgs.lionengine.showcase.bog;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.GameText;

/**
 * The banner of the end of a match (ADR-0272, "End of a match"; ADR-0286), over the world dimmed: {@code VICTORY},
 * {@code DEFEAT} or {@code DRAW} for the player, the time of the match and the statistics of both sides (units trained
 * and lost, enemies slain, buildings built and lost, gold and wood gathered), the player's side first; after
 * {@value #WAIT} s, a line tells that any key, click or touch goes back to the menu. Its texts are written once, when
 * the match ends.
 */
final class Banner
{
    /** Seconds before a key goes back to the menu. */
    static final double WAIT = 3.0;
    /** Keys of the texts of the statistics, in the order of {@link Side#TRAINED} to {@link Side#WOOD_GATHERED}. */
    private static final String[] STATISTICS =
    {
        "end.trained", "end.lost", "end.slain", "end.built", "end.razed", "end.gold", "end.wood"
    };
    /** The dimming of the world. */
    private static final int DIM = 0xB00A080E;
    /** Layer of the dimming. */
    private static final int DIM_LAYER = Assets.TEXT_LAYER - 1;
    /** Top of the title, in pixels of the frame. */
    private static final int TITLE_Y = 50;
    /** Scale of the title. */
    private static final int TITLE_SCALE = 3;
    /** Top of the time, in pixels of the frame. */
    private static final int TIME_Y = 100;
    /** Vertical position of the line under the title, in pixels. */
    private static final int NOTE_Y = 82;
    /** Top of the heads of the columns, in pixels of the frame. */
    private static final int HEAD_Y = 130;
    /** Space between two rows, in pixels. */
    private static final int ROW = 16;
    /** Left of the names of the statistics. */
    private static final int LABEL_X = Lens.X + 60;
    /** Right of the column of the player's side. */
    private static final int FIRST_X = Lens.X + 360;
    /** Widest name of a statistic, in pixels, with room for the values. */
    static final int LABEL_WIDTH = FIRST_X - LABEL_X - 60;
    /** Right of the column of the other side. */
    private static final int SECOND_X = Lens.X + 460;
    /** Top of the line that tells how to go on. */
    private static final int CONTINUE_Y = Lens.Y + Lens.HEIGHT - 30;
    /** Seconds in a minute. */
    private static final int MINUTE = 60;
    /** Below ten. */
    private static final int TEN = 10;

    /** The values of the statistics, the player's side then the other, as texts. */
    private final String[][] values = new String[Side.COUNT][STATISTICS.length];
    /** The names of the statistics. */
    private final String[] labels = new String[STATISTICS.length];
    /** The heads of the columns: the factions, the player's first. */
    private final String[] heads = new String[Side.COUNT];
    /** The colors of the heads: the colors of the sides. */
    private final int[] colors = new int[Side.COUNT];
    /** The title. */
    private String title = "";
    /** The time of the match. */
    private String time = "";
    /** The line that tells how to go on. */
    private String next = "";
    /** The line under the title, empty for none. */
    private String note = "";
    /** Seconds since the end. */
    private double shown;
    /** Whether a match ended. */
    private boolean ended;

    /**
     * Returns the banner, hidden.
     *
     * @return The banner.
     */
    static Banner create()
    {
        return new Banner();
    }

    /**
     * Creates the banner, hidden.
     */
    private Banner()
    {
        super();
    }

    /**
     * Shows the end of a match for the player, or of a demo: the name of the winning faction (ADR-0287).
     *
     * @param match The match, ended.
     * @param player The side of the player, side 1 in a demo.
     * @param strings The texts.
     * @param demo {@code true} for a demo.
     */
    void show(Match match, int player, GameStrings strings, boolean demo)
    {
        final int result = match.getResult();
        if (result == Realm.DRAW)
        {
            title = strings.get("end.draw");
        }
        else if (demo)
        {
            title = strings.get(match.getSide(result).getFaction().getKey());
        }
        else
        {
            title = strings.get(result == player ? "end.victory" : "end.defeat");
        }
        time = strings.append(new StringBuilder(), "end.time", clock(match.getTime())).toString();
        next = strings.get("end.continue");
        final int other = Side.COUNT + 1 - player;
        heads[0] = strings.get(match.getSide(player).getFaction().getKey());
        heads[1] = strings.get(match.getSide(other).getFaction().getKey());
        colors[0] = Minimap.getColor(player);
        colors[1] = Minimap.getColor(other);
        for (int statistic = 0; statistic < STATISTICS.length; statistic++)
        {
            labels[statistic] = strings.get(STATISTICS[statistic]);
            values[0][statistic] = String.valueOf(match.getSide(player).getCount(statistic));
            values[1][statistic] = String.valueOf(match.getSide(other).getCount(statistic));
        }
        shown = 0.0;
        ended = true;
    }

    /**
     * Writes a time as minutes and seconds.
     *
     * @param seconds The time, in seconds.
     * @return The text, {@code M:SS}.
     */
    private static String clock(double seconds)
    {
        final int whole = (int) seconds;
        final int rest = whole % MINUTE;
        return whole / MINUTE + (rest < TEN ? ":0" : ":") + rest;
    }

    /**
     * Hides the banner: a new match.
     */
    void hide()
    {
        note = "";
        ended = false;
        shown = 0.0;
    }

    /**
     * Counts the time since the end.
     *
     * @param seconds The time passed, in seconds.
     */
    void update(double seconds)
    {
        shown += seconds;
    }

    /**
     * Tells whether the banner is shown: the match ended.
     *
     * @return {@code true} if shown.
     */
    boolean isShown()
    {
        return ended;
    }

    /**
     * Tells whether a key may go back to the menu: {@value #WAIT} s after the end.
     *
     * @return {@code true} if it may.
     */
    boolean isReady()
    {
        return ended && shown >= WAIT;
    }

    /**
     * Sets the line shown under the title: {@code YOUR OPPONENT LEFT} in network play (ADR-0288).
     *
     * @param line The line, empty for none.
     */
    void setNote(String line)
    {
        note = line;
    }

    /**
     * Returns the line under the title.
     *
     * @return The line, empty for none.
     */
    String getNote()
    {
        return note;
    }

    /**
     * Returns the title shown.
     *
     * @return The title, empty while hidden.
     */
    String getTitle()
    {
        return ended ? title : "";
    }

    /**
     * Returns a value shown of a statistic.
     *
     * @param column {@code 0} for the player's side, {@code 1} for the other.
     * @param statistic The statistic, {@link Side#TRAINED} to {@link Side#WOOD_GATHERED}.
     * @return The value, as shown.
     */
    String getValue(int column, int statistic)
    {
        return values[column][statistic];
    }

    /**
     * Draws the banner, when shown.
     *
     * @param commands The command buffer.
     * @param shapes The shapes of the view.
     * @param text The text of the game.
     */
    void render(CommandBuffer commands, Shapes shapes, GameText text)
    {
        if (ended)
        {
            shapes.color(DIM).layer(DIM_LAYER);
            shapes.fillRectangle(commands, Lens.X, Lens.Y, Lens.WIDTH, Lens.HEIGHT);
            final double middle = Lens.X + Lens.WIDTH / 2.0;
            text.drawCentered(title, middle, TITLE_Y, TITLE_SCALE, MenuScene.EMBER);
            text.drawCentered(note, middle, NOTE_Y, 1, MenuScene.BONE);
            text.drawCentered(time, middle, TIME_Y, 1, MenuScene.BONE);
            text.drawRight(heads[0], FIRST_X, HEAD_Y, 1, colors[0]);
            text.drawRight(heads[1], SECOND_X, HEAD_Y, 1, colors[1]);
            for (int statistic = 0; statistic < STATISTICS.length; statistic++)
            {
                final int y = HEAD_Y + ROW * (statistic + 1);
                text.draw(labels[statistic], LABEL_X, y, 1, MenuScene.BONE);
                text.drawRight(values[0][statistic], FIRST_X, y, 1, MenuScene.BONE);
                text.drawRight(values[1][statistic], SECOND_X, y, 1, MenuScene.BONE);
            }
            if (isReady())
            {
                text.drawCentered(next, middle, CONTINUE_Y, 1, MenuScene.EMBER);
            }
        }
    }
}
