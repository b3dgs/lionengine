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
package com.b3dgs.lionengine.showcase.fell.app.stage;

import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.scenery.ParallaxLayer;

/**
 * The low clouds that cover the sky under a rain, a storm or a snow, and veil the sun, the moon and the stars; and the
 * lightnings that come out of them.
 */
final class Overcast
{
    /** Shade of the clouds behind a lightning, so that it shows on them. */
    private static final int SHADE = 0x8C98B8;
    /** Color that changes nothing. */
    private static final int WHITE = 0xFFFFFF;
    /** Bits before the alpha of a color. */
    private static final int ALPHA_SHIFT = 24;
    /** Largest value of a channel. */
    private static final double CHANNEL = 255.0;
    /** Speed of the clouds without wind, in pixels per second. */
    private static final double DRIFT = 4.0;
    /** Speed the strongest wind adds, in pixels per second. */
    private static final double GALE = 34.0;
    /** Line the lightnings come from. */
    private static final double TOP = 6.0;
    /** Line of the middle of the glow of a lightning. */
    private static final double HEART = 60.0;
    /** Width of the glow of a lightning, for that of its picture. */
    private static final double GLOW_WIDTH = 2.4;
    /** Height of the glow, for that of its picture. */
    private static final double GLOW_HEIGHT = 1.1;
    /** Strength of the glow. */
    private static final double GLOW = 0.6;
    /** Color of the glow. */
    private static final int BLUE = 0xFF9CB4FF;

    /** The weather. */
    private final Weather weather;
    /** The clouds. */
    private final ParallaxLayer clouds;
    /** The lightnings. */
    private final Sprite bolt;
    /** The glow around them. */
    private final Sprite halo;

    /**
     * Loads the cover.
     *
     * @param pictures The pictures.
     * @param hours The hours, for their palette.
     * @param weather The weather.
     */
    Overcast(Pictures pictures, Hours hours, Weather weather)
    {
        super();

        this.weather = weather;
        clouds = new ParallaxLayer(pictures.load("overcast"));
        clouds.setFactor(0.0, 0.0);
        hours.color(clouds);
        bolt = new Sprite(pictures.sheet("bolt"));
        bolt.setPivot(bolt.getWidth() / 2.0, 0.0);
        halo = pictures.light("glow");
        halo.setTint(BLUE);
        halo.setScale(GLOW_WIDTH, GLOW_HEIGHT);
    }

    /**
     * Moves the clouds with the wind.
     *
     * @param step The step, in seconds.
     */
    void update(double step)
    {
        clouds.setDrift(DRIFT + GALE * weather.getWind(), 0.0);
        clouds.update(step);
    }

    /**
     * Draws the cover, and the lightning of the instant.
     *
     * @param commands The render commands.
     * @param layer The first layer of the stage.
     */
    void render(CommandBuffer commands, int layer)
    {
        final int alpha = (int) Math.rint(weather.getVeil() * CHANNEL);
        if (alpha > 0)
        {
            clouds.setLayer(layer + Layers.OVERCAST);
            clouds.setTint(alpha << ALPHA_SHIFT | (weather.getFlash() > 0.0 ? SHADE : WHITE));
            clouds.render(commands, 0.0, 0.0, StageCamera.WIDTH, StageCamera.HEIGHT);
        }
        final double flash = weather.getFlash();
        if (flash > 0.0)
        {
            final Lightning lightning = weather.getLightning();
            halo.setAlpha(GLOW * flash);
            halo.setLayer(layer + Layers.BOLT);
            halo.render(commands, lightning.getColumn(), HEART);
            commands.blend(BlendMode.ADDITIVE);
            bolt.setFrame(lightning.getShape() % bolt.getFrameCount());
            bolt.setAlpha(flash);
            bolt.setLayer(layer + Layers.BOLT);
            bolt.render(commands, Math.rint(lightning.getColumn()), TOP);
        }
    }
}
