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
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.scenery.Background;
import com.b3dgs.lionengine.scenery.BackgroundLoader;
import com.b3dgs.lionengine.showcase.Draw;
import com.b3dgs.lionengine.showcase.ridge.Landscape;
import com.b3dgs.lionengine.showcase.ridge.Tuning;

/**
 * What stands behind the battle: the sky, the clouds that drift with the wind, the far and the near lines in parallax,
 * and the windmill whose sails turn with the wind.
 */
final class Scenery implements AutoCloseable
{
    /** Part of the moves of the camera the near line follows, horizontally, as in the background files. */
    private static final double NEAR_X = 0.25;
    /** Part of the moves of the camera the near line follows, vertically, as in the background files. */
    private static final double NEAR_Y = 0.1;
    /** Line under which the near line has no hole, in pixels from its top. */
    private static final int NEAR_FULL = 140;
    /** Top of the near line, in pixels, as in the background files. */
    private static final int NEAR_TOP = 200;
    /** Color of the foot of the near line, by landscape. */
    private static final int[] FOOTS =
    {
        0xFF346B5A, 0xFF5A3C7A, 0xFF10163A
    };
    /** Horizontal place of the axle of the mill, by landscape, in pixels of the frame with the camera centered. */
    private static final int[] MILL_X =
    {
        580, 92, 186
    };
    /** Foot of the mill, by landscape, in pixels from the top of the near line. */
    private static final int[] MILL_Y =
    {
        40, 71, 78
    };
    /** Light of the hour over the mill, by landscape. */
    private static final int[] MILL_TINT =
    {
        0xFFFFFFFF, 0xFFE8B898, 0xFF8C96C8
    };
    /** Height of the axle of the sails over the foot of the mill, in pixels. */
    private static final int AXLE = 31;
    /** Drift of the clouds for a level of wind, in pixels per second. */
    private static final double DRIFT = 2.4;
    /** Turn of the sails for a level of wind, in degrees per second. */
    private static final double SPIN = 24.0;
    /** Turn of the sails gained in a second when the wind changes, in degrees per second. */
    private static final double SPIN_GAIN = 90.0;

    /** The backdrop of each landscape. */
    private final Background[] backdrops = new Background[Landscape.COUNT];
    /** The mill. */
    private final Image millImage;
    /** The sails. */
    private final Image sailsImage;
    /** The white image. */
    private final Image white;
    /** Draws the mill. */
    private final Sprite mill;
    /** Draws the sails. */
    private final Sprite sails;
    /** The landscape shown. */
    private int land;
    /** Turn of the sails, in degrees per second. */
    private double sailSpin;

    /**
     * Loads the pictures.
     *
     * @param resources The resources of the game.
     * @param cache The cache of the images.
     */
    Scenery(Resources resources, ImageCache cache)
    {
        super();

        final BackgroundLoader loader = new BackgroundLoader(resources);
        for (final Landscape landscape : Landscape.values())
        {
            backdrops[landscape.ordinal()] = new Background(loader.load(Pictures.getKey("backdrops/", landscape)),
                                                            cache);
        }
        millImage = cache.load(new ResourceKey("images/mill.png"));
        sailsImage = cache.load(new ResourceKey("images/sails.png"));
        white = cache.load(Pictures.WHITE);
        mill = new Sprite(millImage);
        mill.setPivot(millImage.getWidth() / 2.0, millImage.getHeight());
        mill.setLayer(StageLayers.MILL);
        sails = new Sprite(sailsImage);
        sails.setPivot(sailsImage.getWidth() / 2.0, sailsImage.getHeight() / 2.0);
        sails.setLayer(StageLayers.MILL);
    }

    /**
     * Shows a landscape.
     *
     * @param landscape The landscape.
     */
    void start(Landscape landscape)
    {
        land = landscape.ordinal();
        mill.setTint(MILL_TINT[land]);
        sails.setTint(MILL_TINT[land]);
    }

    /**
     * Drifts the clouds and turns the sails.
     *
     * @param wind The wind, in levels, positive to the right.
     * @param stepSeconds The step, in seconds.
     */
    void update(int wind, double stepSeconds)
    {
        final double change = SPIN_GAIN * stepSeconds;
        sailSpin += Math.clamp(wind * SPIN - sailSpin, -change, change);
        // A wind to the right turns the sails clockwise
        sails.setRotation((sails.getRotation() - sailSpin * stepSeconds) % Pictures.TURN);
        final Background backdrop = backdrops[land];
        backdrop.getParallax("clouds").setDrift(sailSpin / SPIN * DRIFT, 0.0);
        backdrop.update(stepSeconds);
    }

    /**
     * Draws the sky, the clouds and the two lines.
     *
     * @param commands The render commands, on the whole frame.
     * @param lens Where the world is seen.
     */
    void renderBackdrop(CommandBuffer commands, Lens lens)
    {
        final double scrollX = getScrollX(lens);
        final double scrollY = getScrollY(lens);
        backdrops[land].render(commands, scrollX, scrollY, StageCamera.WIDTH, StageCamera.HEIGHT);
        final double foot = NEAR_TOP + NEAR_FULL + Math.floor(scrollY * NEAR_Y);
        Draw.bar(commands, white, 0.0, foot, StageCamera.WIDTH, StageCamera.HEIGHT - foot)
            .tint(FOOTS[land])
            .layer(StageLayers.NEAR);
    }

    /**
     * Draws the windmill.
     *
     * @param commands The render commands, on the whole frame.
     * @param lens Where the world is seen.
     */
    void renderMill(CommandBuffer commands, Lens lens)
    {
        final double x = Math.floor(MILL_X[land] - getScrollX(lens) * NEAR_X);
        final double y = Math.floor(NEAR_TOP + MILL_Y[land] + getScrollY(lens) * NEAR_Y);
        mill.render(commands, x, y);
        sails.render(commands, x, y - AXLE);
    }

    /**
     * Returns how far the view is from the center of the map.
     *
     * @param lens Where the world is seen.
     * @return The distance to the right, in pixels.
     */
    private static double getScrollX(Lens lens)
    {
        return (lens.getCenterX() - Tuning.WIDTH / 2.0) * Lens.PIXELS;
    }

    /**
     * Returns how high the view is over the center of the map.
     *
     * @param lens Where the world is seen.
     * @return The height, in pixels.
     */
    private static double getScrollY(Lens lens)
    {
        return (lens.getCenterY() - Tuning.HEIGHT / 2.0) * Lens.PIXELS;
    }

    /**
     * Returns the angle of the sails, for the tests.
     *
     * @return The angle, in degrees.
     */
    double getSails()
    {
        return sails.getRotation();
    }

    @Override
    public void close()
    {
        for (final Background backdrop : backdrops)
        {
            backdrop.close();
        }
        millImage.release();
        sailsImage.release();
        white.release();
    }
}
