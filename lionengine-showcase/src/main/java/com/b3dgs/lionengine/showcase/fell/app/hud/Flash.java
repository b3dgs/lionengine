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
package com.b3dgs.lionengine.showcase.fell.app.hud;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.fell.Side;

/**
 * The flash of a special attack: a veil of light over the whole frame, under the display, at its strongest in the first
 * frame and gone a few frames later (ADR-0516).
 *
 * <p>
 * Its time is the real one, which a slow motion does not stretch. It is a pale tint of the color of the army that
 * strikes, and never covers more than {@link #ALPHA} of the picture: the soldiers stay seen through it.
 * </p>
 */
final class Flash
{
    /** Highest opacity of the veil. */
    static final double ALPHA = 0.5;
    /** Time the veil takes to go away, in seconds: ten frames of a screen of 60 images a second. */
    static final double TIME = 0.16;
    /** Colors of the veil, by side. */
    private static final int[] VEILS =
    {
        0xFFFFE6DC, 0xFFDEECFF
    };

    /** Side whose color it has. */
    private Side side = Side.LEFT;
    /** Strength. */
    private double strength;
    /** Real time left, {@code 0} without a flash. */
    private double left;

    /**
     * Creates the flash, not seen.
     */
    Flash()
    {
        super();
    }

    /**
     * Returns the color of the veil of an army.
     *
     * @param army The side.
     * @return The color.
     */
    static int getColor(Side army)
    {
        return VEILS[army.ordinal()];
    }

    /**
     * Forgets the flash.
     */
    void clear()
    {
        left = 0.0;
    }

    /**
     * Flashes, unless a stronger flash is still seen.
     *
     * @param army The side that strikes.
     * @param force The strength, brought into {@code [0, 1]}.
     */
    void start(Side army, double force)
    {
        final double wanted = Math.clamp(force, 0.0, 1.0);
        if (wanted > getAlpha() / ALPHA)
        {
            side = army;
            strength = wanted;
            left = TIME;
        }
    }

    /**
     * Returns the opacity of the veil now: it falls fast, then slowly.
     *
     * @return The opacity, {@code 0} without a flash.
     */
    private double getAlpha()
    {
        final double part = left / TIME;
        return ALPHA * strength * part * part;
    }

    /**
     * Draws the veil, if there is one, then lets the time of the frame pass.
     *
     * @param commands The render commands.
     * @param art The pictures.
     * @param seconds The real time of the frame, in seconds.
     * @param layer The layer.
     */
    void render(CommandBuffer commands, HudArt art, double seconds, int layer)
    {
        final double alpha = getAlpha();
        if (alpha > 0.0)
        {
            art.drawPlain(commands, 0, 0, Hud.WIDTH, Hud.HEIGHT)
                .tint(getColor(side))
                .alpha((float) alpha)
                .layer(layer);
            left = Math.max(0.0, left - seconds);
        }
    }
}
