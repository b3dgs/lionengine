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

import com.b3dgs.lionengine.camera.Projection;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.scenery.ThemeCycle;

/**
 * Everything the stage draws, in the order it is drawn, and the time of what lives on it: the land, the lights of the
 * sky, the weather, what stands on the moor, the crows, the torches, the leaves and the fireflies.
 */
final class Scenery
{
    /** The hours. */
    private final Hours hours;
    /** The pictures. */
    private final Pictures pictures;
    /** The sky and the land. */
    private final Landscape landscape;
    /** The sun, the moon, the low clouds and the lightnings. */
    private final Sky sky;
    /** What stands on the moor. */
    private final Moor moor;
    /** The crows. */
    private final Crows crows;
    /** The torches. */
    private final Torches torches;
    /** The leaves and the fireflies. */
    private final Motes motes;
    /** The weather. */
    private final Weather weather;
    /** The rain and the snow. */
    private final Showers showers;
    /** Time of what lives on the stage, in seconds. */
    private double time;
    /** The last step, in seconds. */
    private double step;
    /** Time of the last frame sampled, in seconds. */
    private double frameTime;
    /** The same for what the wind moves. */
    private double blownTime;
    /** Position of the last frame sampled between the last two steps. */
    private double frame;

    /**
     * Loads the pictures and places them.
     *
     * @param resources The resources of the game.
     * @param pictures The pictures.
     * @param hours The hours, whose owner releases them after the scenery.
     * @param camera The camera.
     * @param weather The weather.
     */
    Scenery(Resources resources, Pictures pictures, Hours hours, StageCamera camera, Weather weather)
    {
        super();

        this.hours = hours;
        this.pictures = pictures;
        this.weather = weather;
        final ThemeCycle cycle = hours.getCycle();
        final Projection projection = camera.getProjection();
        landscape = new Landscape(pictures, hours, camera, weather);
        sky = new Sky(pictures, hours, weather);
        moor = new Moor(pictures, camera, weather);
        crows = new Crows(pictures, moor.getBack());
        torches = new Torches(pictures, cycle, projection, weather);
        motes = new Motes(pictures, cycle, projection, weather);
        showers = new Showers(resources, pictures, weather, cycle, projection);
    }

    /**
     * Starts a match, once its hour is set.
     *
     * @param seed The seed of the crows.
     */
    void start(long seed)
    {
        crows.start(seed);
        landscape.getBattle().start(~seed);
        torches.start();
        showers.start();
        time = 0.0;
        step = 0.0;
        sample(1.0);
    }

    /**
     * Advances what lives by a step, the projection set to the camera at the end of the step.
     *
     * @param stepSeconds The step, in seconds.
     */
    void update(double stepSeconds)
    {
        step = stepSeconds;
        time += stepSeconds;
        torches.update(stepSeconds);
        crows.update(stepSeconds, weather.isRough());
        landscape.update(stepSeconds);
        sky.update(stepSeconds);
        showers.update(stepSeconds);
    }

    /**
     * Scatters the crows if a blow is strong enough.
     *
     * @param strength The strength of the blow, in {@code [0, 1]}.
     */
    void shake(double strength)
    {
        crows.shake(strength);
    }

    /**
     * Places what lives for a frame.
     *
     * @param alpha The position of the frame between the last two steps.
     */
    void sample(double alpha)
    {
        final double lag = (alpha - 1.0) * step;
        crows.place(lag);
        frame = alpha;
        frameTime = time + lag;
        blownTime = weather.getBlown() + lag * weather.getPace();
        weather.sample();
    }

    /**
     * Draws what is behind the soldiers.
     *
     * @param commands The render commands.
     * @param layer The first layer.
     */
    void renderBack(CommandBuffer commands, int layer)
    {
        hours.resolve(weather.getLight(), weather.getFlash() > 0.0);
        landscape.render(commands, layer, frame);
        sky.render(commands, layer);
        moor.renderBack(commands, layer, hours.getCycle(), blownTime);
        torches.render(commands, layer, blownTime);
        motes.renderBack(commands, layer, blownTime, frameTime);
        showers.renderBack(commands, layer, frame);
    }

    /**
     * Draws what is nearer than the soldiers.
     *
     * @param commands The render commands.
     * @param layer The first layer over them.
     */
    void renderFront(CommandBuffer commands, int layer)
    {
        moor.renderFront(commands, layer);
        landscape.renderFront(commands, layer);
        showers.renderFront(commands, layer, frame);
        motes.renderFront(commands, layer, blownTime);
    }

    /**
     * Returns the battle.
     *
     * @return The battle.
     */
    Battle getBattle()
    {
        return landscape.getBattle();
    }

    /**
     * Returns the crows.
     *
     * @return The crows.
     */
    Crows getCrows()
    {
        return crows;
    }

    /**
     * Returns the rain and the snow.
     *
     * @return The showers.
     */
    Showers getShowers()
    {
        return showers;
    }

    /**
     * Returns the torches.
     *
     * @return The torches.
     */
    Torches getTorches()
    {
        return torches;
    }

    /**
     * Releases the pictures.
     */
    void release()
    {
        showers.release();
        pictures.release();
    }
}
