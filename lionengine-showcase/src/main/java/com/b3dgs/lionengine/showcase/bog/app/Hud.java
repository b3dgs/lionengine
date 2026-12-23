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

import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.bog.Events;

/**
 * The messages of the player (real-time-strategy.md, "Display"; ADR-0284 decision 13): the newest message of the side
 * of the player (a refusal or a notice) is shown for {@value #MESSAGE_TIME} s at the top of the world view, replacing
 * the one before. The resources bar is the panel's ({@link Tally}, ADR-0285).
 */
final class Hud
{
    /** Time a message is shown, in seconds. */
    static final double MESSAGE_TIME = 3.0;
    /** Color of a message. */
    static final int MESSAGE_COLOR = 0xFFF0C050;
    /** Top of a message, in pixels of the frame. */
    private static final int MESSAGE_Y = Lens.Y + 6;

    /** The text of the message shown, {@code null} if none. */
    private String message;
    /** Time the message is still shown, in seconds. */
    private double left;

    /**
     * Creates the messages, none shown.
     */
    Hud()
    {
        super();
    }

    /**
     * Takes the newest message of the side of the player among the events of a step.
     *
     * @param events The events.
     * @param side The side of the player.
     * @param strings The texts of the game.
     */
    void hear(Events events, int side, GameStrings strings)
    {
        for (int i = 0; i < events.getCount(); i++)
        {
            if (events.getSide(i) == side && Events.isMessage(events.getKind(i)))
            {
                message = strings.get(Events.getMessageKey(events.getKind(i)));
                left = MESSAGE_TIME;
            }
        }
    }

    /**
     * Counts the time of the message down.
     *
     * @param seconds The step, in seconds.
     */
    void update(double seconds)
    {
        left -= seconds;
        if (left <= 0.0)
        {
            message = null;
        }
    }

    /**
     * Forgets the message: a new match.
     */
    void clear()
    {
        message = null;
        left = 0.0;
    }

    /**
     * Returns the message shown.
     *
     * @return Its text, {@code null} if none.
     */
    String getMessage()
    {
        return message;
    }

    /**
     * Draws the message at the top of the world view, if any.
     *
     * @param text The text of the game.
     */
    void render(GameText text)
    {
        if (message != null)
        {
            final double middle = Lens.X + Lens.WIDTH / 2.0;
            text.drawCentered(message, middle, MESSAGE_Y, 1, MESSAGE_COLOR);
        }
    }
}
