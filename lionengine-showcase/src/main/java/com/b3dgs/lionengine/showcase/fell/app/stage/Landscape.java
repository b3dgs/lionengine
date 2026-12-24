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
    /** The ground. */
    private final DepthFloor ground;

    /**
     * Prepares the land.
     *
     * @param pictures The pictures.
     * @param hours The hours, whose themes name the background.
     * @param camera The camera.
     */
    Landscape(Pictures pictures, Hours hours, StageCamera camera)
    {
        super();

        this.hours = hours;
        this.camera = camera;
        final Background background = hours.getCycle().getBackground();
        for (int i = 0; i < layers.length; i++)
        {
            layers[i] = background.getParallax(NAMES[i]);
            layers[i].setRaster(hours.bake(layers[i].getImage()), hours.getColors());
        }
        final Image image = pictures.load(GROUND);
        ground = new DepthFloor(camera.getProjection(), image, DENSITY_X);
        ground.setDensity(DENSITY_X, DENSITY_Z);
        ground.setOrigin(LEFT, NEAR);
        ground.setWrap(WrapMode.REPEAT, WrapMode.CLAMP);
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
        final ThemeCycle cycle = hours.getCycle();
        cycle.render(commands, camera.getScrollX(), camera.getScrollY(), StageCamera.WIDTH, StageCamera.HEIGHT);
        ground.setLayer(layer + Layers.GROUND);
        ground.setTint(cycle.getTintColor(GROUND));
        ground.render(commands);
    }
}
