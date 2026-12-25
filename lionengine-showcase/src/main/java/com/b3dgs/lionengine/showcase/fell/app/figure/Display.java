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
package com.b3dgs.lionengine.showcase.fell.app.figure;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.fell.Loadout;
import com.b3dgs.lionengine.showcase.fell.Side;

/**
 * The soldier of each army as the menu shows it: standing, in the loadout being chosen.
 */
final class Display
{
    /** Bodies, by side. */
    private final Figure[] figures = new Figure[Side.values().length];
    /** What they wear, {@code null} until they are shown. */
    private final Loadout[] loadouts = new Loadout[figures.length];
    /** Place of the soldier on the frame. */
    private final View view = new View();

    /**
     * Creates the soldiers.
     *
     * @param art The files.
     */
    Display(Art art)
    {
        for (int i = 0; i < figures.length; i++)
        {
            figures[i] = new Figure(art);
            figures[i].getSkeleton().getBase().setSpeed(0.0);
        }
    }

    /**
     * Places the soldier drawn next.
     *
     * @param x The frame column of its feet, in pixels.
     * @param y The frame line of its feet, in pixels.
     * @param scale The scale.
     */
    void place(double x, double y, double scale)
    {
        view.set(x, y, scale * View.ART, CommandBuffer.NO_TINT);
    }

    /**
     * Draws a soldier.
     *
     * @param commands The render commands.
     * @param side The army.
     * @param loadout What it carries.
     * @param seconds The time, for its breathing.
     * @param layer The layer.
     */
    void render(CommandBuffer commands, Side side, Loadout loadout, double seconds, int layer)
    {
        final Figure figure = figures[side.ordinal()];
        if (!loadout.equals(loadouts[side.ordinal()]))
        {
            loadouts[side.ordinal()] = loadout;
            figure.enter(side, loadout);
            figure.getSkeleton().getBase().play(Stance.of(loadout).getStand());
        }
        figure.getSkeleton().getBase().setTime(seconds);
        figure.pose(0.0);
        figure.renderShadow(commands, view, 1.0, layer);
        figure.render(commands, view, 1.0, 0.0, layer);
    }
}
