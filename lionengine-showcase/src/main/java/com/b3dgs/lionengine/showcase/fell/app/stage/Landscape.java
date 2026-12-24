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

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.WrapMode;
import com.b3dgs.lionengine.scenery.Background;
import com.b3dgs.lionengine.scenery.DepthFloor;
import com.b3dgs.lionengine.scenery.ParallaxLayer;
import com.b3dgs.lionengine.scenery.ThemeCycle;

/**
 * The sky and the land: the bands of the sky, the far layers of the background file, in the palette of the hour, and
 * the ground of the moor, which the projection draws under the soldiers.
 */
final class Landscape
{
    /** The far layers, in the order of {@link #LAYERS}. */
    private static final String[] NAMES =
    {
        "stars", "clouds", "mountains", "hills", "forest"
    };
    /** The layer of each. */
    private static final int[] LAYERS =
    {
        Layers.STARS, Layers.CLOUDS, Layers.MOUNTAINS, Layers.HILLS, Layers.FOREST
    };
    /** Place of the clouds in them. */
    private static final int CLOUDS = 1;
    /** Speed of the clouds without wind, in pixels per second. */
    private static final double DRIFT = 2.0;
    /** Speed the strongest wind adds, in pixels per second. */
    private static final double GALE = 26.0;
    /** Largest value of a channel. */
    private static final double CHANNEL = 255.0;
    /** Bits before the alpha of a color. */
    private static final int ALPHA_SHIFT = 24;
    /** Color that changes nothing, without its alpha. */
    private static final int WHITE = 0xFFFFFF;
    /** Group of the tint of the ground, and name of its picture. */
    private static final String GROUND = "ground";
    /** Texels of the ground in a meter along the arena. */
    private static final double DENSITY_X = 64.0;
    /** Texels of the ground in a meter of depth. */
    private static final double DENSITY_Z = 20.0;
    /** Place of the left edge of the picture of the ground, in meters. */
    private static final double LEFT = -12.0;
    /** Depth of its nearest edge, in meters. */
    private static final double NEAR = -11.5;

    /** The hours. */
    private final Hours hours;
    /** The camera. */
    private final StageCamera camera;
    /** The far layers. */
    private final ParallaxLayer[] layers = new ParallaxLayer[NAMES.length];
    /** Line of the clouds. */
    private final double cloudsY;
    /** The ground. */
    private final DepthFloor ground;
    /** The weather. */
    private final Weather weather;

    /**
     * Prepares the land.
     *
     * @param pictures The pictures.
     * @param hours The hours, whose themes name the background.
     * @param camera The camera.
     * @param weather The weather.
     */
    Landscape(Pictures pictures, Hours hours, StageCamera camera, Weather weather)
    {
        super();

        this.hours = hours;
        this.camera = camera;
        this.weather = weather;
        final Background background = hours.getCycle().getBackground();
        for (int i = 0; i < layers.length; i++)
        {
            layers[i] = background.getParallax(NAMES[i]);
            hours.color(layers[i]);
        }
        cloudsY = layers[CLOUDS].getOffsetY();
        final Image image = pictures.load(GROUND);
        ground = new DepthFloor(camera.getProjection(), image, DENSITY_X);
        ground.setDensity(DENSITY_X, DENSITY_Z);
        ground.setOrigin(LEFT, NEAR);
        ground.setWrap(WrapMode.REPEAT, WrapMode.CLAMP);
    }

    /**
     * Gives the clouds the speed of the wind, before the hours advance.
     */
    void update()
    {
        layers[CLOUDS].setDrift(DRIFT + GALE * weather.getWind(), 0.0);
    }

    /**
     * Hides a layer of the sky as the low clouds of a bad weather come before it. Once hidden it is out of the frame,
     * so that nothing is drawn for it.
     *
     * @param layer The layer.
     */
    private void veil(ParallaxLayer layer)
    {
        final int alpha = (int) Math.rint((1.0 - weather.getVeil()) * CHANNEL);
        final double home = layer == layers[CLOUDS] ? cloudsY : 0.0;
        layer.setOffset(layer.getOffsetX(), alpha > 0 ? home : -StageCamera.HEIGHT);
        layer.setTint(alpha << ALPHA_SHIFT | WHITE);
    }

    /**
     * Draws the sky, the far layers and the ground, once the colors of the hour are resolved.
     *
     * @param commands The render commands.
     * @param layer The first layer of the stage.
     */
    void render(CommandBuffer commands, int layer)
    {
        for (int i = 0; i < layers.length; i++)
        {
            layers[i].setLayer(layer + LAYERS[i]);
        }
        veil(layers[0]);
        veil(layers[CLOUDS]);
        final ThemeCycle cycle = hours.getCycle();
        cycle.render(commands, camera.getScrollX(), camera.getScrollY(), StageCamera.WIDTH, StageCamera.HEIGHT);
        ground.setLayer(layer + Layers.GROUND);
        ground.setTint(weather.getTint(GROUND));
        ground.render(commands);
    }
}
