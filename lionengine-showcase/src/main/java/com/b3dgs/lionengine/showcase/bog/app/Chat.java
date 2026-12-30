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
package com.b3dgs.lionengine.showcase.bog.app;

import com.b3dgs.lionengine.network.ChatListener;
import com.b3dgs.lionengine.network.ChatMessage;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.GameText;

/**
 * The chat of a network match (real-time-strategy.md, "Network play"; ADR-0288): the lines received from the server,
 * the last {@value #LINES} shown {@value #SHOWN} s each at the bottom of the view, in the lobby and in play. The line
 * the player types is a {@link ChatLine}.
 */
final class Chat implements ChatListener
{
    /** The lines shown. */
    static final int LINES = 4;
    /** The time a line is shown, in seconds. */
    static final double SHOWN = 8.0;
    /** The height of a line, in pixels. */
    static final int ROW = 11;
    /** The key of a line: the name, then the text. */
    private static final String LINE = "chat.line";

    /** The names of the senders, the oldest first. */
    private final String[] names = new String[LINES];
    /** The texts, the oldest first. */
    private final String[] texts = new String[LINES];
    /** The time each line is still shown, in seconds. */
    private final double[] left = new double[LINES];
    /** The line drawn. */
    private final StringBuilder drawn = new StringBuilder();
    /** The lines shown. */
    private int count;
    /** The lines received. */
    private int received;

    /**
     * Creates an empty chat.
     */
    Chat()
    {
        super();
    }

    @Override
    public void onChat(ChatMessage message)
    {
        if (count == LINES)
        {
            System.arraycopy(names, 1, names, 0, LINES - 1);
            System.arraycopy(texts, 1, texts, 0, LINES - 1);
            System.arraycopy(left, 1, left, 0, LINES - 1);
            count--;
        }
        names[count] = message.getSenderName();
        texts[count] = message.getText();
        left[count] = SHOWN;
        count++;
        received++;
    }

    /**
     * Ages the lines: a line shown {@value #SHOWN} s goes.
     *
     * @param seconds The step, in seconds.
     */
    void update(double seconds)
    {
        int kept = 0;
        for (int i = 0; i < count; i++)
        {
            left[i] -= seconds;
            if (left[i] > 0.0)
            {
                names[kept] = names[i];
                texts[kept] = texts[i];
                left[kept] = left[i];
                kept++;
            }
        }
        count = kept;
    }

    /**
     * Returns the lines shown.
     *
     * @return The count, at most {@value #LINES}.
     */
    int getCount()
    {
        return count;
    }

    /**
     * Returns the text of a line shown.
     *
     * @param index The line, {@code 0} the oldest.
     * @return Its text.
     */
    String getText(int index)
    {
        return texts[index];
    }

    /**
     * Returns the lines received since the creation.
     *
     * @return The count.
     */
    int getReceived()
    {
        return received;
    }

    /**
     * Draws the lines shown, the last line at a height.
     *
     * @param text The text drawer.
     * @param strings The texts.
     * @param x The left of the lines, in pixels.
     * @param bottom The top of the last line, in pixels.
     */
    void render(GameText text, GameStrings strings, double x, double bottom)
    {
        for (int i = 0; i < count; i++)
        {
            drawn.setLength(0);
            strings.append(drawn, LINE, names[i], texts[i]);
            final int row = count - 1 - i;
            text.draw(drawn, x, bottom - (double) ROW * row, 1, Paint.BONE);
        }
    }
}
