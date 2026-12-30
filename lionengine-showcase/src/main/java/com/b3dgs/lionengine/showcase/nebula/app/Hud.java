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
import com.b3dgs.lionengine.TweenSequence;
import com.b3dgs.lionengine.TweenSequenceBuilder;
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
 * them each frame allocates nothing. On the time of the frames, the score counts up by a {@link Tween}, a message
 * falls into its place while it appears, then bounces once, and the prompt under it blinks, each by a
 * {@link TweenSequence} (ADR-0621).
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
    /** Seconds the message rests before it bounces. */
    private static final double REST_TIME = 0.6;
    /** Height the message bounces to, in pixels. */
    private static final int BOUNCE_HEIGHT = 6;
    /** Seconds the message goes up, then down, in its bounce. */
    private static final double BOUNCE_TIME = 0.15;
    /** Seconds the prompt stays shown, then stays faint. */
    private static final double BLINK_TIME = 0.5;
    /** Seconds the prompt fades. */
    private static final double FADE_TIME = 0.2;
    /** Opacity of the prompt when it is faint. */
    private static final double FAINT = 0.25;
    /** Seconds the score takes to reach its value. */
    private static final double COUNT_TIME = 0.35;
    /** Curve of the count of the score. */
    private static final Easing COUNT_EASING = Easing.QUAD_OUT;
    /** Opacity of an opaque color. */
    private static final int ALPHA = 0xFF;
    /** Bits of the opacity in a color. */
    private static final int ALPHA_SHIFT = 24;
    /** Bits of the red, the green and the blue in a color. */
    private static final int RGB = 0x00FFFFFF;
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
    /** The entrance of the message: its top, in pixels, and its opacity. */
    private final TweenSequence entrance;
    /** The track of the opacity in the entrance. */
    private final int opacity;
    /** The opacity of the prompt, which blinks. */
    private final TweenSequence blink = new TweenSequenceBuilder(1.0).hold(BLINK_TIME)
                                                                     .to(FAINT, FADE_TIME, Easing.QUAD_OUT)
                                                                     .hold(BLINK_TIME / 2.0)
                                                                     .to(1.0, FADE_TIME, Easing.QUAD_OUT)
                                                                     .loop()
                                                                     .build();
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
        final TweenSequenceBuilder steps = new TweenSequenceBuilder((double) MESSAGE_Y - FALL_HEIGHT);
        opacity = steps.track(0.0);
        entrance = steps.to(MESSAGE_Y, FALL_TIME, Easing.BACK_OUT)
                        .with(opacity, 1.0, FALL_TIME, Easing.QUAD_OUT)
                        .hold(REST_TIME)
                        .to((double) MESSAGE_Y - BOUNCE_HEIGHT, BOUNCE_TIME, Easing.QUAD_OUT)
                        .to(MESSAGE_Y, BOUNCE_TIME, Easing.QUAD_IN)
                        .build();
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
            entrance.restart();
            blink.restart();
        }
        if (stage.getScore() != target)
        {
            target = stage.getScore();
            count.restart(count.getValue(), target, COUNT_TIME, COUNT_EASING);
        }
        entrance.update(seconds);
        blink.update(seconds);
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
     * Returns the top of the message.
     *
     * @return The top, in pixels.
     */
    double getMessageTop()
    {
        return entrance.getValue();
    }

    /**
     * Returns the opacity of the message.
     *
     * @return The opacity, in {@code [0, 1]}.
     */
    double getMessageOpacity()
    {
        return entrance.getValue(opacity);
    }

    /**
     * Returns the opacity of the prompt under the message.
     *
     * @return The opacity, in {@code [0, 1]}.
     */
    double getPromptOpacity()
    {
        return blink.getValue();
    }

    /**
     * Returns where a point of the display is drawn.
     *
     * @param x The place in a language read from left to right, in pixels.
     * @return The place on the other side of the frame in a language read from right to left, else {@code x}.
     */
    private int place(int x)
    {
        return strings.getLanguage().isRightToLeft() ? Game.WIDTH - x : x;
    }

    /**
     * Draws a text of a side of the display, which starts at that side.
     *
     * @param words The text.
     * @param x The edge it starts from in a language read from left to right, in pixels.
     * @param y The top, in pixels.
     */
    private void drawSide(CharSequence words, int x, int y)
    {
        if (strings.getLanguage().isRightToLeft())
        {
            text.drawRight(words, place(x), y, 1, Palette.LILAC);
        }
        else
        {
            text.draw(words, x, y, 1, Palette.LILAC);
        }
    }

    /**
     * Draws the score, at the other side of the display than the shields.
     */
    private void renderScore()
    {
        final StringBuilder score = label(SCORE, getShownScore());
        if (strings.getLanguage().isRightToLeft())
        {
            text.draw(score, place(SCORE_X), SCORE_Y, 2, Palette.WHITE);
        }
        else
        {
            text.drawRight(score, SCORE_X, SCORE_Y, 2, Palette.WHITE);
        }
    }

    /**
     * Draws the display of a flight, its two sides exchanged in a language read from right to left (ADR-0627). The bar
     * of the progress keeps its direction, that of the flight.
     *
     * @param stage The flight.
     */
    void render(Stage stage)
    {
        for (int i = 0; i < stage.getMaxShields(); i++)
        {
            shield.setFrame(i < stage.getShields() ? Cells.SHIELD_HELD : Cells.SHIELD_LOST);
            shield.render(commands, place(SHIELD_X + i * SHIELD_GAP), SHIELD_Y);
        }
        drawSide(label(POWER, stage.getPower()), POWER_X, POWER_Y);
        renderWeapon(stage.getWeapon());
        renderScore();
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
        icon.render(commands, place(WEAPON_X), WEAPON_Y);
        drawSide(strings.get(weapon.getKey()), WEAPON_NAME_X, WEAPON_NAME_Y);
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
            final double top = Math.rint(getMessageTop());
            final int color = fade(getColor(), getMessageOpacity());
            text.drawCentered(strings.get(message), center, top, MESSAGE_SCALE, color);
            if (CROSSED.equals(message) || LOST.equals(message))
            {
                text.drawCentered(label(SCORE, stage.getScore()), center, DETAIL_Y, 2, Palette.WHITE);
            }
            if (stage.isOver())
            {
                text.drawCentered(strings.get(PROMPT), center, PROMPT_Y, 1, fade(Palette.LILAC, getPromptOpacity()));
            }
        }
    }

    /**
     * Returns a color made transparent.
     *
     * @param color The opaque color, packed {@code 0xAARRGGBB}.
     * @param alpha The opacity, in {@code [0, 1]}.
     * @return The color.
     */
    private static int fade(int color, double alpha)
    {
        return (int) Math.round(alpha * ALPHA) << ALPHA_SHIFT | color & RGB;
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
