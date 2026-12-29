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
package com.b3dgs.lionengine.showcase.ridge.app.stage;

import com.b3dgs.lionengine.Angles;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.Draw;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.ridge.Cart;
import com.b3dgs.lionengine.showcase.ridge.Match;
import com.b3dgs.lionengine.showcase.ridge.Phase;
import com.b3dgs.lionengine.showcase.ridge.Seat;
import com.b3dgs.lionengine.showcase.ridge.Tuning;

/**
 * The marks of the carts, drawn at the size of the frame whatever the zoom: the health over each cart in the color of
 * its crew, the arrow over the one that plays and, for a person who aims, the sight before its barrel, its angle and
 * the power of the charge beside it.
 */
final class MarksView
{
    /** Cell of the arrow over the cart that plays. */
    private static final int ARROW = 14;
    /** Cell of the sight. */
    private static final int SIGHT = ARROW + 1;
    /** Center of a mark in its cell, in pixels. */
    private static final double HALF = 12.0;
    /** Width of a health, in pixels. */
    private static final int HEALTH_WIDTH = 28;
    /** Height of a health, in pixels. */
    private static final int HEALTH_HEIGHT = 3;
    /** Height of the foot of a health over the middle of its cart, in meters. */
    private static final double HEALTH_RISE = 0.85;
    /** Height of the arrow over a health, in pixels. */
    private static final double ARROW_RISE = 11.0;
    /** Pixels the arrow goes up and down. */
    private static final double BOB = 2.0;
    /** Times the arrow goes up and down in a second. */
    private static final double BOB_RATE = 1.6;
    /** Distance of the sight from the axle of the barrel, in meters. */
    private static final double REACH = 2.6;
    /** Vertical place of the angle under the middle of the cart, in pixels. */
    private static final int ANGLE_Y = 14;
    /** Half the width of a digit, in pixels. */
    private static final double HALF_DIGIT = 3.0;
    /** Base of the digits. */
    private static final int TEN = 10;
    /** Vertical place of the gauge under the middle of the cart, in pixels. */
    private static final int GAUGE_Y = 27;
    /** Cell of the frame of the gauge of the power; its fill follows it. */
    private static final int GAUGE = 2;
    /** Width of the frame of the gauge, in pixels. */
    private static final int GAUGE_WIDTH = 64;
    /** Left edge of the fill of the gauge, in pixels. */
    private static final int FILL_X = 3;
    /** Width of a full gauge, in pixels. */
    private static final int FILL_WIDTH = 58;
    /** Colors of the health, by crew. */
    private static final int[] HEALTH =
    {
        0xFFEC623E, 0xFF8E94F6
    };
    /** Color of the bottom of a health. */
    private static final int DARK = 0xFF2E1A28;
    /** Color of the angle. */
    private static final int LIGHT = 0xFFFFF0D0;

    /** The pictures. */
    private final Pictures pictures;
    /** Time of the stage, in seconds. */
    private double time;
    /** Power a finger holds, {@code 0} without. */
    private double pull;

    /**
     * Creates the marks.
     *
     * @param pictures The pictures.
     */
    MarksView(Pictures pictures)
    {
        super();

        this.pictures = pictures;
    }

    /**
     * Moves the arrow.
     *
     * @param stepSeconds The step, in seconds.
     */
    void update(double stepSeconds)
    {
        time += stepSeconds;
    }

    /**
     * Sets the power a finger holds.
     *
     * @param held The power, {@code 0} without.
     */
    void setPull(double held)
    {
        pull = held;
    }

    /**
     * Draws the health of the carts.
     *
     * @param commands The render commands, on the whole frame.
     * @param lens Where the world is seen.
     * @param match The match.
     * @param alpha The part of the step drawn, from {@code 0} to {@code 1}.
     */
    void renderHealth(CommandBuffer commands, Lens lens, Match match, double alpha)
    {
        for (int i = 0; i < Tuning.CARTS; i++)
        {
            final Cart cart = match.getCart(i);
            if (cart.isAlive())
            {
                final double x = Math.floor(lens.toFrameX(cart.getX(alpha)) - HEALTH_WIDTH / 2.0);
                final double y = getHealthY(lens, cart, alpha);
                Draw.bar(commands, pictures.getWhite(), x - 1.0, y - 1.0, HEALTH_WIDTH + 2.0, HEALTH_HEIGHT + 2.0)
                    .tint(DARK)
                    .layer(StageLayers.MARKS);
                final double width = Math.ceil((double) HEALTH_WIDTH * cart.getHealth() / Tuning.HEALTH);
                Draw.bar(commands, pictures.getWhite(), x, y, width, HEALTH_HEIGHT)
                    .tint(HEALTH[cart.getCrew()])
                    .layer(StageLayers.MARKS);
            }
        }
    }

    /**
     * Returns the top of the health of a cart.
     *
     * @param lens Where the world is seen.
     * @param cart The cart.
     * @param alpha The part of the step drawn, from {@code 0} to {@code 1}.
     * @return The top, in pixels of the frame.
     */
    private static double getHealthY(Lens lens, Cart cart, double alpha)
    {
        return Math.floor(lens.toFrameY(cart.getY(alpha) + HEALTH_RISE)) - HEALTH_HEIGHT;
    }

    /**
     * Marks the cart that plays until it shoots, and shows the aim of a person.
     *
     * @param commands The render commands, on the whole frame.
     * @param text The text drawer.
     * @param lens Where the world is seen.
     * @param match The match.
     * @param alpha The part of the step drawn, from {@code 0} to {@code 1}.
     */
    void renderPlayer(CommandBuffer commands, GameText text, Lens lens, Match match, double alpha)
    {
        final Phase phase = match.getPhase();
        final Cart cart = match.getCart(match.getPlayer());
        if ((phase == Phase.READY || phase == Phase.AIM) && cart.isAlive())
        {
            final double bob = Math.sin(2.0 * Math.PI * BOB_RATE * time) * BOB;
            drawMark(commands,
                     ARROW,
                     lens.toFrameX(cart.getX(alpha)),
                     getHealthY(lens, cart, alpha) - ARROW_RISE + bob);
            if (match.getSeat(match.getCrew()) == Seat.PLAYER)
            {
                renderAim(commands, text, lens, match, alpha);
            }
        }
    }

    /**
     * Draws the sight, the angle and the power of the charge.
     *
     * @param commands The render commands, on the whole frame.
     * @param text The text drawer.
     * @param lens Where the world is seen.
     * @param match The match.
     * @param alpha The part of the step drawn, from {@code 0} to {@code 1}.
     */
    private void renderAim(CommandBuffer commands, GameText text, Lens lens, Match match, double alpha)
    {
        final Cart cart = match.getCart(match.getPlayer());
        final double angle = cart.getAngle();
        final double x = cart.getX(alpha);
        final double y = cart.getY(alpha);
        drawMark(commands,
                 SIGHT,
                 lens.toFrameX(x + REACH * Angles.cos(angle)),
                 lens.toFrameY(y + Tuning.PIVOT + REACH * Angles.sin(angle)));
        final double centerX = Math.floor(lens.toFrameX(x));
        final double centerY = Math.floor(lens.toFrameY(y));
        final int degrees = (int) Math.round(angle);
        text.drawNumber(degrees, centerX, centerY + ANGLE_Y, 1, LIGHT);
        renderDegree(commands, degrees, centerX, centerY + ANGLE_Y);
        final double power = match.isCharging() ? match.getPower() : pull;
        if (power > 0.0)
        {
            final double left = centerX - GAUGE_WIDTH / 2.0;
            final double top = centerY + GAUGE_Y;
            final SpriteSheet gauges = pictures.getGauges();
            gauges.draw(commands, GAUGE).position((float) left, (float) top).layer(StageLayers.MARKS);
            final int width = FILL_X + (int) Math.round(FILL_WIDTH * power);
            gauges.getImage()
                  .draw(commands, gauges.getCellX(GAUGE + 1), gauges.getCellY(GAUGE + 1), width, gauges.getCellHeight())
                  .position((float) left, (float) top)
                  .layer(StageLayers.MARKS);
        }
    }

    /**
     * Draws the small ring that tells degrees, after a number.
     *
     * @param commands The render commands.
     * @param degrees The number.
     * @param x The center of the number, in pixels.
     * @param y The top of the number, in pixels.
     */
    private void renderDegree(CommandBuffer commands, int degrees, double x, double y)
    {
        double left = x + HALF_DIGIT;
        for (int rest = degrees; rest >= TEN; rest /= TEN)
        {
            left += HALF_DIGIT;
        }
        drawPoint(commands, left + 1.0, y);
        drawPoint(commands, left, y + 1.0);
        drawPoint(commands, left + 2.0, y + 1.0);
        drawPoint(commands, left + 1.0, y + 2.0);
    }

    /**
     * Draws a pixel.
     *
     * @param commands The render commands.
     * @param x The horizontal place, in pixels.
     * @param y The vertical place, in pixels.
     */
    private void drawPoint(CommandBuffer commands, double x, double y)
    {
        Draw.bar(commands, pictures.getWhite(), x, y, 1.0, 1.0).tint(LIGHT).layer(StageLayers.MARKS);
    }

    /**
     * Draws a mark.
     *
     * @param commands The render commands, on the whole frame.
     * @param cell The cell of the mark.
     * @param x The horizontal place of its center, in pixels.
     * @param y The vertical place of its center, in pixels.
     */
    private void drawMark(CommandBuffer commands, int cell, double x, double y)
    {
        pictures.getMarks()
                .draw(commands, cell)
                .position((float) (x - HALF), (float) (y - HALF))
                .layer(StageLayers.MARKS);
    }
}
