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

import com.b3dgs.lionengine.Values;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.GameText;

/**
 * A crew at a top corner of the frame: its pennant, its name and the health of its carts together, on the left for the
 * first crew and mirrored on the right for the second. The health just lost stays a moment before it goes.
 */
final class CrewPanel
{
    /** Outer edge of the health and of the name. */
    static final int EDGE = 30;
    /** Top of the health. */
    static final int HEALTH_Y = 18;
    /** Width of a full health. */
    static final int WIDTH = 100;

    /** Top of the name. */
    private static final int NAME_Y = 5;
    /** Height of the health. */
    private static final int HEIGHT = 4;
    /** Outer edge of the pennant. */
    private static final int PENNANT_X = 4;
    /** Top of the pennant. */
    private static final int PENNANT_Y = 2;
    /** Side of an icon. */
    private static final int ICON = 24;
    /** Width of the frame. */
    private static final int FRAME = 640;
    /** Part of a full health that goes in a second. */
    private static final double LOSS = 0.4;
    /** Part of a full health the bar follows in a second. */
    private static final double EASE = 1.5;
    /** Colors of the health, by crew. */
    private static final int[] FILL =
    {
        0xFFEC623E, 0xFF7A78EC
    };
    /** Colors of the light over the health, by crew. */
    private static final int[] LIGHT =
    {
        0xFFFFA470, 0xFFCED6FF
    };
    /** Colors of the names, by crew. */
    private static final int[] NAMES =
    {
        0xFFFFC8A0, 0xFFD8DEFF
    };
    /** Color of the health just lost. */
    private static final int LOST = 0xFFFFF0D0;
    /** Color of the bottom. */
    private static final int DARK = 0xFF2E1A28;

    /** The crew. */
    private final int crew;
    /** The name. */
    private String name = "";
    /** The health, from {@code 0} to {@code 1}. */
    private double health;
    /** Part the bar shows, a moment behind the health. */
    private double level;
    /** The health drawn, the lost part going away. */
    private double shown;

    /**
     * Creates the panel.
     *
     * @param crew The crew, {@code 0} on the left or {@code 1} on the right.
     */
    CrewPanel(int crew)
    {
        super();

        this.crew = crew;
    }

    /**
     * Takes a crew at the start of a match, whole.
     *
     * @param newName The name.
     */
    void start(String newName)
    {
        name = newName;
        health = 1.0;
        level = 1.0;
        shown = 1.0;
    }

    /**
     * Sets the health.
     *
     * @param part The part left, from {@code 0} to {@code 1}.
     */
    void setHealth(double part)
    {
        health = part;
    }

    /**
     * Brings the bar to the health, then lets the health just lost go.
     *
     * @param stepSeconds The step, in seconds.
     */
    void update(double stepSeconds)
    {
        level = Values.approach(level, health, EASE * stepSeconds);
        shown = Math.max(level, Values.approach(shown, health, LOSS * stepSeconds));
    }

    /**
     * Draws the crew.
     *
     * @param commands The render commands.
     * @param text The text drawer.
     * @param pictures The pictures.
     * @param layer The layer.
     */
    void render(CommandBuffer commands, GameText text, HudPictures pictures, int layer)
    {
        final boolean right = crew > 0;
        pictures.drawIcon(commands, HudPictures.PENNANT + crew, right ? FRAME - PENNANT_X - ICON : PENNANT_X, PENNANT_Y)
                .layer(layer);
        pictures.fill(commands, mirror(EDGE - 1, WIDTH + 2), HEALTH_Y - 1.0, WIDTH + 2.0, HEIGHT + 2.0)
                .tint(DARK)
                .layer(layer);
        final int fill = (int) Math.ceil(WIDTH * level);
        final int lost = (int) Math.ceil(WIDTH * shown);
        pictures.fill(commands, mirror(EDGE, lost), HEALTH_Y, lost, HEIGHT).tint(LOST).layer(layer);
        pictures.fill(commands, mirror(EDGE, fill), HEALTH_Y, fill, HEIGHT).tint(FILL[crew]).layer(layer);
        pictures.fill(commands, mirror(EDGE, fill), HEALTH_Y, fill, 1.0).tint(LIGHT[crew]).layer(layer);
        if (right)
        {
            text.drawRight(name, (double) FRAME - EDGE, NAME_Y, 1, NAMES[crew]);
        }
        else
        {
            text.draw(name, EDGE, NAME_Y, 1, NAMES[crew]);
        }
    }

    /**
     * Returns the left edge of something put at a distance of the outer edge of the frame.
     *
     * @param x The distance, in pixels.
     * @param width Its width, in pixels.
     * @return The left edge, in pixels.
     */
    private double mirror(int x, int width)
    {
        return crew > 0 ? (double) FRAME - x - width : x;
    }
}
