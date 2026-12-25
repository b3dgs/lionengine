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
package com.b3dgs.lionengine.examples.tilemap;

import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * The second box of {@link RopeExample}: it catches the sloping rope, goes down it at a constant speed along the rope,
 * then falls past its end.
 */
final class RopeSlider
{
    /** Height of the box over the rope at the start, in meters. */
    private static final double OVER = 0.25;

    /**
     * Private constructor.
     */
    private RopeSlider()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Plays the box from its fall onto the rope to its fall past the end of it.
     *
     * @param map The map, its slopes set by {@link RopeLines#setSlopes(TileMap)}.
     * @param stepSeconds The step, in seconds.
     * @return What the box did.
     */
    static RopeExample.Slide play(TileMap map, double stepSeconds)
    {
        final double down = RopeExample.SLIDE_X - Math.floor(RopeExample.SLIDE_X);
        final RopeClimber box = new RopeClimber(map,
                                                RopeExample.SLIDE_X - RopeExample.HANDS_X,
                                                RopeExample.SLOPE_TOP - down + OVER);
        box.setEndMargin(RopeExample.END_MARGIN);
        RopeExample.hang(box, stepSeconds);
        final double startY = box.getTop();
        final double startGradient = box.getGradient();
        double endY = startY;
        while (box.isHanging())
        {
            endY = box.getTop();
            final double gradient = box.getGradient();
            box.move(RopeExample.SPEED / Math.sqrt(1.0 + gradient * gradient));
            box.step(stepSeconds);
        }
        return new RopeExample.Slide(startY, startGradient, endY, box.getHandsX(), box.getLines());
    }
}
