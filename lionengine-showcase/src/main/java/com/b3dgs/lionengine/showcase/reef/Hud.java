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
package com.b3dgs.lionengine.showcase.reef;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.GameText;

/**
 * The heads-up display of a round: a band at the top with the score of each player, the level and the game time; the
 * lives in the left margin; and the messages of the round in a band across the maze: ready, cleared, paused, over.
 *
 * <p>
 * The display does not shake with the camera. Every label is a text in the language of the player (ADR-0204), read
 * from the strings each frame, and the numbers are written into a reused buffer, so drawing allocates nothing.
 * </p>
 */
final class Hud
{
    /** Layer of the bands, under the text. */
    private static final int BAND_LAYER = 9;
    /** Color of the bands. */
    private static final int BAND = 0xFF061428;
    /** Opacity of the bands. */
    private static final float BAND_ALPHA = 0.82F;
    /** Height of the top band. */
    private static final int TOP = 24;
    /** Margin of the text in the top band. */
    private static final int MARGIN = 6;
    /** Top of the text in the top band. */
    private static final int TEXT_Y = 2;
    /** Center of the time. */
    private static final int TIME_X = Game.WIDTH / 2;
    /** Right edge of the level. */
    private static final int LEVEL_X = TIME_X - 48;
    /** Center of the lives, in the left margin. */
    private static final int LIVES_X = 20;
    /** Top of the first life. */
    private static final int LIVES_Y = 40;
    /** Distance between two lives. */
    private static final int LIFE_GAP = 20;
    /** Top of the message band. */
    private static final int MESSAGE_Y = 162;
    /** Height of the message band. */
    private static final int MESSAGE_HEIGHT = 48;
    /** Top of the large message line. */
    private static final int LINE_Y = 168;
    /** Top of the small message line. */
    private static final int HINT_Y = 198;
    /** Scale of the large message. */
    private static final int MESSAGE_SCALE = 3;
    /** Key of the label of player 1. */
    private static final String P1 = "hud.p1";
    /** Key of the label of player 2. */
    private static final String P2 = "hud.p2";
    /** Key of the label of the level. */
    private static final String LEVEL = "hud.level";
    /** Key of the message at the start. */
    private static final String READY = "hud.ready";
    /** Key of the message of a cleared maze. */
    private static final String CLEAR = "hud.clear";
    /** Key of the message of the puffer of the computer caught for good. */
    private static final String CAUGHT = "hud.caught";
    /** Key of the message of a game over. */
    private static final String OVER = "hud.over";
    /** Key of the message of the puffer of the computer escaping. */
    private static final String ESCAPED = "hud.escaped";
    /** Key of the hint of a game over. */
    private static final String BACK = "hud.back";
    /** Key of the message of a pause. */
    private static final String PAUSED = "hud.paused";
    /** Key of the hint of a pause. */
    private static final String RESUME = "hud.resume";
    /** Key of the hint at the start, for the puffers. */
    private static final String EAT = "hud.eat";
    /** Key of the hint at the start, for the jellies. */
    private static final String HUNT = "hud.hunt";
    /** Key of the hint of a spectator. */
    private static final String WATCH = "hud.watch";
    /** Separator of a label and its number. */
    private static final char SPACE = ' ';
    /** Capacity of the number buffer. */
    private static final int CAPACITY = 16;

    /** Images. */
    private final Assets assets;
    /** Render commands of the frame. */
    private final CommandBuffer commands;
    /** Text drawer. */
    private final GameText text;
    /** The texts of the game. */
    private final GameStrings strings;
    /** Buffer of a label and a number. */
    private final StringBuilder buffer = new StringBuilder(CAPACITY);

    /**
     * Creates the display.
     *
     * @param game The game.
     */
    Hud(Game game)
    {
        assets = game.getAssets();
        text = game.getText();
        strings = game.getStrings();
        commands = game.getCommands();
    }

    /**
     * Draws the display of a round.
     *
     * @param round The round.
     * @param paused {@code true} while the game is paused.
     */
    void render(Round round, boolean paused)
    {
        band(0, TOP);
        if (round.getPlayers() > 0)
        {
            text.draw(label(P1, round.getScore(0)), MARGIN, TEXT_Y, 2, Board.PLAYER1);
        }
        if (round.getPlayers() > 1)
        {
            text.drawRight(label(P2, round.getScore(1)), (double) Game.WIDTH - MARGIN, TEXT_Y, 2, Board.PLAYER2);
        }
        text.drawRight(label(LEVEL, round.getLevel()), LEVEL_X, TEXT_Y, 2, MenuScene.FOAM);
        text.drawTime(round.getTime(), TIME_X, TEXT_Y, 2, MenuScene.WHITE);
        final SpriteSheet puffs = assets.getPuffs();
        for (int i = 0; i < round.getLives(); i++)
        {
            commands.add(puffs.getImage().getTexture(), 0, 0, puffs.getCellWidth(), puffs.getCellHeight())
                    .position((float) (LIVES_X - puffs.getCellWidth() / 2.0), (float) (LIVES_Y + i * (double) LIFE_GAP))
                    .layer(BAND_LAYER);
        }
        if (paused)
        {
            message(PAUSED, RESUME, MenuScene.FOAM);
        }
        else
        {
            renderState(round);
        }
    }

    /**
     * Draws the message of the state of a round.
     *
     * @param round The round.
     */
    private void renderState(Round round)
    {
        final RoundState state = round.getState();
        if (state == RoundState.READY)
        {
            message(READY, hint(round), MenuScene.GOLD);
        }
        else if (state == RoundState.CLEARED)
        {
            message(round.isReverse() ? CAUGHT : CLEAR, round.getMaze().getKey(), MenuScene.GOLD);
        }
        else if (state == RoundState.OVER)
        {
            message(round.isReverse() ? ESCAPED : OVER, BACK, MenuScene.CORAL);
        }
    }

    /**
     * Returns the key of the hint at the start of a level.
     *
     * @param round The game.
     * @return The hint of the side of the players.
     */
    private static String hint(Round round)
    {
        final String hint;
        if (round.isSpectator())
        {
            hint = WATCH;
        }
        else
        {
            hint = round.isReverse() ? HUNT : EAT;
        }
        return hint;
    }

    /**
     * Draws a message in a band across the maze.
     *
     * @param line The key of the text of the large line.
     * @param hint The key of the text of the small line below it.
     * @param color The color of the large line.
     */
    private void message(String line, String hint, int color)
    {
        band(MESSAGE_Y, MESSAGE_HEIGHT);
        text.drawCentered(strings.get(line), Game.WIDTH / 2.0, LINE_Y, MESSAGE_SCALE, color);
        text.drawCentered(strings.get(hint), Game.WIDTH / 2.0, HINT_Y, 1, MenuScene.WHITE);
    }

    /**
     * Draws a dark band across the frame.
     *
     * @param y The top of the band.
     * @param height The height of the band.
     */
    private void band(int y, int height)
    {
        final Image white = assets.getWhite();
        commands.add(white.getTexture(), 0, 0, white.getWidth(), white.getHeight())
                .position(0.0F, (float) y)
                .scale((float) ((double) Game.WIDTH / white.getWidth()), (float) ((double) height / white.getHeight()))
                .tint(BAND)
                .alpha(BAND_ALPHA)
                .layer(BAND_LAYER);
    }

    /**
     * Writes a label followed by a number into the reused buffer.
     *
     * @param label The key of the text of the label.
     * @param value The number.
     * @return The buffer.
     */
    private StringBuilder label(String label, int value)
    {
        buffer.setLength(0);
        return buffer.append(strings.get(label)).append(SPACE).append(value);
    }
}
