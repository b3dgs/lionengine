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
import com.b3dgs.lionengine.showcase.fell.Soldier;
import com.b3dgs.lionengine.showcase.fell.Tuning;

/**
 * The counterattack on the bar of the endurance: a glint while the moment to strike back is open, fading with it, and a
 * pulse when the blow lands, over the endurance it gives back (ADR-0516).
 */
final class Riposte
{
    /** Time of the pulse, in seconds. */
    static final double PULSE_TIME = 0.45;
    /** Color of the glint. */
    static final int GLINT = 0xFFC8F6FF;
    /** Color of the endurance given back. */
    static final int GAIN = 0xFFFDFFF0;

    /** Opacity of the glint at its start. */
    private static final double GLINT_ALPHA = 0.95;
    /** Part of that opacity laid on the whole bar. */
    private static final double WASH = 0.4;
    /** Width of the streak that runs along the bar. */
    private static final int STREAK = 14;
    /** Opacity of the pulse on the whole bar at its start. */
    private static final double PULSE_ALPHA = 0.45;

    /** Side. */
    private final Side side;
    /** Pictures. */
    private final HudArt art;
    /** Time left to the pulse. */
    private double pulse;

    /**
     * Creates the display of the counterattack.
     *
     * @param side The side.
     * @param art The pictures.
     */
    Riposte(Side side, HudArt art)
    {
        this.side = side;
        this.art = art;
    }

    /**
     * Forgets the last counterattack.
     */
    void clear()
    {
        pulse = 0.0;
    }

    /**
     * Pulses: a counterattack gave endurance back.
     */
    void land()
    {
        pulse = PULSE_TIME;
    }

    /**
     * Advances the pulse.
     *
     * @param step The step, in seconds.
     */
    void update(double step)
    {
        pulse = Math.max(0.0, pulse - step);
    }

    /**
     * Draws the glint and the pulse, if any.
     *
     * @param commands The render commands.
     * @param soldier The soldier.
     * @param layer The layer.
     */
    void render(CommandBuffer commands, Soldier soldier, int layer)
    {
        if (soldier.getTechnique().isCounterReady())
        {
            renderGlint(commands, soldier.getTechnique().getCounterShare(), layer);
        }
        if (pulse > 0.0)
        {
            final double left = pulse / PULSE_TIME;
            fill(commands, 0, Panel.ENDURANCE_WIDTH, GAIN, PULSE_ALPHA * left, layer);
            final double endurance = soldier.getEndurance();
            final int from = getWidth(Math.max(0.0, endurance - Tuning.COUNTER_GAIN));
            fill(commands, from, getWidth(endurance) - from, GAIN, left, layer);
        }
    }

    /**
     * Draws the glint: a wash and two edges of light over the bar, and a streak that runs from the arms to the clock.
     *
     * @param commands The render commands.
     * @param share The part of the moment left.
     * @param layer The layer.
     */
    private void renderGlint(CommandBuffer commands, double share, int layer)
    {
        final double alpha = GLINT_ALPHA * share;
        fill(commands, 0, Panel.ENDURANCE_WIDTH, GLINT, alpha * WASH, layer);
        final int streak = (int) Math.round((1.0 - share) * (Panel.ENDURANCE_WIDTH - STREAK));
        fill(commands, streak, STREAK, GLINT, alpha, layer);
        renderEdge(commands, Panel.ENDURANCE_Y - 1, alpha, layer);
        renderEdge(commands, Panel.ENDURANCE_Y + HudArt.ENDURANCE_HEIGHT, alpha, layer);
    }

    /**
     * Draws an edge of light along the bar.
     *
     * @param commands The render commands.
     * @param y The row.
     * @param alpha The opacity.
     * @param layer The layer.
     */
    private void renderEdge(CommandBuffer commands, int y, double alpha, int layer)
    {
        art.drawPlain(commands,
                      Hud.mirror(side, Panel.ENDURANCE_X, Panel.ENDURANCE_WIDTH),
                      y,
                      Panel.ENDURANCE_WIDTH,
                      1)
            .tint(GLINT)
            .alpha((float) alpha)
            .layer(layer);
    }

    /**
     * Fills a part of the bar.
     *
     * @param commands The render commands.
     * @param from Its start, from the outer end of the bar.
     * @param width Its width.
     * @param color Its color.
     * @param alpha Its opacity.
     * @param layer The layer.
     */
    private void fill(CommandBuffer commands, int from, int width, int color, double alpha, int layer)
    {
        if (width > 0)
        {
            art.drawPlain(commands,
                          Hud.mirror(side, Panel.ENDURANCE_X + from, width),
                          Panel.ENDURANCE_Y,
                          width,
                          HudArt.ENDURANCE_HEIGHT)
                .tint(color)
                .alpha((float) alpha)
                .layer(layer);
        }
    }

    /**
     * Returns the width of an endurance on the bar.
     *
     * @param endurance The endurance.
     * @return The width, in pixels.
     */
    private static int getWidth(double endurance)
    {
        return (int) Math.ceil(endurance / Tuning.ENDURANCE * Panel.ENDURANCE_WIDTH);
    }
}
