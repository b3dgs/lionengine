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

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.ridge.Crate;
import com.b3dgs.lionengine.showcase.ridge.Crop;
import com.b3dgs.lionengine.showcase.ridge.Flying;
import com.b3dgs.lionengine.showcase.ridge.Match;
import com.b3dgs.lionengine.showcase.ridge.Tuning;

/**
 * What crosses the air: the crops in flight, turned along their way or spinning, their berries, and the crates of a
 * supply under their parachute.
 */
final class FlightView
{
    /** Frame of a berry, after those of the crops. */
    private static final int BERRY = Crop.COUNT;
    /** Turn of a crop that spins, in degrees for a meter. */
    private static final double SPIN = 75.0;
    /** Horizontal place of the cords of a parachute, in pixels of its picture. */
    private static final int CORD_X = 12;
    /** Vertical place of the cords of a parachute, in pixels of its picture. */
    private static final int CORD_Y = 17;
    /** Cell of the mark over a cart, turned up to show a crop over the frame. */
    private static final int MARK = 14;
    /** Center of a mark in its cell, in pixels. */
    private static final float HALF = 12.0F;
    /** Vertical place of the mark of a crop over the frame, in pixels: under the display. */
    private static final double MARK_Y = 52.0;
    /** Angle that turns a mark up, in degrees. */
    private static final float UP = 180.0F;

    /** The pictures. */
    private final Pictures pictures;

    /**
     * Creates the view.
     *
     * @param pictures The pictures.
     */
    FlightView(Pictures pictures)
    {
        super();

        this.pictures = pictures;
    }

    /**
     * Draws the crops in flight.
     *
     * @param commands The render commands, in the viewport of the world.
     * @param lens Where the world is seen.
     * @param match The match.
     * @param alpha The part of the step drawn, from {@code 0} to {@code 1}.
     */
    void renderShots(CommandBuffer commands, Lens lens, Match match, double alpha)
    {
        final Sprite shot = pictures.getShot();
        for (int i = 0; i < match.getFlyingCount(); i++)
        {
            final Flying flying = match.getFlying(i);
            final double x = flying.getX(alpha);
            shot.setFrame(flying.isBerry() ? BERRY : flying.getCrop().ordinal());
            shot.setRotation(isStraight(flying.getCrop()) ? flying.getAngle() : -x * SPIN);
            shot.render(commands, lens.toMapX(x), lens.toMapY(flying.getY(alpha)));
        }
    }

    /**
     * Tells whether a crop flies along its way, as the rules turn it, rather than spinning.
     *
     * @param crop The crop.
     * @return {@code true} for a carrot, along its flight, and for a chestnut, which rolls.
     */
    private static boolean isStraight(Crop crop)
    {
        return crop == Crop.CARROT || crop == Crop.CHESTNUT;
    }

    /**
     * Draws the crates, under their parachute while they fall.
     *
     * @param commands The render commands, in the viewport of the world.
     * @param lens Where the world is seen.
     * @param match The match.
     * @param alpha The part of the step drawn, from {@code 0} to {@code 1}.
     */
    void renderCrates(CommandBuffer commands, Lens lens, Match match, double alpha)
    {
        final Image wood = pictures.getCrate();
        final double lift = (Tuning.CRATE_SIDE - wood.getHeight() / Lens.PIXELS) / 2.0;
        for (int i = 0; i < match.getCrateCount(); i++)
        {
            final Crate crate = match.getCrate(i);
            final double x = lens.toMapX(crate.getX(alpha));
            final double y = lens.toMapY(crate.getY(alpha) - lift);
            final double half = wood.getHeight() / 2.0;
            wood.draw(commands)
                .position((float) x, (float) y)
                .pivot((float) (wood.getWidth() / 2.0), (float) half)
                .rotation((float) crate.getAngle())
                .layer(StageLayers.CRATES);
            if (crate.isFalling())
            {
                pictures.getParachute()
                        .draw(commands)
                        .position((float) (x - CORD_X), (float) (y - half - CORD_Y))
                        .layer(StageLayers.CRATES);
            }
        }
    }

    /**
     * Marks the crops that fly over the top of the frame.
     *
     * @param commands The render commands, on the whole frame.
     * @param lens Where the world is seen.
     * @param match The match.
     * @param alpha The part of the step drawn, from {@code 0} to {@code 1}.
     */
    void renderMarks(CommandBuffer commands, Lens lens, Match match, double alpha)
    {
        for (int i = 0; i < match.getFlyingCount(); i++)
        {
            final Flying flying = match.getFlying(i);
            if (lens.toFrameY(flying.getY(alpha)) < 0.0)
            {
                final double x = Math.clamp(lens.toFrameX(flying.getX(alpha)), HALF, StageCamera.WIDTH - (double) HALF);
                pictures.getMarks()
                        .draw(commands, MARK)
                        .pivot(HALF, HALF)
                        .rotation(UP)
                        .position((float) x, (float) MARK_Y)
                        .layer(StageLayers.MARKS);
            }
        }
    }
}
