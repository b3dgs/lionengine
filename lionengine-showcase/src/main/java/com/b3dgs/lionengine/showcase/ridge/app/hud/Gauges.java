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
package com.b3dgs.lionengine.showcase.ridge.app.hud;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.GameText;

/**
 * The power of the charge and the fuel of the cart that plays, at the bottom left of the frame.
 */
final class Gauges
{
    /** Left edge of the power. */
    private static final int POWER_X = 4;
    /** Top of the power. */
    private static final int POWER_Y = 332;
    /** Left edge of the label. */
    private static final int LABEL_X = 6;
    /** Top of the label. */
    private static final int LABEL_Y = 321;
    /** Space between the label and the center of its number. */
    private static final int SPACE = 14;
    /** Left edge of the wheel, for the fuel. */
    private static final int WHEEL_X = 0;
    /** Top of the wheel, for the fuel. */
    private static final int WHEEL_Y = 340;
    /** Left edge of the fuel. */
    private static final int FUEL_X = 22;
    /** Top of the fuel. */
    private static final int FUEL_Y = 346;
    /** First column of the fill of a gauge. */
    private static final int FROM = 3;
    /** Width of the fill of a full gauge. */
    private static final int WIDTH = 58;
    /** Number of a full power. */
    private static final double FULL = 100.0;
    /** Pixels the gauges are raised by over the buttons of a touch screen. */
    private static final int LIFT = 56;
    /** Color of the label. */
    private static final int LIGHT = 0xFFFFF6E0;

    /** The label of the power. */
    private String label = "";
    /** The power, from {@code 0} to {@code 1}. */
    private double power;
    /** The fuel, from {@code 0} to {@code 1}. */
    private double fuel;
    /** {@code true} while a person plays. */
    private boolean active;
    /** Pixels the gauges are raised by. */
    private int lift;

    /**
     * Creates the gauges.
     */
    Gauges()
    {
        super();
    }

    /**
     * Sets the label of the power.
     *
     * @param text The label.
     */
    void setLabel(String text)
    {
        label = text;
    }

    /**
     * Sets the power of the charge.
     *
     * @param part The power, from {@code 0} to {@code 1}.
     */
    void setPower(double part)
    {
        power = part;
    }

    /**
     * Sets the fuel.
     *
     * @param part The fuel, from {@code 0} to {@code 1}.
     */
    void setFuel(double part)
    {
        fuel = part;
    }

    /**
     * Shows the gauges or not.
     *
     * @param playing {@code true} while a person plays.
     */
    void setActive(boolean playing)
    {
        active = playing;
    }

    /**
     * Raises the gauges over the buttons of a touch screen.
     *
     * @param raised {@code true} to raise them.
     */
    void setRaised(boolean raised)
    {
        lift = raised ? LIFT : 0;
    }

    /**
     * Draws the gauges, while a person plays.
     *
     * @param commands The render commands.
     * @param text The text drawer.
     * @param pictures The pictures.
     * @param layer The layer.
     */
    void render(CommandBuffer commands, GameText text, HudPictures pictures, int layer)
    {
        if (active)
        {
            text.draw(label, LABEL_X, (double) LABEL_Y - lift, 1, LIGHT);
            text.drawNumber((int) Math.round(power * FULL),
                            (double) LABEL_X + text.width(label, 1) + SPACE,
                            (double) LABEL_Y - lift,
                            1,
                            LIGHT);
            renderGauge(commands, pictures, HudPictures.GAUGE_POWER, POWER_X, POWER_Y - lift, power, layer);
            pictures.drawIcon(commands, HudPictures.WHEEL, WHEEL_X, WHEEL_Y - lift).layer(layer);
            renderGauge(commands, pictures, HudPictures.GAUGE_FUEL, FUEL_X, FUEL_Y - lift, fuel, layer);
        }
    }

    /**
     * Draws a gauge.
     *
     * @param commands The render commands.
     * @param pictures The pictures.
     * @param gauge The gauge.
     * @param x The left edge, in pixels.
     * @param y The top, in pixels.
     * @param part The part filled, from {@code 0} to {@code 1}.
     * @param layer The layer.
     */
    private static void renderGauge(CommandBuffer commands, HudPictures pictures, int gauge, int x, int y, double part,
                                    int layer)
    {
        pictures.drawGauge(commands, gauge, x, y, layer);
        pictures.drawFill(commands, gauge, x, y, FROM, (int) Math.ceil(WIDTH * part), layer);
    }
}
