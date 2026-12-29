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
package com.b3dgs.lionengine.showcase.nebula.app;

import java.util.Objects;

import com.b3dgs.lionengine.Easing;
import com.b3dgs.lionengine.Tween;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.Draw;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.nebula.Stage;
import com.b3dgs.lionengine.showcase.nebula.Weapon;

/**
 * The display of a flight: the shields, the power and the weapon on the left, how far the nebula is crossed in the
 * middle, the score on the right, and the messages of the phases in the middle of the screen.
 *
 * <p>
 * The bar is the white image scaled to its size and tinted; the numbers are written into a reused buffer, so drawing
 * them each frame allocates nothing. The message falls into its place and the score counts up, each by a
 * {@link Tween} on the time of the frames.
 * </p>
 */
final class Hud
{
    /** Center of the first shield, in pixels. */
    private static final int SHIELD_X = 16;
    /** Center of the shields, in pixels. */
    private static final int SHIELD_Y = 16;
    /** Distance between two shields, in pixels. */
    private static final int SHIELD_GAP = 22;
    /** Left edge and top of the power, in pixels. */
    private static final int POWER_X = 8;
    /** Top of the power, in pixels. */
    private static final int POWER_Y = 32;
    /** Center of the icon of the weapon, in pixels. */
    private static final int WEAPON_X = 20;
    /** Middle height of the icon of the weapon, in pixels. */
    private static final int WEAPON_Y = 56;
    /** Scale of the icon of the weapon. */
    private static final double WEAPON_SCALE = 0.75;
    /** Left edge of the name of the weapon, in pixels. */
    private static final int WEAPON_NAME_X = 38;
    /** Top of the name of the weapon, in pixels. */
    private static final int WEAPON_NAME_Y = 51;
    /** Width of the bar, in pixels. */
    private static final int BAR_WIDTH = 220;
    /** Height of the bar, in pixels. */
    private static final int BAR_HEIGHT = 4;
    /** Top of the bar, in pixels. */
    private static final int BAR_Y = 12;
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
    /** Height the message falls from, in pixels. */
    private static final int FALL_HEIGHT = 36;
    /** Seconds the message falls. */
    private static final double FALL_TIME = 0.45;
    /** Seconds the score takes to reach its value. */
    private static final double COUNT_TIME = 0.35;
    /** Curve of the count of the score. */
    private static final Easing COUNT_EASING = Easing.QUAD_OUT;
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
    /** Icon of a shield, held or lost. */
    private final Sprite shield;
    /** Icon of the weapon. */
    private final Sprite icon;
    /** Buffer of the labels with a number. */
    private final StringBuilder buffer = new StringBuilder(CAPACITY);
    /** Top of the message, in pixels, as it falls into its place. */
    private final Tween fall = new Tween(MESSAGE_Y, MESSAGE_Y, FALL_TIME, Easing.BACK_OUT);
    /** The score shown, counted up. */
    private final Tween count = new Tween(0.0, 0.0, COUNT_TIME, COUNT_EASING);
    /** The score the count goes to. */
    private int target;
    /** Key of the message shown, {@code null} without. */
    private String message;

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
        shield = new Sprite(assets.getEffects());
        shield.setLayer(Layers.PANEL);
        icon = new Sprite(assets.getEffects());
        icon.setLayer(Layers.PANEL);
        icon.setScale(WEAPON_SCALE, WEAPON_SCALE);
    }

    /**
     * Prepares the display of a flight that starts.
     */
    void start()
    {
        message = null;
        target = 0;
        count.restart(0.0, 0.0, COUNT_TIME, COUNT_EASING);
    }

    /**
     * Counts the score up to its value and lets the message fall, once a frame: the time of the frames, so that neither
     * slows down with the game.
     *
     * @param stage The flight.
     * @param paused {@code true} while paused.
     * @param seconds The time of the frame, in seconds.
     */
    void update(Stage stage, boolean paused, double seconds)
    {
        final String wanted = getMessage(stage, paused);
        if (!Objects.equals(wanted, message))
        {
            message = wanted;
            fall.restart((double) MESSAGE_Y - FALL_HEIGHT, MESSAGE_Y, FALL_TIME, Easing.BACK_OUT);
        }
        if (stage.getScore() != target)
        {
            target = stage.getScore();
            count.restart(count.getValue(), target, COUNT_TIME, COUNT_EASING);
        }
        fall.update(seconds);
        count.update(seconds);
    }

    /**
     * Returns the score shown, on its way to the one of the flight.
     *
     * @return The score.
     */
    int getShownScore()
    {
        return (int) Math.round(count.getValue());
    }

    /**
     * Draws the display of a flight.
     *
     * @param stage The flight.
     */
    void render(Stage stage)
    {
        for (int i = 0; i < stage.getMaxShields(); i++)
        {
            shield.setFrame(i < stage.getShields() ? Cells.SHIELD_HELD : Cells.SHIELD_LOST);
            shield.render(commands, (double) SHIELD_X + i * SHIELD_GAP, SHIELD_Y);
        }
        text.draw(label(POWER, stage.getPower()), POWER_X, POWER_Y, 1, Palette.LILAC);
        renderWeapon(stage.getWeapon());
        text.drawRight(label(SCORE, getShownScore()), SCORE_X, SCORE_Y, 2, Palette.WHITE);
        bar(BAR_WIDTH, TRACK, TRACK_ALPHA);
        bar(BAR_WIDTH * stage.getProgress(), Palette.GOLD, 1.0F);
        renderMessage(stage);
    }

    /**
     * Draws the weapon of the moth: its icon and its name.
     *
     * @param weapon The weapon.
     */
    private void renderWeapon(Weapon weapon)
    {
        icon.setFrame(Cells.getIcon(weapon));
        icon.render(commands, WEAPON_X, WEAPON_Y);
        text.draw(strings.get(weapon.getKey()), WEAPON_NAME_X, WEAPON_NAME_Y, 1, Palette.LILAC);
    }

    /**
     * Draws the message of the phase, which falls into its place.
     *
     * @param stage The flight.
     */
    private void renderMessage(Stage stage)
    {
        if (message != null)
        {
            final double center = Game.WIDTH / 2.0;
            final double top = Math.rint(fall.getValue());
            text.drawCentered(strings.get(message), center, top, MESSAGE_SCALE, getColor());
            if (CROSSED.equals(message) || LOST.equals(message))
            {
                text.drawCentered(label(SCORE, stage.getScore()), center, DETAIL_Y, 2, Palette.WHITE);
            }
            if (stage.isOver())
            {
                text.drawCentered(strings.get(PROMPT), center, PROMPT_Y, 1, Palette.LILAC);
            }
        }
    }

    /**
     * Returns the color of the message.
     *
     * @return The color.
     */
    private int getColor()
    {
        return switch (message)
        {
            case LOST -> Palette.PINK;
            case PAUSED -> Palette.WHITE;
            default -> Palette.GOLD;
        };
    }

    /**
     * Returns the key of the message to show.
     *
     * @param stage The flight.
     * @param paused {@code true} while paused.
     * @return The key, {@code null} without message.
     */
    private static String getMessage(Stage stage, boolean paused)
    {
        return switch (stage.getPhase())
        {
            case CROSSED -> CROSSED;
            case LOST -> LOST;
            case READY -> paused ? PAUSED : READY;
            default -> paused ? PAUSED : null;
        };
    }

    /**
     * Draws a part of the bar from its left edge.
     *
     * @param width The width, in pixels.
     * @param color The color, packed {@code 0xAARRGGBB}.
     * @param alpha The opacity.
     */
    private void bar(double width, int color, float alpha)
    {
        Draw.bar(commands, assets.getWhite(), (Game.WIDTH - BAR_WIDTH) / 2.0, BAR_Y, width, BAR_HEIGHT)
            .tint(color)
            .alpha(alpha)
            .layer(Layers.PANEL);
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
