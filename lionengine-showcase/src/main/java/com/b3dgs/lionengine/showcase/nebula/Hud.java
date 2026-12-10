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
package com.b3dgs.lionengine.showcase.nebula;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.GameText;

/**
 * The display of a flight: the shields, the power and the weapon on the left, how far the nebula is crossed in the
 * middle, the score on the right, and the messages of the phases in the middle of the screen.
 *
 * <p>
 * The bar is the white image scaled to its size and tinted; the numbers are written into a reused buffer, so drawing
 * them each frame allocates nothing.
 * </p>
 */
final class Hud
{
    /** Layer of the icons and of the bar, under the text. */
    private static final int LAYER = 10;
    /** Cell of a shield held. */
    private static final int HELD = 13;
    /** Cell of a shield lost. */
    private static final int GONE = 14;
    /** Center of the first shield, in pixels. */
    private static final int SHIELD_X = 16;
    /** Center of the shields, in pixels. */
    private static final float SHIELD_Y = 16.0F;
    /** Distance between two shields, in pixels. */
    private static final int SHIELD_GAP = 22;
    /** Left edge and top of the power, in pixels. */
    private static final int POWER_X = 8;
    /** Top of the power, in pixels. */
    private static final int POWER_Y = 32;
    /** Center of the icon of the weapon, in pixels. */
    private static final float WEAPON_X = 20.0F;
    /** Middle height of the icon of the weapon, in pixels. */
    private static final float WEAPON_Y = 56.0F;
    /** Scale of the icon of the weapon. */
    private static final float WEAPON_SCALE = 0.75F;
    /** Left edge of the name of the weapon, in pixels. */
    private static final int WEAPON_NAME_X = 38;
    /** Top of the name of the weapon, in pixels. */
    private static final int WEAPON_NAME_Y = 51;
    /** Width of the bar, in pixels. */
    private static final int BAR_WIDTH = 220;
    /** Height of the bar, in pixels. */
    private static final int BAR_HEIGHT = 4;
    /** Top of the bar, in pixels. */
    private static final float BAR_Y = 12.0F;
    /** Color of the track of the bar. */
    private static final int TRACK = 0xFF5A4A8C;
    /** Opacity of the track of the bar. */
    private static final float TRACK_ALPHA = 0.7F;
    /** Right edge of the score, in pixels. */
    private static final int SCORE_X = 632;
    /** Top of the score, in pixels. */
    private static final int SCORE_Y = 6;
    /** Top of the message, in pixels. */
    private static final int MESSAGE_Y = 140;
    /** Top of the line under the message, in pixels. */
    private static final int DETAIL_Y = 184;
    /** Top of the prompt, in pixels. */
    private static final int PROMPT_Y = 214;
    /** Scale of the message. */
    private static final int MESSAGE_SCALE = 4;
    /** Key of the label of the power. */
    private static final String POWER = "hud.power";
    /** Key of the label of the score. */
    private static final String SCORE = "hud.score";
    /** Key of the message of the pause before a flight. */
    private static final String READY = "hud.ready";
    /** Key of the message of a pause. */
    private static final String PAUSED = "hud.paused";
    /** Key of the message of the nebula crossed. */
    private static final String CROSSED = "hud.crossed";
    /** Key of the message of the flight lost. */
    private static final String LOST = "hud.lost";
    /** Key of the prompt once a flight is over. */
    private static final String PROMPT = "hud.prompt";
    /** Separator of a label and its number. */
    private static final char SPACE = ' ';
    /** Capacity of the buffer of the numbers. */
    private static final int CAPACITY = 24;

    /** Images. */
    private final Assets assets;
    /** Render commands of the frame. */
    private final CommandBuffer commands;
    /** Text drawer. */
    private final GameText text;
    /** Texts of the game, in the language of the player. */
    private final GameStrings strings;
    /** Buffer of the labels with a number. */
    private final StringBuilder buffer = new StringBuilder(CAPACITY);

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
    }

    /**
     * Draws the display of a flight.
     *
     * @param stage The flight.
     * @param paused {@code true} while paused.
     */
    void render(Stage stage, boolean paused)
    {
        final SpriteSheet sheet = assets.getEffects();
        final float half = (float) (sheet.getCellWidth() / 2.0);
        for (int i = 0; i < stage.getMaxShields(); i++)
        {
            final int cell = i < stage.getShields() ? HELD : GONE;
            final int x = SHIELD_X + i * SHIELD_GAP;
            commands.add(sheet.getImage().getTexture(),
                         sheet.getCellX(cell),
                         sheet.getCellY(cell),
                         sheet.getCellWidth(),
                         sheet.getCellHeight())
                    .position((float) x, SHIELD_Y)
                    .pivot(half, half)
                    .layer(LAYER);
        }
        text.draw(label(POWER, stage.getPower()), POWER_X, POWER_Y, 1, MenuScene.LILAC);
        renderWeapon(stage.getWeapon());
        text.drawRight(label(SCORE, stage.getScore()), SCORE_X, SCORE_Y, 2, MenuScene.WHITE);
        final float left = (float) ((Game.WIDTH - BAR_WIDTH) / 2.0);
        bar(left, BAR_WIDTH, TRACK, TRACK_ALPHA);
        bar(left, BAR_WIDTH * stage.getProgress(), MenuScene.GOLD, 1.0F);
        renderMessage(stage, paused);
    }

    /**
     * Draws the weapon of the moth: its icon and its name.
     *
     * @param weapon The weapon.
     */
    private void renderWeapon(Weapon weapon)
    {
        final SpriteSheet sheet = assets.getEffects();
        final int cell = weapon.getIconCell();
        commands.add(sheet.getImage().getTexture(),
                     sheet.getCellX(cell),
                     sheet.getCellY(cell),
                     sheet.getCellWidth(),
                     sheet.getCellHeight())
                .position(WEAPON_X, WEAPON_Y)
                .pivot((float) (sheet.getCellWidth() / 2.0), (float) (sheet.getCellHeight() / 2.0))
                .scale(WEAPON_SCALE, WEAPON_SCALE)
                .layer(LAYER);
        text.draw(strings.get(weapon.getKey()), WEAPON_NAME_X, WEAPON_NAME_Y, 1, MenuScene.LILAC);
    }

    /**
     * Draws the message of the phase.
     *
     * @param stage The flight.
     * @param paused {@code true} while paused.
     */
    private void renderMessage(Stage stage, boolean paused)
    {
        final double center = Game.WIDTH / 2.0;
        final Phase phase = stage.getPhase();
        if (phase == Phase.CROSSED || phase == Phase.LOST)
        {
            final boolean crossed = phase == Phase.CROSSED;
            text.drawCentered(strings.get(crossed ? CROSSED : LOST), center, MESSAGE_Y, MESSAGE_SCALE,
                              crossed ? MenuScene.GOLD : MenuScene.PINK);
            text.drawCentered(label(SCORE, stage.getScore()), center, DETAIL_Y, 2, MenuScene.WHITE);
            if (stage.isOver())
            {
                text.drawCentered(strings.get(PROMPT), center, PROMPT_Y, 1, MenuScene.LILAC);
            }
        }
        else if (paused)
        {
            text.drawCentered(strings.get(PAUSED), center, MESSAGE_Y, MESSAGE_SCALE, MenuScene.WHITE);
        }
        else if (phase == Phase.READY)
        {
            text.drawCentered(strings.get(READY), center, MESSAGE_Y, MESSAGE_SCALE, MenuScene.GOLD);
        }
    }

    /**
     * Draws a part of the bar from its left edge.
     *
     * @param left The left edge, in pixels.
     * @param width The width, in pixels.
     * @param color The color, packed {@code 0xAARRGGBB}.
     * @param alpha The opacity.
     */
    private void bar(float left, double width, int color, float alpha)
    {
        final Image white = assets.getWhite();
        commands.add(white.getTexture(), 0, 0, white.getWidth(), white.getHeight())
                .position(left, BAR_Y)
                .scale((float) (width / white.getWidth()), (float) ((double) BAR_HEIGHT / white.getHeight()))
                .tint(color)
                .alpha(alpha)
                .layer(LAYER);
    }

    /**
     * Writes a label, in the language of the player, and a number into the buffer.
     *
     * @param key The key of the text of the label.
     * @param value The number.
     * @return The buffer, valid until the next call.
     */
    private StringBuilder label(String key, int value)
    {
        buffer.setLength(0);
        return buffer.append(strings.get(key)).append(SPACE).append(value);
    }
}
