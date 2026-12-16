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
package com.b3dgs.lionengine.showcase.meadow;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.GameText;

/**
 * The display of a game: a band along the top with the health as hearts, the lives, the coins, the time played and
 * the score, and the messages in the middle of the screen (ready, pause, level cleared, game over), in the language of
 * the player (ADR-0204).
 */
final class Hud
{
    /** Layer of the band. */
    private static final int BAND_LAYER = 10;
    /** Layer of the icons. */
    private static final int ICON_LAYER = 11;
    /** Height of the band, in pixels. */
    private static final int BAND = 24;
    /** Color of the band. */
    static final int BAND_COLOR = 0xFF1E3A14;
    /** Opacity of the band. */
    private static final float BAND_ALPHA = 0.55F;
    /** Top of the icons. */
    private static final float ICON_Y = 4.0F;
    /** Top of the text of the band. */
    private static final int TEXT_Y = 7;
    /** Left edge of the hearts. */
    private static final int HEARTS_X = 8;
    /** Gap between two hearts. */
    private static final int HEART_GAP = 18;
    /** Left edge of the lives. */
    private static final int LIVES_X = 120;
    /** Left edge of the coins. */
    private static final int COINS_X = 200;
    /** Center of the time. */
    private static final int TIME_X = 370;
    /** Right edge of the score. */
    private static final int SCORE_X = 632;
    /** Icon of a full heart. */
    private static final int FULL = 0;
    /** Icon of an empty heart. */
    private static final int EMPTY = 1;
    /** Icon of the fox. */
    private static final int FOX = 2;
    /** Icon of a coin. */
    private static final int COIN = 3;
    /** Icon of the clock. */
    private static final int CLOCK = 4;
    /** Top of the message. */
    private static final int MESSAGE_Y = 140;
    /** Top of the second line of a message. */
    private static final int DETAIL_Y = 180;
    /** Top of the third line of a message. */
    private static final int PROMPT_Y = 210;
    /** Scale of a message. */
    private static final int MESSAGE_SCALE = 3;
    /** Color of the messages. */
    private static final int YELLOW = 0xFFFFE14D;
    /** Key of the label of the score. */
    private static final String SCORE = "hud.score";
    /** Key of the prompt of the end of a game. */
    private static final String PRESS_ENTER = "hud.press_enter";
    /** Key of the message of a pause. */
    private static final String PAUSED = "hud.paused";
    /** Key of the message at the start. */
    private static final String READY = "hud.ready";
    /** Key of the line under it when changes of the meadow of the player no longer apply, plural. */
    private static final String SKIPPED = "edit.skipped";
    /** Key of the message of a game over. */
    private static final String OVER = "hud.over";
    /** Key of the first part of the message of a cleared level, ending with its space. */
    private static final String CLEAR_START = "hud.clear.start";
    /** Key of the second part of the message of a cleared level. */
    private static final String CLEAR_END = "hud.clear.end";
    /** Separator of a label and its number. */
    private static final char SPACE = ' ';
    /** Label of the lives and the coins. */
    private static final String TIMES = "X";

    /** Images. */
    private final Assets assets;
    /** Render commands of the frame. */
    private final CommandBuffer commands;
    /** Text drawer. */
    private final GameText text;
    /** The texts of the game. */
    private final GameStrings strings;
    /** The meadow of the player, which tells the changes lost at its last load. */
    private final MyMeadow meadow;
    /** Score as text, reused. */
    private final StringBuilder buffer = new StringBuilder();

    /**
     * Creates the display.
     *
     * @param game The game.
     */
    Hud(Game game)
    {
        assets = game.getAssets();
        commands = game.getCommands();
        text = game.getText();
        strings = game.getStrings();
        meadow = game.getMyMeadow();
    }

    /**
     * Draws the display of a stage.
     *
     * @param stage The stage.
     * @param paused {@code true} while paused.
     */
    void render(Stage stage, boolean paused)
    {
        final Image white = assets.getWhite();
        commands.add(white.getTexture(), 0, 0, white.getWidth(), white.getHeight())
                .scale((float) ((double) Game.WIDTH / white.getWidth()), (float) ((double) BAND / white.getHeight()))
                .tint(BAND_COLOR)
                .alpha(BAND_ALPHA)
                .layer(BAND_LAYER);
        for (int i = 0; i < stage.getMaxHealth(); i++)
        {
            drawIcon(i < stage.getHealth() ? FULL : EMPTY, HEARTS_X + i * HEART_GAP);
        }
        drawIcon(FOX, LIVES_X);
        drawCount(stage.getLives(), LIVES_X);
        drawIcon(COIN, COINS_X);
        drawCount(stage.getCoins(), COINS_X);
        drawIcon(CLOCK, TIME_X - HEART_GAP * 2);
        text.drawTime(stage.getTime(), TIME_X, TEXT_Y, 1, MenuScene.WHITE);
        buffer.setLength(0);
        buffer.append(strings.get(SCORE)).append(SPACE).append(stage.getScore());
        text.drawRight(buffer, SCORE_X, TEXT_Y, 1, MenuScene.WHITE);
        renderMessage(stage, paused);
    }

    /**
     * Draws the message of the state, if any.
     *
     * @param stage The stage.
     * @param paused {@code true} while paused.
     */
    private void renderMessage(Stage stage, boolean paused)
    {
        final double center = Game.WIDTH / 2.0;
        final StageState state = stage.getState();
        if (paused)
        {
            text.drawCentered(strings.get(PAUSED), center, MESSAGE_Y, MESSAGE_SCALE, YELLOW);
        }
        else if (state == StageState.READY)
        {
            text.drawCentered(strings.get(READY), center, MESSAGE_Y, MESSAGE_SCALE, YELLOW);
            if (meadow.getLost() > 0)
            {
                buffer.setLength(0);
                strings.appendPlural(buffer, SKIPPED, meadow.getLost());
                text.drawCentered(buffer, center, DETAIL_Y, 1, MenuScene.WHITE);
            }
        }
        else if (state == StageState.OVER)
        {
            text.drawCentered(strings.get(OVER), center, MESSAGE_Y, MESSAGE_SCALE, YELLOW);
            text.drawCentered(strings.get(PRESS_ENTER), center, PROMPT_Y, 1, MenuScene.WHITE);
        }
        else if (state == StageState.CLEARED && stage.getClock() <= 0.0)
        {
            text.drawTitle(strings.get(CLEAR_START),
                           strings.get(CLEAR_END),
                           center,
                           MESSAGE_Y,
                           MESSAGE_SCALE,
                           MenuScene.ORANGE,
                           MenuScene.GREEN);
            buffer.setLength(0);
            buffer.append(strings.get(SCORE)).append(SPACE);
            text.drawRight(buffer, center, DETAIL_Y, 1, MenuScene.WHITE);
            text.drawNumber(stage.getScore(), center + text.width(buffer, 1), DETAIL_Y, 1, YELLOW);
            text.drawCentered(strings.get(PRESS_ENTER), center, PROMPT_Y, 1, MenuScene.WHITE);
        }
    }

    /**
     * Draws an icon of the band.
     *
     * @param icon The icon.
     * @param x The left edge, in pixels.
     */
    private void drawIcon(int icon, int x)
    {
        final SpriteSheet icons = assets.getIcons();
        commands.add(icons.getImage().getTexture(),
                     icons.getCellX(icon),
                     icons.getCellY(icon),
                     icons.getCellWidth(),
                     icons.getCellHeight())
                .position((float) x, ICON_Y)
                .layer(ICON_LAYER);
    }

    /**
     * Draws a count after its icon.
     *
     * @param count The count.
     * @param x The left edge of the icon, in pixels.
     */
    private void drawCount(int count, int x)
    {
        final int left = x + assets.getIcons().getCellWidth() + 2;
        text.draw(TIMES, left, TEXT_Y, 1, MenuScene.WHITE);
        buffer.setLength(0);
        buffer.append(count);
        final int number = left + text.width(TIMES, 1) + 2;
        text.draw(buffer, number, TEXT_Y, 1, MenuScene.WHITE);
    }
}
