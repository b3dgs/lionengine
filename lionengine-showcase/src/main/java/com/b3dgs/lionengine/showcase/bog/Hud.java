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

import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.GameText;

/**
 * The resources bar and the messages of the player (ADR-0272, "Panel", ADR-0284), until the panel of batch 3: the bar
 * is drawn on the top bar of the frame with the font of the game, the gold, wood and food icons with the gold, the wood
 * and the food used over provided, the time of the match on the right; the newest message of the side of the player
 * (a refusal or a notice) is shown for {@value #MESSAGE_TIME} s at the top of the world view, replacing the one before.
 */
final class Hud
{
    /** Time a message is shown, in seconds. */
    static final double MESSAGE_TIME = 3.0;
    /** Layer of the icons, over the top bar. */
    static final int ICON_LAYER = 9;
    /** Color of the texts of the bar. */
    static final int TEXT_COLOR = 0xFFE6DDC4;
    /** Color of a message. */
    static final int MESSAGE_COLOR = 0xFFF0C050;
    /** Icon of the gold. */
    static final int GOLD = 0;
    /** Icon of the wood. */
    static final int WOOD = 1;
    /** Icon of the food. */
    static final int FOOD = 2;
    /** Left of the gold icon, in pixels of the frame. */
    private static final int GOLD_X = Lens.X + 4;
    /** Left of the wood icon, in pixels of the frame. */
    private static final int WOOD_X = GOLD_X + 64;
    /** Left of the food icon, in pixels of the frame. */
    private static final int FOOD_X = WOOD_X + 64;
    /** Space between an icon and its number, in pixels. */
    private static final int GAP = 13;
    /** Top of the icons and the texts of the bar, in pixels. */
    private static final int TOP = 1;
    /** Top of the icons of the bar, in pixels. */
    private static final float ICON_TOP = 1.0F;
    /** Left of the gold, in pixels of the frame. */
    private static final int GOLD_TEXT = GOLD_X + GAP;
    /** Left of the wood, in pixels of the frame. */
    private static final int WOOD_TEXT = WOOD_X + GAP;
    /** Left of the food, in pixels of the frame. */
    private static final int FOOD_TEXT = FOOD_X + GAP;
    /** Right of the time of the match, in pixels. */
    private static final int TIME_RIGHT = Game.WIDTH - 4;
    /** Top of a message, in pixels of the frame. */
    private static final int MESSAGE_Y = Lens.Y + 6;
    /** Seconds in a minute. */
    private static final int MINUTE = 60;
    /** Below ten. */
    private static final int TEN = 10;
    /** The separator of the food. */
    private static final String OVER = " / ";

    /** The line of a text drawn. */
    private final StringBuilder line = new StringBuilder();
    /** The text of the message shown, {@code null} if none. */
    private String message;
    /** Time the message is still shown, in seconds. */
    private double left;

    /**
     * Creates the bar, no message.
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
     * Draws the bar and the message over the frame.
     *
     * @param commands The command buffer, the whole frame as its viewport.
     * @param text The text of the game.
     * @param icons The sheet of the resource icons.
     * @param side The side of the player.
     * @param time The time of the match, in seconds.
     */
    void render(CommandBuffer commands, GameText text, SpriteSheet icons, Side side, double time)
    {
        icon(commands, icons, GOLD, GOLD_X);
        icon(commands, icons, WOOD, WOOD_X);
        icon(commands, icons, FOOD, FOOD_X);
        line.setLength(0);
        line.append(side.getGold());
        text.draw(line, GOLD_TEXT, TOP, 1, TEXT_COLOR);
        line.setLength(0);
        line.append(side.getWood());
        text.draw(line, WOOD_TEXT, TOP, 1, TEXT_COLOR);
        line.setLength(0);
        line.append(side.getFoodUsed()).append(OVER).append(side.getFoodProvided());
        text.draw(line, FOOD_TEXT, TOP, 1, TEXT_COLOR);
        final int seconds = (int) time;
        line.setLength(0);
        line.append(seconds / MINUTE).append(':');
        if (seconds % MINUTE < TEN)
        {
            line.append('0');
        }
        line.append(seconds % MINUTE);
        text.drawRight(line, TIME_RIGHT, TOP, 1, TEXT_COLOR);
        if (message != null)
        {
            final double middle = Lens.X + Lens.WIDTH / 2.0;
            text.drawCentered(message, middle, MESSAGE_Y, 1, MESSAGE_COLOR);
        }
    }

    /**
     * Draws a resource icon on the top bar.
     *
     * @param commands The command buffer.
     * @param icons The sheet of the icons.
     * @param index The icon.
     * @param x The left of the icon, in pixels of the frame.
     */
    private static void icon(CommandBuffer commands, SpriteSheet icons, int index, int x)
    {
        commands.add(icons.getImage().getTexture(),
                     icons.getCellX(index),
                     icons.getCellY(index),
                     icons.getCellWidth(),
                     icons.getCellHeight())
                .position((float) x, ICON_TOP)
                .layer(ICON_LAYER);
    }
}
