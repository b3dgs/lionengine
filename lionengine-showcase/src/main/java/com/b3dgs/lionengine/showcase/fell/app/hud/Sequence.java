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
import com.b3dgs.lionengine.showcase.fell.Combo;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.showcase.fell.Technique;
import com.b3dgs.lionengine.showcase.fell.Tuning;
import com.b3dgs.lionengine.showcase.fell.Zone;

/**
 * The sequence of blows a soldier landed, under its endurance: an arrow for each zone struck, up, to the front or down,
 * and, once two of them lead to a special attack, the arrow of the zone to strike, lit and beating, over a bar that
 * empties with the time left to strike it (ADR-0516).
 */
final class Sequence
{
    /** Distance of the first arrow from the outer edge of the frame, in pixels. */
    static final int X = 80;
    /** Top of the arrows, in pixels. */
    static final int Y = Panel.FRAME_Y + 38;
    /** Width of the bar of a whole time, in pixels. */
    static final int BAR_WIDTH = 44;
    /** Color of the bar. */
    static final int BAR = 0xFFFFD84A;
    /** Color of the beat of the arrow to strike. */
    static final int BEAT = 0xFFFFFFFF;

    /** Distance between two arrows. */
    private static final int STRIDE = 17;
    /** Distance of the bar from the outer edge of the frame. */
    private static final int BAR_X = X + Combo.LENGTH * STRIDE + 2;
    /** Top of the bar. */
    private static final int BAR_Y = Y + 6;
    /** Height of the bar. */
    private static final int BAR_HEIGHT = 4;
    /** Size of an arrow. */
    private static final int SIZE = 16;
    /** Edge of an arrow left out of its beat. */
    private static final int EDGE = 2;
    /** Beats in a second. */
    private static final double BEAT_RATE = 6.0;
    /** Highest opacity of the beat. */
    private static final double BEAT_ALPHA = 0.5;
    /** Layer of the arrows, from the first one. */
    private static final int ARROW_LAYER = 2;

    /** Side. */
    private final Side side;
    /** Pictures. */
    private final HudArt art;
    /** Real time, for the beat. */
    private double time;

    /**
     * Creates the display of a sequence.
     *
     * @param side The side.
     * @param art The pictures.
     */
    Sequence(Side side, HudArt art)
    {
        this.side = side;
        this.art = art;
    }

    /**
     * Draws the sequence, if there is one.
     *
     * @param commands The render commands.
     * @param technique What the soldier makes of its attacks.
     * @param seconds The real time since the frame before, in seconds.
     * @param layer The first layer.
     */
    void render(CommandBuffer commands, Technique technique, double seconds, int layer)
    {
        time += seconds;
        for (int i = 0; i < technique.getLanded(); i++)
        {
            renderArrow(commands, HudArt.ARROW, technique.getLandedZone(i), i, layer + ARROW_LAYER);
        }
        final Combo ready = technique.getReady();
        if (ready != null)
        {
            final int last = Combo.LENGTH - 1;
            renderArrow(commands, HudArt.ARROW_NEXT, ready.getZone(last), last, layer + ARROW_LAYER);
            if (technique.getSpecial() == null)
            {
                renderBeat(commands, X + last * STRIDE, layer + ARROW_LAYER + 1);
            }
            renderBar(commands, technique.getTimeLeft() / Tuning.COMBO_WINDOW, layer);
        }
    }

    /**
     * Draws an arrow.
     *
     * @param commands The render commands.
     * @param first The first mark of its kind.
     * @param zone The zone it tells.
     * @param rank Its rank.
     * @param layer The layer.
     */
    private void renderArrow(CommandBuffer commands, int first, Zone zone, int rank, int layer)
    {
        final int x = X + rank * STRIDE;
        final int edge = side == Side.LEFT ? x : Hud.WIDTH - x;
        art.drawMirrored(commands, side, first + zone.ordinal(), edge, Y, layer);
    }

    /**
     * Lightens the arrow of the zone to strike, once in each beat.
     *
     * @param commands The render commands.
     * @param x The outer edge of the arrow.
     * @param layer The layer.
     */
    private void renderBeat(CommandBuffer commands, int x, int layer)
    {
        final double phase = time * BEAT_RATE % 1.0;
        final int size = SIZE - 2 * EDGE;
        art.drawPlain(commands, Hud.mirror(side, x + EDGE, size), Y + EDGE, size, size)
            .tint(BEAT)
            .alpha((float) (BEAT_ALPHA * (1.0 - phase)))
            .layer(layer);
    }

    /**
     * Draws the time left.
     *
     * @param commands The render commands.
     * @param part The part left, in {@code [0, 1]}.
     * @param layer The first layer.
     */
    private void renderBar(CommandBuffer commands, double part, int layer)
    {
        art.drawPlain(commands,
                      Hud.mirror(side, BAR_X - 1, BAR_WIDTH + 2),
                      BAR_Y - 1,
                      BAR_WIDTH + 2,
                      BAR_HEIGHT + 2)
            .tint(Panel.TRACK)
            .layer(layer);
        final int width = Math.max(1, (int) Math.ceil(part * BAR_WIDTH));
        art.drawPlain(commands, Hud.mirror(side, BAR_X, width), BAR_Y, width, BAR_HEIGHT).tint(BAR).layer(layer + 1);
    }
}
