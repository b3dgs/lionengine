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

import java.util.Objects;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.WrapMode;
import com.b3dgs.lionengine.scenery.Background;
import com.b3dgs.lionengine.scenery.DepthFloor;
import com.b3dgs.lionengine.scenery.ParallaxLayer;
import com.b3dgs.lionengine.scenery.ThemeCycle;

/**
 * The sky and the land: the bands of the sky, the far layers of the background file, in the palette of the hour, and
 * the ground of the moor, which the projection draws under the soldiers; with the fog, or the haze of a dust, over
 * them.
 */
final class Landscape
{
    /** The render layer of each far layer, from the stars to the forest. */
    private static final int[] LAYERS =
    {
        Layers.STARS, Layers.CLOUDS, Layers.MOUNTAINS, Layers.HILLS, Layers.FOREST
    };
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
    /** Lines of the frame the sky and the far layers are drawn in: the ground covers the others. */
    private static final int SKY = 232;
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
    /** The stars. */
    private final ParallaxLayer stars;
    /** The clouds. */
    private final ParallaxLayer clouds;
    /** The far layers, in the order of {@link #LAYERS}. */
    private final ParallaxLayer[] far;
    /** Line of the clouds. */
    private final double cloudsY;
    /** The ground. */
    private final DepthFloor floor;
    /** The weather. */
    private final Weather weather;
    /** The fog and the haze of a dust. */
    private final Haze haze;
    /** The battle far away. */
    private final Battle battle;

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
        // The four themes name one background: without it there is no land to draw.
        final Background background = Objects.requireNonNull(hours.getCycle().getBackground(), "Background");
        stars = background.getParallax("stars");
        clouds = background.getParallax("clouds");
        far = new ParallaxLayer[]
        {
            stars, clouds, background.getParallax("mountains"), background.getParallax("hills"),
            background.getParallax("forest")
        };
        for (final ParallaxLayer layer : far)
        {
            hours.color(layer);
        }
        cloudsY = clouds.getOffsetY();
        final Image image = pictures.load(GROUND);
        floor = new DepthFloor(camera.getProjection(), image, DENSITY_X);
        floor.setDensity(DENSITY_X, DENSITY_Z);
        floor.setOrigin(LEFT, NEAR);
        floor.setWrap(WrapMode.REPEAT, WrapMode.CLAMP);
        battle = new Battle(pictures, new Battlefield(camera.getProjection()));
        haze = new Haze(pictures, weather, hours.getCycle(), camera.getProjection());
    }

    /**
     * Gives the clouds the speed of the wind, before the hours advance, and moves the haze and the armies.
     *
     * @param step The step, in seconds.
     */
    void update(double step)
    {
        haze.update(step);
        battle.update(step);
        clouds.setDrift(DRIFT + GALE * weather.getWind(), 0.0);
    }

    /**
     * Hides a layer of the sky as the low clouds of a bad weather come before it. Once hidden it is out of the frame,
     * so that nothing is drawn for it.
     *
     * @param layer The layer.
     * @param home The line of its top when it shows.
     */
    private void veil(ParallaxLayer layer, double home)
    {
        final int alpha = (int) Math.rint((1.0 - weather.getVeil()) * CHANNEL);
        layer.setOffset(layer.getOffsetX(), alpha > 0 ? home : -StageCamera.HEIGHT);
        layer.setTint(alpha << ALPHA_SHIFT | WHITE);
    }

    /**
     * Draws the sky, the far layers, the ground and the battle, once the colors of the hour are resolved.
     *
     * @param commands The render commands.
     * @param layer The first layer of the stage.
     * @param alpha The position of the frame between the last two steps, in {@code [0, 1]}.
     */
    void render(CommandBuffer commands, int layer, double alpha)
    {
        for (int i = 0; i < far.length; i++)
        {
            far[i].setLayer(layer + LAYERS[i]);
        }
        veil(stars, 0.0);
        veil(clouds, cloudsY);
        final ThemeCycle cycle = hours.getCycle();
        cycle.render(commands, camera.getScrollX(), camera.getScrollY(), StageCamera.WIDTH, SKY);
        floor.setLayer(layer + Layers.GROUND);
        floor.setTint(weather.getTint(GROUND));
        floor.render(commands);
        battle.render(commands, layer + Layers.BATTLE, alpha);
        haze.renderBack(commands, layer);
    }

    /**
     * Returns the battle.
     *
     * @return The battle.
     */
    Battle getBattle()
    {
        return battle;
    }

    /**
     * Draws the haze before the soldiers.
     *
     * @param commands The render commands.
     * @param layer The first layer over them.
     */
    void renderFront(CommandBuffer commands, int layer)
    {
        haze.renderFront(commands, layer);
    }
}
